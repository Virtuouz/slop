package io.github.virtuouz.slop.bosses.test;

import io.github.virtuouz.slop.bosses.attack.AttackEffect;
import io.github.virtuouz.slop.bosses.attack.Track;
import io.github.virtuouz.slop.bosses.beast.Arc;
import io.github.virtuouz.slop.bosses.beast.BeastAttacks;
import io.github.virtuouz.slop.bosses.beast.Ground;
import io.github.virtuouz.slop.bosses.beast.Orbs;
import io.github.virtuouz.slop.bosses.beast.PoolStage;
import io.github.virtuouz.slop.bosses.entity.Boss;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Someone who fights the eclipse's beast by script. They know only what is to be seen, and that
 * late: what they do in a tick answers what was there {@link #DELAY} ticks before. They go no
 * faster than a sprint and never roll, so that whatever they get away from can be stepped out of.
 */
final class Fencer {
    /** A message's way there and back of 150 ms, and a quarter of a second to understand it. */
    static final int DELAY = 8;

    /** Blocks in a tick, at a sprint. */
    static final double SPRINT = 0.28;

    // A netherite sword with Sharpness V, struck whenever it is ready.
    private static final float SWORD = 11;
    private static final int READY = 13;
    private static final double REACH = 3;
    // So near to her middle they go, as far as their sword reaches.
    private static final double FIGHTS = 3.3;

    /** Something to be out of. */
    private record Danger(Predicate<Vec3> covers) {}

    /** What there was to be seen in one tick. */
    private record Sight(List<Danger> dangers, Vec3 her, boolean gone, boolean swings, Vec3 ring) {}

    final ServerPlayer player;
    private final Scene scene;
    private final Boss boss;
    private final boolean careful;
    private final Deque<Sight> seen = new ArrayDeque<>();
    private int rests;
    int blows;

    /**
     * @param careful whether they answer what they see, or only strike
     */
    Fencer(Scene scene, ServerPlayer player, Boss boss, boolean careful) {
        this.scene = scene;
        this.player = player;
        this.boss = boss;
        this.careful = careful;
    }

    void tick() {
        seen.addLast(look());
        if (!player.isAlive() || boss.isRemoved() || seen.size() <= DELAY) {
            return;
        }
        Sight sight = seen.removeFirst();
        Vec3 way = careful ? careful(sight) : toward(sight.her(), sight.gone() ? 6 : FIGHTS);
        Vec3 to = player.position().add(way.scale(SPRINT));
        Vec3 land = Ground.surface(scene.level, to.x, to.z, to.y);
        // They don't walk into the edge of the floor.
        if (onFloor(to)) {
            scene.move(player, land);
        }
        strike();
    }

    private void strike() {
        AABB body = boss.getBoundingBox();
        Vec3 eye = player.getEyePosition();
        Vec3 near =
                new Vec3(
                        Math.clamp(eye.x, body.minX, body.maxX),
                        Math.clamp(eye.y, body.minY, body.maxY),
                        Math.clamp(eye.z, body.minZ, body.maxZ));
        if (--rests <= 0 && !boss.isGone() && near.distanceTo(eye) <= REACH) {
            scene.hit(boss, player, SWORD);
            blows++;
            rests = READY;
        }
    }

    private Vec3 careful(Sight sight) {
        List<Danger> dangers = sight.dangers();
        Vec3 here = player.position();
        if (sight.ring() != null) {
            // Into the ring, and to her.
            return toward(sight.ring(), 1.6);
        }
        if (dangers.stream().anyMatch(danger -> danger.covers().test(here))) {
            return out(dangers);
        }
        if (sight.swings()) {
            // She raises a scythe: away, until it has come down.
            return away(dangers, sight.her());
        }
        if (sight.gone()) {
            return Vec3.ZERO;
        }
        return clear(dangers, toward(sight.her(), FIGHTS));
    }

    /** Wherever they get farthest from her, along the edge of the floor too. */
    private Vec3 away(List<Danger> dangers, Vec3 her) {
        Vec3 best = Vec3.ZERO;
        double most = 0;
        for (int i = 0; i < 24; i++) {
            double angle = Math.PI * 2 * i / 24;
            Vec3 way = new Vec3(Math.cos(angle), 0, Math.sin(angle));
            Vec3 there = player.position().add(way.scale(2.5));
            double far = there.subtract(her).horizontalDistance();
            if (far > most && onFloor(there) && !clear(dangers, way).equals(Vec3.ZERO)) {
                most = far;
                best = way;
            }
        }
        return best;
    }

    private boolean onFloor(Vec3 at) {
        return Math.abs(at.x - scene.floor.getX()) < 23 && Math.abs(at.z - scene.floor.getZ()) < 23;
    }

    /** That way, unless it leads into something. */
    private Vec3 clear(List<Danger> dangers, Vec3 way) {
        Vec3 next = player.position().add(way.scale(SPRINT * 2));
        return dangers.stream().anyMatch(danger -> danger.covers().test(next)) ? Vec3.ZERO : way;
    }

    /** The shortest way out of all of them. */
    private Vec3 out(List<Danger> dangers) {
        for (double far = 0.25; far < 8; far += 0.25) {
            for (int i = 0; i < 24; i++) {
                double angle = Math.PI * 2 * i / 24;
                Vec3 way = new Vec3(Math.cos(angle), 0, Math.sin(angle));
                Vec3 there = player.position().add(way.scale(far));
                if (onFloor(there)
                        && dangers.stream().noneMatch(danger -> danger.covers().test(there))) {
                    return way;
                }
            }
        }
        return Vec3.ZERO;
    }

    private Vec3 toward(Vec3 to, double until) {
        Vec3 way = to.subtract(player.position()).multiply(1, 0, 1);
        return way.length() <= until ? Vec3.ZERO : way.normalize();
    }

    private Sight look() {
        List<Danger> dangers = new ArrayList<>();
        Vec3 ring = null;
        for (AttackEffect effect :
                scene.level.getEntitiesOfClass(
                        AttackEffect.class, new AABB(scene.floor).inflate(60))) {
            CompoundTag shape = effect.shape();
            Vec3 at = effect.position();
            if (effect.isKind(BeastAttacks.SLASH)) {
                if (effect.age() < shape.getInt("warn") + 3) {
                    dangers.add(inside(Arc.load(shape, at)));
                }
            } else if (effect.isKind(BeastAttacks.POOL)) {
                if (effect.stage() == PoolStage.UPPERCUT || effect.stage() == PoolStage.SWIPE) {
                    if (effect.stageAge() < shape.getInt("warn") + 3) {
                        dangers.add(inside(Arc.load(shape, at)));
                    }
                }
            } else if (effect.isKind(BeastAttacks.PORTAL)) {
                Vec3 way = Vec3.directionFromRotation(0, shape.getFloat("yaw"));
                double half = shape.getDouble("width") / 2 + 0.4;
                Track lane = Ground.lane(scene.level, at, way, shape.getDouble("length"));
                if (effect.age() < shape.getInt("warn") + shape.getInt("flight")) {
                    dangers.add(
                            new Danger(one ->
                                    lane.touches(
                                            new AABB(one, one.add(0, 1.8, 0)),
                                            -0.6,
                                            lane.length() + 0.6,
                                            half,
                                            0,
                                            3)));
                }
            } else if (effect.isKind(BeastAttacks.VOLLEY)) {
                boolean over =
                        effect.stage() > 0 && effect.stageAge() > Orbs.load(shape, at).flight();
                ring = over ? null : at;
            }
        }
        return new Sight(
                dangers,
                boss.position(),
                boss.isGone(),
                boss.animation().startsWith("swipe"),
                ring);
    }

    /** With some room, as nobody stands right at a line. */
    private static Danger inside(Arc arc) {
        Arc wide =
                new Arc(arc.at(), arc.yaw(), arc.radius() + 0.4, Math.min(180, arc.half() + 8), 0);
        return new Danger(one -> {
            Vec3 way = one.subtract(arc.at()).multiply(1, 0, 1);
            double cos = way.normalize().dot(arc.front());
            return way.length() < 0.6
                    || way.length() <= wide.radius()
                            && Math.toDegrees(Math.acos(Math.clamp(cos, -1, 1))) <= wide.half();
        });
    }
}
