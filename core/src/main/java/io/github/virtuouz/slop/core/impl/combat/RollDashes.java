package io.github.virtuouz.slop.core.impl.combat;

import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import io.github.virtuouz.slop.core.api.combat.EnemyHitboxes;
import io.github.virtuouz.slop.core.api.combat.Held;
import io.github.virtuouz.slop.core.api.combat.RollMotion;
import io.github.virtuouz.slop.core.api.combat.RollStrikes;
import io.github.virtuouz.slop.core.impl.Guard;
import io.github.virtuouz.slop.core.impl.gear.Harm;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Finds whom a blow after a roll is meant for, and carries the player there. */
public final class RollDashes {
    /** How long after a roll a blow still counts. */
    private static final int WINDOW = 20;

    /** This far in front of the target it ends, well within the reach of any weapon. */
    public static final double GAP = 1;

    // Less isn't worth a step.
    private static final double LEAST = 0.4;
    private static final double SPEED = 1.5;
    // Nobody has to aim exactly.
    private static final double AIM = 0.6;
    private static final double HIGH = 2;

    private static final Map<ResourceLocation, RollStrikes.Stride> STRIDES = new TreeMap<>();
    // Until which tick the next blow counts. A roll that still runs has no end yet.
    private static final Map<UUID, Window> ROLLED = new HashMap<>();
    private static final Map<UUID, Dash> DASHES = new HashMap<>();

    private record Window(int until, RollMotion motion) {}

    public static void route(ServerPlayer player, RollMotion motion) {
        ROLLED.computeIfPresent(player.getUUID(), (id, window) -> new Window(window.until, motion));
    }

    private static final class Dash {
        private final ServerPlayer player;
        private final Vec3 step;
        private int left;

        private Dash(ServerPlayer player, Vec3 step, int left) {
            this.player = player;
            this.step = step;
            this.left = left;
        }
    }

    private RollDashes() {}

    public static void register() {
        CombatSignals.ROLL.register((player, start, direction) -> {
            DASHES.remove(player.getUUID());
            if (!STRIDES.isEmpty()) {
                ROLLED.put(player.getUUID(), new Window(Integer.MAX_VALUE, null));
            }
        });
        CombatSignals.ROLL_END.register(player ->
                ROLLED.computeIfPresent(
                        player.getUUID(),
                        (id, window) ->
                                new Window(player.server.getTickCount() + WINDOW, window.motion)));
        CombatSignals.SWING.register(RollDashes::swing);
        ServerTickEvents.END_SERVER_TICK.register(RollDashes::tick);
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            ROLLED.remove(handler.player.getUUID());
            DASHES.remove(handler.player.getUUID());
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            ROLLED.clear();
            DASHES.clear();
        });
    }

    public static void add(ResourceLocation id, RollStrikes.Stride stride) {
        if (STRIDES.putIfAbsent(id, stride) != null) {
            throw new IllegalStateException("Something already carries blows as " + id);
        }
    }

    private static void swing(ServerPlayer player, boolean heavy) {
        // Only the first blow, whether it finds somebody or not.
        Window window = ROLLED.remove(player.getUUID());
        if (window == null
                || player.server.getTickCount() > window.until
                || player.isPassenger()
                || player.isFallFlying()
                || !player.onGround()
                || Held.is(player)) {
            return;
        }
        RollStrikes.Stride best = null;
        double blocks = 0;
        for (RollStrikes.Stride stride : STRIDES.values()) {
            double offered = Guard.get(stride, () -> stride.blocks(player, heavy), 0.0);
            if (offered > blocks) {
                best = stride;
                blocks = offered;
            }
        }
        if (best == null) {
            return;
        }
        Entity target = target(player, blocks);
        if (target == null) {
            return;
        }
        double way = gap(player, target) - GAP;
        RollMotion motion = window.motion;
        RollMotion.Result result =
                motion == null
                        ? RollMotion.Result.DEFAULT
                        : Guard.get(
                                motion,
                                () -> motion.offer(player, way),
                                RollMotion.Result.DECLINED);
        if (result == RollMotion.Result.DECLINED) return;
        if (result == RollMotion.Result.DEFAULT) {
            Vec3 along =
                    target.position().subtract(player.position()).multiply(1, 0, 1).normalize();
            int ticks = (int) Math.ceil(way / SPEED);
            DASHES.put(player.getUUID(), new Dash(player, along.scale(way / ticks), ticks));
        }
        RollStrikes.Stride chosen = best;
        Guard.run(chosen, () -> chosen.taken(player, target));
    }

    /** Whom the player looks at, if they are further away than a blow and not too far. */
    private static Entity target(ServerPlayer player, double blocks) {
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        double far = blocks + GAP + 2;
        Entity best = null;
        double nearest = Double.MAX_VALUE;
        for (Entity other :
                player.serverLevel()
                        .getEntities(
                                player,
                                player.getBoundingBox()
                                        .expandTowards(look.scale(far))
                                        .inflate(AIM + HIGH),
                                entity -> isTarget(player, entity))) {
            AABB box = other.getBoundingBox().inflate(AIM);
            Vec3 at =
                    box.contains(eye) ? eye : box.clip(eye, eye.add(look.scale(far))).orElse(null);
            if (at == null || at.distanceToSqr(eye) >= nearest || !sees(player, eye, other)) {
                continue;
            }
            // Whoever stands in front is meant, even if there is no way to go.
            nearest = at.distanceToSqr(eye);
            best = other;
        }
        if (best == null) {
            return null;
        }
        double way = gap(player, best) - GAP;
        AABB box = best.getBoundingBox();
        boolean level = box.minY <= player.getY() + HIGH && box.maxY >= player.getY() - HIGH;
        return level && way >= LEAST && way <= blocks ? best : null;
    }

    private static boolean isTarget(ServerPlayer player, Entity entity) {
        return entity.isAlive()
                && !entity.isSpectator()
                && !entity.hasPassenger(player)
                && !player.isAlliedTo(entity)
                && (EnemyHitboxes.is(entity)
                        || entity instanceof LivingEntity living && Harm.allowed(player, living));
    }

    private static boolean sees(ServerPlayer player, Vec3 eye, Entity other) {
        return player.serverLevel()
                        .clip(
                                new ClipContext(
                                        eye,
                                        other.getBoundingBox().getCenter(),
                                        ClipContext.Block.COLLIDER,
                                        ClipContext.Fluid.NONE,
                                        player))
                        .getType()
                == HitResult.Type.MISS;
    }

    /** From the one's side to the other's, on the ground. */
    private static double gap(Entity one, Entity other) {
        AABB a = one.getBoundingBox();
        AABB b = other.getBoundingBox();
        double x = Math.max(0, Math.max(a.minX - b.maxX, b.minX - a.maxX));
        double z = Math.max(0, Math.max(a.minZ - b.maxZ, b.minZ - a.maxZ));
        return Math.sqrt(x * x + z * z);
    }

    private static void tick(MinecraftServer server) {
        DASHES.values()
                .removeIf(dash -> {
                    ServerPlayer player = dash.player;
                    if (!player.isAlive() || player.isPassenger() || Held.is(player)) {
                        return true;
                    }
                    // The player's own game does the running. The last message stops it,
                    // or they would slide on.
                    boolean runs = dash.left-- > 0;
                    player.setDeltaMovement(runs ? dash.step : Vec3.ZERO);
                    player.hurtMarked = true;
                    return !runs;
                });
    }
}
