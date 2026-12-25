package io.github.virtuouz.slop.bosses.field;

import io.github.virtuouz.slop.bosses.Parts;
import io.github.virtuouz.slop.bosses.possession.Possessions;
import io.github.virtuouz.slop.bosses.possession.Puppet;
import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.RelativeMovement;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrownEnderpearl;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Places that pull, push or lift. Start one with {@link #start}; what it does is in its {@link
 * FieldType}.
 *
 * <p>A player's own game moves them ({@link FieldMotion}), as all their walking. The server only
 * checks: it counts how far they fall behind what the field must have done with them, given the
 * most their own movement could undo, and moves them there once that is too much. Mobs and other
 * things the server moves itself.
 */
public final class ForceFields {
    /** How long a soft landing lasts. */
    private static final int SOFT_TICKS = 200;

    /** A player's own game may be this many blocks behind before the server moves them. */
    private static final double BEHIND = 2;

    /** As much can be saved up for a line that stalls and then delivers everything at once. */
    private static final double AHEAD = 2;

    /** A line that sends nothing is waited for this long. */
    private static final int STALL = 30;

    /** How far a dash goes. */
    private static final double DASH_REACH = 4;

    /** More in one tick is a teleport, not movement. */
    private static final double JUMP = 8;

    // Blocks a tick for each point of the movement speed attribute, a little over what it gets
    // you: on the ground, walking or sprinting; in the air, jumping while walking or sprinting.
    private static final double GROUND_SPEED = 2.25;
    private static final double JUMP_SPEED = 2.5;
    private static final double SPRINT_JUMP_SPEED = 2.8;

    /** A jump's speed lasts this long after the last tick in the air. */
    private static final int LANDING = 12;

    private static final List<ForceField> FIELDS = new ArrayList<>();
    private static final Map<UUID, Tracked> PLAYERS = new HashMap<>();
    private static final Map<ResourceKey<DamageType>, Function<Entity, DamageSource>> DEATHS =
            new HashMap<>();
    private static int nextId = 1;

    private ForceFields() {}

    /** What the server knows about a player near fields. */
    private static final class Tracked {
        ServerPlayer player;
        ServerLevel level;
        final Map<ForceField, Taken> fields = new HashMap<>();
        FieldMotion.Pull pull = FieldMotion.Pull.NONE;
        Vec3 last = Vec3.ZERO;
        double behind;
        int grace;
        int silent;
        int airborne;
        int afloat;
        int corrections;

        Tracked(ServerPlayer player) {
            this.player = player;
            level = player.serverLevel();
            last = player.position();
        }
    }

    private static final class Taken {
        final Grip grip = new Grip();
        boolean sentHeld;
        int heldTicks;
        float sourceHealth;
        double damage;
    }

    public static void register() {
        FieldTypes.register();
        FieldMessages.register();
        ForceFieldCommand.register();
        ServerTickEvents.END_SERVER_TICK.register(Parts.FIELDS.server(ForceFields::tick));
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            server.getPlayerList().getPlayers().forEach(ForceFields::softLandingIfInTheAir);
            FIELDS.clear();
            PLAYERS.clear();
        });
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if (entity instanceof ThrownEnderpearl pearl && pearl.tickCount == 0) {
                aim(pearl);
            }
        });
        CombatSignals.ROLL.register((player, start, direction) -> dash(player));
    }

    /**
     * Places a field.
     *
     * @param source what it belongs to: it ends with it, and damage to it can free players
     * @param ticks how long it lasts
     */
    public static ForceField start(
            ServerLevel level, Vec3 center, FieldType type, @Nullable Entity source, int ticks) {
        ForceField field =
                new ForceField(
                        nextId++, level, new FieldMotion.Placed(type, center), source, ticks);
        FIELDS.add(field);
        // Players are told with their next tick.
        return field;
    }

    /** The fields whose center is this near to a place. */
    public static List<ForceField> near(ServerLevel level, Vec3 at, double radius) {
        return FIELDS.stream()
                .filter(field ->
                        field.level == level
                                && field.isActive()
                                && field.center().distanceTo(at) <= radius)
                .toList();
    }

    /** From the mixin, before someone who leaves is saved. */
    public static void left(ServerPlayer player) {
        softLandingIfInTheAir(player);
        PLAYERS.remove(player.getUUID());
    }

    /** A dash by this player, such as a roll. Fields that allow it let go. */
    public static void dash(ServerPlayer player) {
        Tracked tracked = PLAYERS.get(player.getUUID());
        if (tracked != null) {
            escape(tracked, FieldType.Way.DASH);
            // It goes farther than walking does: that much more is allowed, once.
            if (!tracked.pull.holds()) {
                tracked.behind = Math.max(tracked.behind - DASH_REACH, -DASH_REACH);
            }
        }
    }

    /** From the mixin, when a pearl has moved its thrower. */
    public static void pearl(ServerPlayer player) {
        teleported(player, FieldType.Way.ENDER_PEARL);
    }

    /** From the mixin, when a chorus fruit has moved whoever ate it. */
    public static void chorus(ServerPlayer player) {
        teleported(player, FieldType.Way.CHORUS_FRUIT);
    }

    /** From the mixin, when an explosion or wind charge throws a player. */
    public static void thrown(ServerPlayer player) {
        Tracked tracked = PLAYERS.get(player.getUUID());
        // Without ground their game throws the blast away, so it excuses nothing.
        if (tracked != null && !tracked.pull.holds()) {
            excuse(tracked, 40);
        }
    }

    /** Whether any field has taken the ground from this player. */
    public static boolean holds(ServerPlayer player) {
        Tracked tracked = PLAYERS.get(player.getUUID());
        return tracked != null
                && tracked.fields.values().stream().anyMatch(taken -> taken.grip.held());
    }

    /**
     * Whether being in the air is the fields' doing. The server then doesn't count it as flying.
     */
    public static boolean keepsAfloat(ServerPlayer player) {
        Tracked tracked = PLAYERS.get(player.getUUID());
        return tracked != null && tracked.afloat > 0;
    }

    /** How often the server has moved this player since they first came near a field. */
    public static int corrections(ServerPlayer player) {
        Tracked tracked = PLAYERS.get(player.getUUID());
        return tracked == null ? 0 : tracked.corrections;
    }

    static boolean holds(ForceField field, ServerPlayer player) {
        Tracked tracked = PLAYERS.get(player.getUUID());
        Taken taken = tracked == null ? null : tracked.fields.get(field);
        return taken != null && taken.grip.held();
    }

    static int endAll(ServerLevel level) {
        List<ForceField> here = FIELDS.stream().filter(field -> field.level == level).toList();
        here.forEach(ForceField::end);
        return here.size();
    }

    static void end(ForceField field) {
        if (field.ended) {
            return;
        }
        field.ended = true;
        FIELDS.remove(field);
        // Also to who has left the dimension, and would still have it on coming back.
        field.level
                .getServer()
                .getPlayerList()
                .getPlayers()
                .forEach(player -> send(player, new FieldMessages.End(field.id)));
        for (Tracked tracked : PLAYERS.values()) {
            Taken taken = tracked.fields.remove(field);
            if (taken != null && (taken.grip.held() || tracked.pull.drift().y > 0)) {
                softLandingIfInTheAir(tracked.player);
            }
        }
    }

    private static FieldMessages.Start start(ForceField field) {
        return new FieldMessages.Start(
                field.id,
                field.level.dimension(),
                field.center(),
                field.type(),
                field.ticksLeft,
                (float) field.strength());
    }

    static void changed(ForceField field) {
        field.level
                .getServer()
                .getPlayerList()
                .getPlayers()
                .forEach(player ->
                        send(
                                player,
                                new FieldMessages.Strength(field.id, (float) field.strength())));
    }

    /**
     * Gives the deaths of one damage type a source of their own, such as for a message that hints
     * at what the dead lacked.
     */
    public static void deathSource(
            ResourceKey<DamageType> how, Function<Entity, DamageSource> source) {
        DEATHS.put(how, source);
    }

    private static void send(ServerPlayer player, CustomPacketPayload payload) {
        if (ServerPlayNetworking.canSend(player, payload.type())) {
            ServerPlayNetworking.send(player, payload);
        }
    }

    private static void softLandingIfInTheAir(ServerPlayer player) {
        Tracked tracked = PLAYERS.get(player.getUUID());
        if (tracked != null && tracked.afloat > 0 && player.isAlive() && !player.onGround()) {
            player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, SOFT_TICKS));
            player.resetFallDistance();
        }
    }

    private static void excuse(Tracked tracked, int ticks) {
        tracked.grace = Math.max(tracked.grace, ticks);
        tracked.behind = 0;
    }

    private static void teleported(ServerPlayer player, FieldType.Way way) {
        Tracked tracked = PLAYERS.get(player.getUUID());
        if (tracked != null) {
            tracked.last = player.position();
            excuse(tracked, lag(player));
            escape(tracked, way);
        }
    }

    private static void escape(Tracked tracked, FieldType.Way way) {
        tracked.fields.forEach((field, taken) -> {
            if (taken.grip.held()) {
                field.type().escape(way).ifPresent(escape -> free(tracked, field, taken, escape));
            }
        });
    }

    private static void free(
            Tracked tracked, ForceField field, Taken taken, FieldType.Escape escape) {
        taken.grip.free(escape.freeTicks());
        taken.sentHeld = false;
        taken.heldTicks = 0;
        taken.damage = 0;
        excuse(tracked, lag(tracked.player));
        send(tracked.player, new FieldMessages.Held(field.id, false, escape.freeTicks()));
        // A teleport puts them down somewhere; the others leave them where they are.
        if (escape.by() != FieldType.Way.ENDER_PEARL && escape.by() != FieldType.Way.CHORUS_FRUIT) {
            softLandingIfInTheAir(tracked.player);
        }
    }

    /** How long what the server says takes to show in what the player's game sends. */
    private static int lag(ServerPlayer player) {
        return Math.min(10 + player.connection.latency() / 50, 40);
    }

    /** A thrown pearl takes its thrower's movement with it. The field's part of it is taken out. */
    private static void aim(ThrownEnderpearl pearl) {
        if (pearl.getOwner() instanceof ServerPlayer player) {
            Tracked tracked = PLAYERS.get(player.getUUID());
            if (tracked != null && tracked.pull.acts()) {
                Vec3 drift = tracked.pull.drift();
                pearl.setDeltaMovement(
                        pearl.getDeltaMovement()
                                .subtract(drift.x, player.onGround() ? 0 : drift.y, drift.z));
            }
        }
    }

    private static void tick(MinecraftServer server) {
        if (!server.tickRateManager().runsNormally()) {
            return;
        }
        for (ForceField field : List.copyOf(FIELDS)) {
            Entity source = field.source;
            if (field.ticksLeft-- <= 0
                    || source != null
                            && (source.isRemoved()
                                    || source instanceof LivingEntity living
                                            && living.isDeadOrDying())) {
                end(field);
            } else {
                others(field);
            }
        }
        for (ServerPlayer player : List.copyOf(server.getPlayerList().getPlayers())) {
            player(player);
        }
    }

    /** Everything but players. */
    private static void others(ForceField field) {
        FieldType type = field.type();
        double range = type.range();
        AABB around = AABB.ofSize(field.center(), range * 2, range * 2, range * 2);
        for (Entity entity :
                field.level.getEntities(
                        (Entity) null,
                        around,
                        entity ->
                                !(entity instanceof Player)
                                        && entity != field.source
                                        && !entity.isPassenger()
                                        && !entity.noPhysics
                                        && entity.isAlive()
                                        && type.affects(
                                                entity instanceof Puppet
                                                        ? EntityType.PLAYER
                                                        : entity.getType()))) {
            FieldMotion.Pull pull =
                    FieldMotion.pull(field.level, entity.getBoundingBox(), field.placed, null);
            if (!pull.acts()) {
                continue;
            }
            if (pull.kills() != null) {
                kill(entity, pull.kills());
                continue;
            }
            entity.setDeltaMovement(entity.getDeltaMovement().scale(pull.control()));
            // The little downward keeps what stands on the ground standing.
            entity.move(
                    MoverType.SELF,
                    pull.drift().add(0, entity.onGround() && pull.drift().y <= 0 ? -0.01 : 0, 0));
            entity.hasImpulse = true;
            if (pull.holds() || pull.drift().y > 0) {
                entity.resetFallDistance();
            }
        }
    }

    private static void kill(Entity entity, ResourceKey<DamageType> how) {
        Function<Entity, DamageSource> own = DEATHS.get(how);
        entity.hurt(
                own != null
                        ? own.apply(entity)
                        : new DamageSource(
                                entity.level()
                                        .registryAccess()
                                        .registryOrThrow(Registries.DAMAGE_TYPE)
                                        .getHolderOrThrow(how)),
                Float.MAX_VALUE);
    }

    private static void player(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        Tracked tracked = PLAYERS.get(player.getUUID());
        if (tracked != null && (tracked.player != player || tracked.level != level)) {
            // Respawned or in another dimension: everything starts over.
            tracked = null;
            PLAYERS.remove(player.getUUID());
        }
        boolean fieldsHere = FIELDS.stream().anyMatch(field -> field.level == level);
        if (tracked == null) {
            if (!fieldsHere) {
                return;
            }
            tracked = new Tracked(player);
            PLAYERS.put(player.getUUID(), tracked);
        }
        Vec3 moved = player.position().subtract(tracked.last);
        tracked.last = player.position();
        tracked.silent = moved.lengthSqr() < 1.0E-8 ? tracked.silent + 1 : 0;
        if (tracked.afloat > 0) {
            tracked.afloat--;
        }
        // Seen from where they are, not only from what their game says.
        if (!player.onGround() || Math.abs(moved.y) > 1.0E-3) {
            tracked.airborne = LANDING;
        } else if (tracked.airborne > 0) {
            tracked.airborne--;
        }
        // A held body is the puppet's to move.
        boolean spared =
                !player.isAlive()
                        || player.isCreative()
                        || player.isSpectator()
                        || Possessions.isPossessed(player);
        FieldMotion.Pull pull = FieldMotion.Pull.NONE;
        for (ForceField field : FIELDS) {
            if (field.level != level) {
                continue;
            }
            Taken taken = tracked.fields.get(field);
            if (taken == null) {
                taken = new Taken();
                tracked.fields.put(field, taken);
                send(player, start(field));
                // Their game only hears of it now.
                if (FieldMotion.reaches(field.placed, player.getBoundingBox().getCenter())) {
                    excuse(tracked, lag(player));
                }
            }
            if (spared || !field.type().affects(player.getType())) {
                taken.grip.drop();
            } else {
                pull = pull.and(grip(tracked, field, taken));
            }
        }
        tracked.pull = pull;
        if (spared || !pull.acts()) {
            tracked.behind = 0;
            return;
        }
        if (player.isPassenger()) {
            player.stopRiding();
        }
        if (player.isSleeping()) {
            player.stopSleeping();
        }
        if (pull.kills() != null) {
            kill(player, pull.kills());
            return;
        }
        if (pull.holds() && player.isFallFlying()) {
            player.stopFallFlying();
        }
        if (pull.holds() || pull.drift().y > 0) {
            tracked.afloat = 60;
            player.resetFallDistance();
        }
        check(tracked, pull, moved);
    }

    /** Updates what one field has of the player and says what it does to them now. */
    private static FieldMotion.Pull grip(Tracked tracked, ForceField field, Taken taken) {
        ServerPlayer player = tracked.player;
        boolean wasFree = taken.grip.freeTicks() > 0;
        taken.grip.tick();
        if (wasFree && taken.grip.freeTicks() == 0) {
            excuse(tracked, lag(player));
        }
        FieldMotion.Pull pull =
                FieldMotion.pull(player.level(), player.getBoundingBox(), field.placed, taken.grip);
        if (taken.grip.held() != taken.sentHeld) {
            taken.sentHeld = taken.grip.held();
            send(
                    player,
                    new FieldMessages.Held(field.id, taken.grip.held(), taken.grip.freeTicks()));
            taken.heldTicks = 0;
            taken.damage = 0;
            taken.sourceHealth = health(field.source);
        }
        if (taken.grip.held()) {
            taken.heldTicks++;
            float health = health(field.source);
            taken.damage += Math.max(0, taken.sourceHealth - health);
            taken.sourceHealth = health;
            for (FieldType.Escape escape : field.type().escapes()) {
                if (escape.by() == FieldType.Way.TIME && taken.heldTicks >= escape.needs()
                        || escape.by() == FieldType.Way.DAMAGE
                                && taken.damage > 0
                                && taken.damage >= escape.needs()) {
                    free(tracked, field, taken, escape);
                    break;
                }
            }
        }
        return pull;
    }

    private static float health(@Nullable Entity source) {
        return source instanceof LivingEntity living ? living.getHealth() : 0;
    }

    /**
     * Whether the player's game has done what the field does. It may resist as far as walking,
     * sprinting and jumping reach, but not in a holding zone.
     */
    private static void check(Tracked tracked, FieldMotion.Pull pull, Vec3 moved) {
        ServerPlayer player = tracked.player;
        if (moved.length() > JUMP) {
            excuse(tracked, lag(player));
        }
        // A hit throws them; in a holding zone their game throws that away.
        if (!pull.holds() && player.hurtTime > 0) {
            excuse(tracked, 10);
        }
        boolean outruns =
                !pull.holds()
                        && (player.isFallFlying()
                                || player.isAutoSpinAttack()
                                || player.getAbilities().flying);
        if (tracked.grace > 0 || outruns) {
            tracked.grace--;
            tracked.behind = 0;
            return;
        }
        Vec3 carry = FieldMotion.open(player, pull.drift());
        if (!pull.holds()) {
            carry = new Vec3(carry.x, 0, carry.z);
        }
        double speed = carry.length();
        if (speed < 1.0E-4) {
            tracked.behind = 0;
            return;
        }
        Vec3 way = carry.scale(1 / speed);
        double expected = speed - ownSpeed(tracked) * pull.control();
        tracked.behind =
                Math.max(
                        Math.min(-AHEAD, tracked.behind),
                        tracked.behind + expected - moved.dot(way));
        if (tracked.behind > BEHIND && (tracked.silent == 0 || tracked.silent > STALL)) {
            correct(tracked, way);
        }
    }

    /** The most the player's own movement covers in a tick, generously. */
    private static double ownSpeed(Tracked tracked) {
        ServerPlayer player = tracked.player;
        double jumping = player.isSprinting() ? SPRINT_JUMP_SPEED : JUMP_SPEED;
        double speed =
                player.getAttributeValue(Attributes.MOVEMENT_SPEED)
                        * (tracked.airborne > 0 ? jumping : GROUND_SPEED);
        if (player.isShiftKeyDown()) {
            speed *= 0.6;
        }
        if (player.isUsingItem()) {
            speed *= 0.6;
        }
        // Ice keeps speed up.
        if (player.level()
                        .getBlockState(player.getBlockPosBelowThatAffectsMyMovement())
                        .getBlock()
                        .getFriction()
                > 0.6F) {
            speed *= 2;
        }
        return speed;
    }

    /** Puts the player where the field would have them, or as near as walls let it. */
    private static void correct(Tracked tracked, Vec3 way) {
        ServerPlayer player = tracked.player;
        double left = tracked.behind;
        AABB box = player.getBoundingBox().deflate(1.0E-6);
        Vec3 by = Vec3.ZERO;
        while (left > 0) {
            Vec3 step = by.add(way.scale(Math.min(left, 0.25)));
            if (!player.level().noCollision(player, box.move(step))) {
                break;
            }
            by = step;
            left -= 0.25;
        }
        tracked.behind = 0;
        if (by.lengthSqr() < 1.0E-8) {
            return;
        }
        Vec3 to = player.position().add(by);
        // The view stays as it is.
        player.connection.teleport(
                to.x,
                to.y,
                to.z,
                player.getYRot(),
                player.getXRot(),
                Set.of(RelativeMovement.Y_ROT, RelativeMovement.X_ROT));
        tracked.last = player.position();
        tracked.corrections++;
    }
}
