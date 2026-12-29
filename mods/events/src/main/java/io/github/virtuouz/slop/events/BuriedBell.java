package io.github.virtuouz.slop.events;

import com.google.gson.JsonObject;
import io.github.virtuouz.slop.core.api.event.EventActions;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Bell Under the Ground. It knows only where somebody last ran or jumped. Under the ground it
 * is no creature, just a place that comes nearer; its body exists only while it is up.
 */
final class BuriedBell extends Encounter {
    record Options(String look, int health, int damage, int strokeTicks, int steps) {}

    private static final Component NAME = Component.literal("the Bell Under the Ground");
    private static final int QUIET = 3;
    private static final int WARNING = 34;
    private static final double BURST = 2.5;
    private static final double REACH = 5.5;
    private static final double SLAM = 2;
    private static final int WIND_UP = 18;
    private static final int STUCK = 34;
    private static final int PATIENCE = 200;

    /** For how many ticks the ground shows a stroke. */
    private static final int SHAKING = 56;

    /** What it has heard of one player. */
    private static final class Ear {
        Vec3 last;
        boolean ground;
        double moved;
    }

    private final Options options;
    private final Map<UUID, Ear> ears = new HashMap<>();
    private final Set<UUID> fought = new HashSet<>();
    private Vec3 at;
    private Vec3 before;
    private int shaken; // for how long since the last stroke
    private Vec3 noise;
    private int near; // 0 far off, options.steps right below
    private int quiet;
    private int leaving = -1;
    private int rising = -1;
    private int silence;
    private boolean heard;
    @Nullable private Figure body;
    private float health;
    private int dead;
    private Vec3 aim;

    private BuriedBell(Options options) {
        this.options = options;
        health = options.health;
    }

    static Supplier<EventActions.Action> read(JsonObject json) {
        var f = new Fields(json, "look", "health", "damage", "stroke_ticks", "steps");
        var options =
                new Options(
                        json.has("look") ? f.text("look") : "buried_bell",
                        f.number("health", 1, 1000, 60),
                        f.number("damage", 0, 100, 9),
                        f.number("stroke_ticks", 30, 400, 90),
                        f.number("steps", 1, 12, 4));
        return () -> new BuriedBell(options);
    }

    @Override
    void begin() {
        var player = nearest(context.origin().getCenter());
        if (player == null) {
            finish(Set.of());
            return;
        }
        noise = player.position();
        at = noise.add(way(player.getRandom().nextInt(360)).scale(26));
        before = at;
        shaken = SHAKING;
    }

    @Override
    void step() {
        if (body != null) {
            above();
            return;
        }
        listen();
        if (rising >= 0) {
            rise();
            return;
        }
        if (age % options.strokeTicks == 40 % options.strokeTicks) {
            before = at;
            shaken = 0;
            stroke();
        }
        if (shaken < SHAKING) shake(shaken++ / (double) SHAKING);
        if (age % 20 == 0) context.follow(BlockPos.containing(noise));
    }

    /** Running and jumping, nothing else. */
    private void listen() {
        for (var player : players()) {
            var ear = ears.computeIfAbsent(player.getUUID(), id -> new Ear());
            var pos = player.position();
            if (ear.last != null) {
                double way = Math.sqrt(pos.subtract(ear.last).horizontalDistanceSqr());
                ear.moved += way;
                boolean jumped = ear.ground && !player.onGround() && pos.y - ear.last.y > 0.25;
                boolean runs = player.isSprinting() && player.onGround() && way > 0.05;
                if (runs || jumped) noticed(player, jumped);
            }
            ear.last = pos;
            ear.ground = player.onGround();
        }
    }

    private void noticed(ServerPlayer player, boolean jumped) {
        noise = player.position();
        silence = 0;
        // It answers steps from below, so that one can find out what it hears.
        if (!heard || jumped || age % 9 == 0) {
            var below = beneath();
            sound(below, SoundEvents.DEEPSLATE_HIT, 1.1, 0.5);
            dust(at, 5, 0.6);
        }
        heard = true;
    }

    private Vec3 beneath() {
        double depth = 3 + 9.0 * (options.steps - Math.min(near, options.steps)) / options.steps;
        return new Vec3(at.x, noise.y - depth, at.z);
    }

    private void stroke() {
        if (leaving >= 0) {
            at = at.add(flat(at.subtract(noise).add(0.01, 0, 0)).scale(12));
            near = Math.max(0, near - 1);
            toll(0.55);
            if (++leaving >= 3) finish(Set.of());
            return;
        }
        boolean still = players().stream().allMatch(this::stood);
        ears.values().forEach(ear -> ear.moved = 0);
        if (heard) {
            near++;
            quiet = 0;
        } else if (still && near > 0) quiet++;
        // With nobody running it still finds its way here, but never up.
        else if (near == 0) near = 1;
        heard = false;
        double left = 26.0 * (options.steps - Math.min(near, options.steps)) / options.steps;
        var from = at.subtract(noise);
        at = noise.add(from.horizontalDistance() < 0.5 ? Vec3.ZERO : flat(from).scale(left));
        toll(1);
        // Fourteen strokes without a catch, and it has lost interest.
        if (quiet >= QUIET || age > options.strokeTicks * 14) leaving = 0;
        else if (near >= options.steps) rising = 0;
    }

    private boolean stood(ServerPlayer player) {
        var ear = ears.get(player.getUUID());
        return ear == null || ear.moved < 0.8;
    }

    private void toll(double strength) {
        var from = beneath();
        double close = (double) near / options.steps;
        ring(from, strength, 0.5);
        hear(from, SoundEvents.BELL_RESONATE, strength * 0.7, 0.5);
        hear(from, SoundEvents.WARDEN_HEARTBEAT, strength * close, 0.5);
        dust(at, 10 + near * 6, 1);
    }

    /**
     * The same story for the eyes. A furrow of trembling earth runs to where it is now, and a ring
     * around everybody closes in, or opens and fades when it moves on.
     */
    private void shake(double part) {
        if (shaken % 2 == 0) return;
        if (before.distanceToSqr(at) > 1) dust(before.lerp(at, part), 22, 1.1);
        // With each quiet stroke it knows less well where they are.
        double close = (double) near / options.steps * (1 - quiet * 0.2);
        boolean goes = leaving >= 0;
        double wide = goes ? 3 + 8 * part : 8 - 4.5 * close * Math.min(1, part * 1.5);
        int count = (int) Math.round(goes ? 6 * (1 - part) : 2 + 5 * close);
        for (var player : players())
            for (int i = 0; i < 16; i++)
                dust(player.position().add(way(i * 22.5 + shaken * 5).scale(wide)), count, 0.5);
    }

    /** The game plays its bell twelve times as loud as it is told to. */
    private void ring(Vec3 from, double strength, double pitch) {
        hear(from, SoundEvents.BELL_BLOCK, strength / 12, pitch);
    }

    /**
     * One has to hear from which side it comes and that it comes nearer, but the game's own sounds
     * are either silent beyond 16 blocks or equally loud all the way. So each player gets it from
     * close by, on the right side, as loud as it should be.
     */
    private void hear(Vec3 from, SoundEvent sound, double strength, double pitch) {
        for (var player : players()) {
            var way = from.subtract(player.getEyePosition());
            double far = way.length();
            double loud = strength / (1 + Math.pow(far / 11, 1.5));
            var at = player.getEyePosition().add(way.normalize().scale(Math.min(far, 4)));
            player.connection.send(
                    new ClientboundSoundPacket(
                            BuiltInRegistries.SOUND_EVENT.wrapAsHolder(sound),
                            SoundSource.HOSTILE,
                            at.x,
                            at.y,
                            at.z,
                            (float) loud,
                            (float) pitch,
                            level.getRandom().nextLong()));
        }
    }

    /** The ground trembles above it. */
    private void dust(Vec3 where, int count, double wide) {
        var floor = floor(where);
        if (floor == null) return;
        level.sendParticles(
                new BlockParticleOption(ParticleTypes.BLOCK, level.getBlockState(floor)),
                where.x,
                floor.getY() + 1.05,
                where.z,
                count,
                wide * 0.5,
                0.05,
                wide * 0.5,
                0.16);
    }

    /** Solid ground at about this height. */
    @Nullable
    private BlockPos floor(Vec3 where) {
        var pos = BlockPos.containing(where.x, where.y + 2, where.z).mutable();
        for (int i = 0; i < 7; i++) {
            if (level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) == null)
                return null;
            if (level.getBlockState(pos).isFaceSturdy(level, pos, Direction.UP)) return pos;
            pos.move(0, -1, 0);
        }
        return null;
    }

    private void rise() {
        if (rising == 0) {
            var floor = floor(noise);
            // Not through what somebody built, and not into a wall.
            if (floor == null
                    || io.github.virtuouz.slop.core.api.placed.PlacedBlocks.isPlaced(level, floor)
                    || !level.getBlockState(floor.above())
                            .getCollisionShape(level, floor.above())
                            .isEmpty()
                    || !level.getBlockState(floor.above(2)).isAir()) {
                rising = -1;
                near = options.steps - 1;
                return;
            }
            at = Vec3.atBottomCenterOf(floor.above());
            ring(at, 0.8, 0.6);
        }
        if (rising % 4 == 0) {
            sound(at, SoundEvents.ROOTED_DIRT_BREAK, 1.6, 0.5 + rising * 0.01);
            for (int i = 0; i < 12; i++)
                dust(at.add(way(i * 30).scale(BURST * (0.55 + 0.45 * (rising % 8) / 4))), 3, 0.3);
        }
        if (rising % 11 == 10) ring(at, 0.7, 0.7 + rising * 0.012);
        if (++rising < WARNING) return;
        rising = -1;
        body = new Figure(level, options.look, NAME, options.health);
        body.setHealth(health);
        body.hurtSound = SoundEvents.ANVIL_LAND;
        body.struck = this::struck;
        var guest = nearest(at);
        add(body, at, guest == null ? 0 : yaw(guest.position().subtract(at)));
        body.setSilent(false);
        body.state("rise");
        silence = 0;
        sound(at, SoundEvents.ROOTED_DIRT_BREAK, 2, 0.5);
        sound(at, SoundEvents.GENERIC_EXPLODE.value(), 0.9, 0.6);
        ring(at, 1, 0.5);
        dust(at, 90, 2.4);
        strike(at, BURST, true);
    }

    private boolean struck(ServerPlayer player, float amount) {
        fought.add(player.getUUID());
        noise = player.position();
        heard = true;
        silence = 0;
        return true;
    }

    private void strike(Vec3 where, double range, boolean up) {
        for (var player : players()) {
            var off = player.position().subtract(where);
            if (off.horizontalDistanceSqr() > range * range || Math.abs(off.y) > 1.6) continue;
            if (!player.hurt(level.damageSources().mobAttack(body), options.damage)) continue;
            var push = flat(off.add(0.01, 0, 0)).scale(0.6);
            player.push(push.x, up ? 0.55 : 0.25, push.z);
            player.hurtMarked = true;
        }
    }

    private void above() {
        if (body.isDeadOrDying()) {
            if (dead++ == 0) {
                ring(at, 1, 0.5);
                sound(at, SoundEvents.ANVIL_LAND, 1, 0.5);
            }
            // The body falls in its own time.
            if (dead == 19) dust(at, 50, 1.6);
            if (dead >= 20) finish(fought);
            return;
        }
        if (body.isRemoved()) {
            finish(Set.of());
            return;
        }
        listen();
        silence++;
        health = body.getHealth();
        int since = body.since();
        switch (body.state()) {
            case "rise" -> {
                if (since >= 24) body.state("listen");
            }
            case "listen" -> {
                var toward = noise.subtract(at);
                if (toward.horizontalDistance() > 0.3)
                    body.turn(Mth.approachDegrees(body.getYRot(), yaw(toward), 7));
                if (heard && toward.horizontalDistance() < REACH && since > 8) {
                    heard = false;
                    double far = Math.clamp(toward.horizontalDistance(), 1.2, 3.6);
                    aim = at.add(flat(toward.add(0.01, 0, 0)).scale(far));
                    body.turn(yaw(aim.subtract(at)));
                    body.state("slam");
                    sound(at, SoundEvents.BELL_RESONATE, 1.4, 0.7);
                } else if (silence > PATIENCE || toward.horizontalDistance() > REACH + 3) {
                    body.state("dive");
                    sound(at, SoundEvents.ROOTED_DIRT_BREAK, 2, 0.5);
                }
            }
            case "slam" -> {
                if (since < WIND_UP && since % 4 == 0) dust(aim, 6, 1.4);
                if (since == WIND_UP) {
                    strike(aim, SLAM, false);
                    dust(aim, 60, 2);
                    sound(aim, SoundEvents.GENERIC_EXPLODE.value(), 0.7, 0.8);
                    ring(aim, 0.7, 0.6);
                }
                if (since >= WIND_UP + STUCK) {
                    heard = false;
                    body.state("listen");
                }
            }
            case "dive" -> {
                if (since % 3 == 0) dust(at, 14, 1.6);
                if (since >= 26) {
                    body.discard();
                    body = null;
                    age = 1;
                    near = Math.max(0, options.steps - 2);
                    // Nothing to hear any more, or somebody who runs from it.
                    if (silence > PATIENCE) leaving = 0;
                }
            }
            default -> body.state("listen");
        }
        if (body != null && !body.state().equals("listen") && since > 4 && silence > 2)
            heard = false;
    }

    // For tests.
    int near() {
        return near;
    }

    @Nullable
    Figure body() {
        return body;
    }
}
