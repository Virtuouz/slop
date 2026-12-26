package io.github.virtuouz.slop.armor.impl.trim;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.armor.SlopArmor;
import io.github.virtuouz.slop.armor.api.trim.TrimRule;
import io.github.virtuouz.slop.armor.api.trim.TrimRules;
import io.github.virtuouz.slop.armor.api.trim.Trims;
import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import io.github.virtuouz.slop.core.api.effect.Effects;
import io.github.virtuouz.slop.core.api.gear.DataCodecs;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * A roll leaves a line of black fire that ordinary mobs don't cross. It hurts nobody.
 *
 * @param seconds how long it burns
 * @param ring the number of pieces from which it closes into a ring around the player
 * @param radius of the ring
 * @param rest seconds until the next ring, so that nobody lives behind one
 */
public record BlackFire(List<Double> seconds, int ring, double radius, double rest)
        implements TrimRule {
    static final ResourceLocation ID = SlopArmor.id("black_fire");
    static final MapCodec<BlackFire> CODEC =
            RecordCodecBuilder.mapCodec(i ->
                    i.group(
                                    TrimRules.steps("seconds", 0.1, 60)
                                            .fieldOf("seconds")
                                            .forGetter(BlackFire::seconds),
                                    Codec.intRange(1, STEPS + 1)
                                            .optionalFieldOf("ring", 4)
                                            .forGetter(BlackFire::ring),
                                    DataCodecs.number("radius", 1, 8)
                                            .optionalFieldOf("radius", 2.5)
                                            .forGetter(BlackFire::radius),
                                    DataCodecs.number("rest", 0, 3600)
                                            .optionalFieldOf("rest", 12.0)
                                            .forGetter(BlackFire::rest))
                            .apply(i, BlackFire::new));

    private static final double APART = 0.5;
    private static final double THICK = 0.35;
    // Over it goes only who really flies.
    private static final double HIGH = 3;
    private static final double DEEP = 1;
    private static final int FLICKER = 4;
    private static final DustParticleOptions BLACK =
            new DustParticleOptions(new Vector3f(0.04F, 0.02F, 0.03F), 1.7F);
    private static final DustParticleOptions RIM =
            new DustParticleOptions(new Vector3f(1F, 0.27F, 0.06F), 0.7F);

    private record Ember(ServerLevel level, Vec3 at, int until) {}

    private record Trail(ServerPlayer player, ServerLevel level, BlackFire rule, int step) {
        private int until() {
            return player.server.getTickCount() + (int) Math.round(rule.seconds.get(step - 1) * 20);
        }
    }

    private static final List<Ember> EMBERS = new ArrayList<>();
    private static final Map<UUID, Trail> TRAILS = new HashMap<>();
    private static final Map<UUID, Vec3> LAST = new HashMap<>();

    static void register() {
        TrimRules.register(ID, CODEC);
        CombatSignals.ROLL.register((player, start, direction) -> begin(player));
        CombatSignals.ROLL_END.register(BlackFire::end);
        ServerTickEvents.END_SERVER_TICK.register(WornTrims.PERF.server(BlackFire::tick));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            TRAILS.remove(handler.player.getUUID());
            LAST.remove(handler.player.getUUID());
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            EMBERS.clear();
            TRAILS.clear();
            LAST.clear();
        });
    }

    @Override
    public ResourceLocation type() {
        return ID;
    }

    @Override
    public Component describe(int step) {
        Component line =
                step >= ring
                        ? RuleText.line(ID.withSuffix(".ring"), value(step), RuleText.number(rest))
                        : RuleText.line(ID, value(step));
        return RuleText.needsRolls(line);
    }

    @Override
    public Component value(int step) {
        return Component.translatable("trim.slop_armor.seconds", RuleText.number(seconds, step));
    }

    private static void begin(ServerPlayer player) {
        Trims.rule(player, BlackFire.class)
                .ifPresent(active -> {
                    Trail trail =
                            new Trail(player, player.serverLevel(), active.rule(), active.step());
                    TRAILS.put(player.getUUID(), trail);
                    LAST.put(player.getUUID(), player.position());
                    light(trail, player.position());
                    player.level()
                            .playSound(
                                    null,
                                    player.blockPosition(),
                                    SoundEvents.FIRECHARGE_USE,
                                    SoundSource.PLAYERS,
                                    0.5F,
                                    0.6F);
                });
    }

    private static void end(ServerPlayer player) {
        Trail trail = TRAILS.remove(player.getUUID());
        LAST.remove(player.getUUID());
        if (trail == null
                || !player.isAlive()
                || trail.level != player.serverLevel()
                || trail.step < trail.rule.ring
                || Marks.within(player, ID, trail.rule.rest)) {
            return;
        }
        Marks.set(player, ID);
        double radius = trail.rule.radius;
        int points = (int) Math.ceil(Math.PI * 2 * radius / APART);
        for (int i = 0; i < points; i++) {
            double turn = Math.PI * 2 * i / points;
            light(
                    trail,
                    player.position().add(Math.cos(turn) * radius, 0, Math.sin(turn) * radius));
        }
        player.level()
                .playSound(
                        null,
                        player.blockPosition(),
                        SoundEvents.BLAZE_SHOOT,
                        SoundSource.PLAYERS,
                        0.6F,
                        0.5F);
    }

    private static void light(Trail trail, Vec3 at) {
        BlockHitResult ground =
                trail.level.clip(
                        new ClipContext(
                                at.add(0, 0.6, 0),
                                at.add(0, -HIGH, 0),
                                ClipContext.Block.COLLIDER,
                                ClipContext.Fluid.ANY,
                                trail.player));
        // It needs something to burn on.
        if (ground.getType() == HitResult.Type.BLOCK) {
            EMBERS.add(new Ember(trail.level, ground.getLocation(), trail.until()));
        }
    }

    private static void tick(MinecraftServer server) {
        for (Trail trail : TRAILS.values()) {
            Vec3 last = LAST.get(trail.player.getUUID());
            Vec3 now = trail.player.position();
            if (trail.level != trail.player.serverLevel()) {
                continue;
            }
            // Rolls are quick: several embers a tick, or there would be gaps.
            int steps = (int) (last.distanceTo(now) / APART);
            for (int i = 1; i <= Math.min(steps, 16); i++) {
                light(trail, last.lerp(now, i / (double) steps));
            }
            if (steps > 0) {
                LAST.put(trail.player.getUUID(), now);
            }
        }
        if (EMBERS.isEmpty()) {
            return;
        }
        int time = server.getTickCount();
        EMBERS.removeIf(ember -> time >= ember.until);
        for (int i = 0; i < EMBERS.size(); i++) {
            if ((time + i) % FLICKER == 0) {
                draw(EMBERS.get(i));
            }
        }
    }

    private static void draw(Ember ember) {
        Effects.cloud(
                ember.level, BLACK, ember.at.add(0, 0.45, 0), 3, new Vec3(0.13, 0.28, 0.13), 0);
        Effects.cloud(ember.level, RIM, ember.at.add(0, 0.2, 0), 4, new Vec3(0.2, 0.12, 0.2), 0);
    }

    /** Where this movement goes with the fires around. */
    public static Vec3 hold(Entity entity, Vec3 move) {
        if (EMBERS.isEmpty()
                || !(entity instanceof Mob mob)
                || !(entity.level() instanceof ServerLevel level)
                || move.x == 0 && move.z == 0
                || !heeds(mob)) {
            return move;
        }
        double radius = THICK + mob.getBbWidth() / 2;
        double near = radius + move.horizontalDistance();
        List<Vec3> fires = new ArrayList<>();
        for (Ember ember : EMBERS) {
            Vec3 away = mob.position().subtract(ember.at);
            if (ember.level == level
                    && away.y < HIGH
                    && away.y > -DEEP - mob.getBbHeight()
                    && away.horizontalDistanceSqr() < near * near) {
                fires.add(ember.at);
            }
        }
        return fires.isEmpty() ? move : around(mob.position(), move, fires, radius);
    }

    /** Not bosses, nobody's pets, and nothing that a player rides. */
    private static boolean heeds(Mob mob) {
        return !(mob.getControllingPassenger() instanceof Player)
                && !(mob instanceof OwnableEntity pet && pet.getOwnerUUID() != null)
                && !io.github.virtuouz.slop.core.api.gear.effect.Effects.isBoss(mob);
    }

    /**
     * The movement without what would lead further into a fire. Along it and out of it stays free,
     * so a mob walks around, and one that already stands in it isn't stuck.
     */
    static Vec3 around(Vec3 at, Vec3 move, List<Vec3> fires, double radius) {
        Vec3 way = new Vec3(move.x, 0, move.z);
        // Turning away from one fire may lead into its neighbor. In a corner of two it ends.
        for (int turn = 0; turn < 3; turn++) {
            Vec3 changed = way;
            for (Vec3 fire : fires) {
                changed = slide(at, changed, fire, radius);
            }
            if (changed.distanceToSqr(way) < 1.0E-8) {
                return new Vec3(changed.x, move.y, changed.z);
            }
            way = changed;
        }
        return new Vec3(0, move.y, 0);
    }

    private static Vec3 slide(Vec3 at, Vec3 way, Vec3 fire, double radius) {
        double length = way.length();
        if (length < 1.0E-6) {
            return way;
        }
        Vec3 to = new Vec3(fire.x - at.x, 0, fire.z - at.z);
        Vec3 forward = way.scale(1 / length);
        double ahead = to.dot(forward);
        if (ahead <= 0) {
            return way;
        }
        double aside = to.lengthSqr() - ahead * ahead;
        if (aside >= radius * radius) {
            return way;
        }
        // How far it may go until it touches the fire, then only along its edge.
        double free = Math.max(0, ahead - Math.sqrt(radius * radius - aside));
        if (free >= length) {
            return way;
        }
        Vec3 touch = forward.scale(free);
        Vec3 inward = to.subtract(touch).normalize();
        Vec3 rest = way.subtract(touch);
        return touch.add(rest.subtract(inward.scale(Math.max(0, rest.dot(inward)))));
    }
}
