package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.combat.impl.Targets;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** The server sweeps the same consecutive tip positions that clients interpolate. */
final class DartShot {
    private final boolean extended;
    private final int blow;
    private final Vec3 origin, aim;
    private final Set<Integer> struck = new HashSet<>();
    private LivingEntity hit;

    LivingEntity takeHit() {
        var result = hit;
        hit = null;
        return result;
    }

    private int age, returning;
    private Vec3 tip, hand;
    private DartFrame frame;

    DartShot(ServerPlayer p, boolean extended, int blow) {
        this(p, extended, blow, extended ? DartMotion.LONG : DartMotion.SHORT);
    }

    private final DartMotion clip;
    private int elapsed;

    DartShot(ServerPlayer p, boolean extended, int blow, DartMotion clip) {
        this.clip = clip;
        this.extended = extended;
        this.blow = blow;
        hand = origin = tip = hand(p);
        aim =
                p.getEyePosition()
                        .add(p.getLookAngle().scale(extended ? 8 : 2.4))
                        .subtract(origin)
                        .normalize();

        frame = new DartFrame(p.getId(), extended, blow, tip, tip, clip, clip.start(blow), 0);
    }

    private static Vec3 right(Player p) {
        return Vec3.directionFromRotation(0, p.getYRot() + 90);
    }

    static Vec3 hand(Player p) {
        return p.getEyePosition().add(right(p).scale(.37)).add(0, -.68, 0);
    }

    DartFrame frame() {
        return frame;
    }

    boolean finished() {
        return clip == DartMotion.LONG || clip == DartMotion.OUT
                ? returning >= 5
                : elapsed >= clip.length(blow);
    }

    static Vec3 clip(Player p, Vec3 a, Vec3 b) {
        var hit =
                p.level()
                        .clip(
                                new ClipContext(
                                        a,
                                        b,
                                        ClipContext.Block.COLLIDER,
                                        ClipContext.Fluid.NONE,
                                        p));
        return hit.getType() == HitResult.Type.MISS ? b : hit.getLocation().lerp(a, .001);
    }

    DartFrame advance(ServerPlayer p) {
        elapsed++;
        if (clip == DartMotion.SHORT) return circle(p);
        if (clip == DartMotion.IN) {
            // The returning shot and turning cut are two contacts of SwitchIn.
            if (elapsed == 9) struck.clear();
            if (elapsed > 8) return circle(p);
            if (returning >= 5) {
                var last = tip;
                tip = hand = hand(p);
                return frame =
                        new DartFrame(p.getId(), false, blow, last, tip, clip, elapsed, elapsed);
            }
        }
        var old = tip;
        var before = hand;
        // Never sweep the gap left by a teleport.
        if (before.distanceToSqr(hand(p)) > 9) {
            returning = 5;
            tip = hand(p);
            frame = new DartFrame(p.getId(), extended, 0, tip, tip);
            return frame;
        }
        hand = hand(p);
        boolean back = age >= 3;
        Vec3 wanted;
        if (back) {
            wanted = old.lerp(hand, 1.0 / (5 - returning++));
        } else {
            age++;
            wanted = origin.add(aim.scale(8.0 * age / 3));
        }
        // Also shorten the line if a door shuts between the owner and the head.
        var travel = clip(p, old, wanted);
        tip = clip(p, hand, travel);
        if (tip != wanted) age = 3;
        frame =
                new DartFrame(
                        p.getId(),
                        extended,
                        blow,
                        old,
                        tip,
                        clip,
                        clip.start(blow) + elapsed,
                        elapsed);
        sweep(p, before, old, back, null, null);
        return frame;
    }

    private DartFrame circle(ServerPlayer p) {
        int time = clip.start(blow) + elapsed;
        int contact = clip == DartMotion.IN ? 15 : DartMotion.CONTACT[blow - 1];
        var start = tip;
        float yaw = (float) -Math.toRadians(p.getYRot());
        Vec3[] previous = null;
        for (int i = 0; i <= 3; i++) {
            double sample = time - 1 + i / 3.;
            var drawing = clip.at(sample);
            var pose = (clip == DartMotion.SHORT ? Guard.cut(sample, drawing) : drawing).points();
            var before = hand;
            var old = tip;
            hand = p.position().add(pose[6].yRot(yaw));
            tip = clip(p, hand, p.position().add(pose[18].yRot(yaw)));
            if (time == contact) {
                Vec3[] path = new Vec3[19];
                for (int j = 0; j < 19; j++) path[j] = p.position().add(pose[24 + j].yRot(yaw));
                if (i > 0) sweep(p, before, old, false, previous, path);
                previous = path;
            }
        }
        return frame = new DartFrame(p.getId(), extended, blow, start, tip, clip, time, elapsed);
    }

    private void sweep(
            ServerPlayer p, Vec3 before, Vec3 old, boolean back, Vec3[] previous, Vec3[] path) {
        var bounds = new AABB(old, tip).minmax(new AABB(before, hand)).inflate(.15);
        if (path != null)
            for (int i = 0; i < path.length; i++)
                bounds = bounds.minmax(new AABB(previous[i], path[i]).inflate(.1));
        for (var victim :
                p.level()
                        .getEntitiesOfClass(
                                LivingEntity.class, bounds, v -> Targets.sweptUp(p, v))) {
            if (struck.contains(victim.getId())) continue;
            var box = victim.getBoundingBox();
            int damage;
            if (path == null) damage = damage(box, before, hand, old, tip, back);
            else {
                damage = intersects(box.inflate(.1), old, tip) ? 6 : 0;
                for (int i = 1; i < path.length && damage == 0; i++)
                    if (damage(box, previous[i - 1], path[i - 1], previous[i], path[i], true) > 0)
                        damage = 2;
            }
            if (damage == 0) continue;
            var point = box.getCenter();
            if (clip(p, hand, point) != point) continue;
            struck.add(victim.getId());
            int protection = victim.invulnerableTime;
            victim.invulnerableTime = 0;
            if (!victim.hurt(p.damageSources().playerAttack(p), damage))
                victim.invulnerableTime = protection;
            else if (extended) hit = victim;
        }
    }

    static int damage(AABB box, Vec3 before, Vec3 hand, Vec3 old, Vec3 tip, boolean back) {
        if (intersects(box.inflate(.10), old, tip)) return back ? 2 : 6;
        // Sweep along the rope as well as across it. Sample spacing is below its diameter.
        var target = box.inflate(.06);
        int steps = (int) Math.ceil(Math.max(before.distanceTo(hand), old.distanceTo(tip)) / .10);
        for (int i = 0; i <= steps; i++) {
            double t = (double) i / Math.max(1, steps);
            if (intersects(target, before.lerp(hand, t), old.lerp(tip, t))) return 2;
        }
        return 0;
    }

    private static boolean intersects(AABB box, Vec3 a, Vec3 b) {
        return box.contains(a) || box.contains(b) || box.clip(a, b).isPresent();
    }
}
