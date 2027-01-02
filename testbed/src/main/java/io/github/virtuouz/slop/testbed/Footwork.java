package io.github.virtuouz.slop.testbed;

import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** Tick-driven world-space ankle targets. Drawing never advances the planner. */
final class Footwork {
    static final double PIXEL = .05859375,
            THIGH = 6 * PIXEL,
            SHIN = 4.75 * PIXEL,
            ANKLE = 1.25 * PIXEL,
            SOCKET = 1.9 * PIXEL;

    interface Floor {
        double top(Vec3 at);
    }

    private record State(
            Vec3[] feet, double turn, double belt, double amount, double phase, int support) {}

    private State before, now;
    private Guard guard;
    private Vec3 previous;
    private double phase, amount, turn, belt;
    private int settle, first;
    double cycles;

    int support() {
        return before == null ? 0 : before.support & now.support;
    }

    static double ease(double t) {
        t = Math.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }

    static double wrap(double t) {
        return Math.atan2(Math.sin(t), Math.cos(t));
    }

    void release() {
        guard = null;
    }

    void tick(Guard row, Vec3 root, double yaw, boolean sneak, Floor floor) {
        tick(row, root, yaw, sneak, floor, true);
    }

    void tick(Guard row, Vec3 root, double yaw, boolean sneak, Floor floor, boolean grounded) {
        var v = previous == null ? Vec3.ZERO : root.subtract(previous).multiply(1, 0, 1);
        boolean reset =
                guard != row
                        || v.length() > .8
                        || previous != null && Math.abs(previous.y - root.y) > 1.1;
        if (!reset && !grounded) {
            // No floor anchor on takeoff. Carry the two ankles with the jump
            // instead of forcing the hips down to reach the last plant.
            Vec3 travel = root.subtract(previous);
            previous = root;
            before = now;
            Vec3[] feet = {now.feet[0].add(travel), now.feet[1].add(travel)};
            now = new State(feet, turn, belt, amount, phase, 0);
            return;
        }
        previous = root;
        guard = row;
        if (reset) {
            turn = belt = yaw;
            amount = phase = 0;
            settle = 10;
            first = 0;
        }
        turn += wrap(yaw - turn) * .55;
        belt += wrap(turn - belt) * .35;
        double speed = v.length();
        boolean moving = !reset && speed > .04;
        double rate = Math.clamp(speed / .19, .55, 1);
        if (moving) {
            if (amount == 0) {
                first = row.front.yRot((float) belt).dot(v) * row.lead > 0 ? 1 : 0;
                phase = 0;
            }
            amount = Math.min(1, amount + .2);
            cycles += rate / 10;
            phase = (phase + rate) % 10;
            settle = 0;
        } else {
            if (!reset && settle == 10) {
                var front = row.front.scale(row.lead).yRot((float) yaw);
                if (Math.abs(wrap(yaw - now.belt)) > .12
                        || now.feet[0].subtract(root.subtract(front)).horizontalDistance() > .05
                        || now.feet[1].subtract(root.add(front)).horizontalDistance() > .05)
                    settle = 0;
            }
            amount = Math.max(0, amount - .12);
            settle = Math.min(10, settle + 1);
        }
        Vec3[] feet = new Vec3[2];
        int mask = 0;
        for (int k = 0; k < 2; k++) {
            int side = k * 2 - 1;
            Vec3 anchor = root.add(row.front.scale(side * row.lead).yRot((float) yaw));
            Vec3 old = reset ? anchor : now.feet[k];
            double lift = 0;
            if (moving) {
                double t = (phase + (k == first ? 0 : 5)) % 10;
                double hold = 2;
                var base = new Vec3(side * .132, 0, side * row.lead * .06).yRot((float) belt);
                double u = Math.max(0, (t - hold) / (10 - hold));
                double stride = t < hold ? hold / 2 - t : hold * (ease(u) - .5);
                var target =
                        root.add(base)
                                .add(
                                        v.normalize()
                                                .scale(
                                                        stride
                                                                * Math.max(.215, speed)
                                                                * Math.min(1, speed / .118)));
                if (t < hold && (amount < .45 || t >= rate)) {
                    anchor = old;
                    mask |= 1 << k;
                } else {
                    anchor = old.lerp(target, amount);
                    lift = .09 * Math.pow(Math.sin(Math.PI * u), 2);
                    if (t < 1) mask |= 1 << k;
                }
            } else if (!reset) {
                // Finish one boot before releasing the other, even during
                // a continuous turn. A second pivot can start next tick.
                int step = settle - (k == first ? 5 : 0);
                if (step > 0 && step <= 5 && !(settle == 10 && now.support == 3)) {
                    anchor = old.lerp(anchor, 1. / (6 - step));
                    lift = .065 * Math.sin(step * Math.PI / 5);
                } else {
                    anchor = old;
                    mask |= 1 << k;
                }
            }
            double y = floor.top(anchor);
            feet[k] = new Vec3(anchor.x, y + lift, anchor.z);
        }
        // Keep the last stationary heading until the next actual pivot.
        double planted =
                !reset && !moving && settle == 10 && now.support == 3 && mask == 3
                        ? now.belt
                        : belt;
        if (!moving && settle == 10) mask = 3;
        var next = new State(feet, turn, planted, amount, phase, mask);
        before = reset ? next : now;
        now = next;
    }

    DartMotion.Pose draw(
            Vec3 root,
            float yaw,
            float pitch,
            double partial,
            boolean sneak,
            double clock,
            DartMotion.Pose attack,
            double weight) {
        var q = guard.rest.rotations().clone();
        var a = guard.rest.points().clone();
        double w = ease(before.amount + (now.amount - before.amount) * partial);
        double body = before.turn + wrap(now.turn - before.turn) * partial - yaw;
        double lower = before.belt + wrap(now.belt - before.belt) * partial - yaw;
        double chest = body + guard.chest + (guard.walk - guard.chest) * w;
        double pelvis = lower + guard.belt + (-guard.lead * .52 - guard.belt) * w;
        double beat =
                Math.sin(
                        (before.phase + ((now.phase - before.phase + 10) % 10) * partial)
                                * Math.PI
                                / 5);
        double height =
                guard.height + (.649 + .011 * beat * beat - guard.height) * w - (sneak ? .095 : 0);
        var pads = new Vec3[2];
        for (int k = 0; k < 2; k++) {
            pads[k] = before.feet[k].lerp(now.feet[k], partial).subtract(root).yRot(-yaw);
            var socket = new Vec3((k * 2 - 1) * SOCKET, 0, 0).yRot((float) pelvis);
            double reach =
                    Math.sqrt(
                            Math.max(
                                    .12,
                                    .629 * .629
                                            - pads[k].subtract(socket).horizontalDistanceSqr()));
            height = Math.min(height, Math.max(.09, pads[k].y + ANKLE + reach));
        }
        var delta = new Quaternionf().rotationY((float) (chest - guard.restChest()));
        q[1] = new Quaternionf(delta).mul(q[1]);
        q[2] = new Quaternionf().rotationY((float) pelvis);
        q[0] = new Quaternionf().rotationX(pitch);
        var hip = new Vec3(0, height, 0);
        for (int i : new int[] {1, 3, 4, 5, 6, 11, 12, 13})
            a[i] = hip.add(new Vec3(delta.transform(a[i].subtract(a[0]).toVector3f())));
        a[0] = hip;
        guard.arms(a, w, beat, clock);
        for (int k = 0; k < 2; k++) {
            int side = k * 2 - 1, j = 7 + 7 * k;
            double angle =
                    lower + (side == guard.lead ? 0 : guard.turn * (1 - w) - guard.lead * .297 * w);
            q[k + 3] = new Quaternionf().rotationY((float) angle);
            a[j] = hip.add(new Vec3(side * SOCKET, 0, 0).yRot((float) pelvis));
            solve(a, j, pads[k], pelvis + (.84 - .81 * w) * wrap(angle - pelvis));
        }
        var base = new DartMotion.Pose(a, q);
        if (weight <= 0) return base;
        var out = base.mix(attack, weight);
        var points = out.points().clone();
        var rotations = out.rotations().clone();
        double legs = weight * (1 - w);
        for (int k = 0; k < 2; k++) {
            int j = 7 + k * 7;
            points[j] = a[j].lerp(attack.points()[j], legs);
            var target = attack.points()[j + 2].add(0, -ANKLE, 0);
            var sole = pads[k].lerp(target, legs);
            rotations[k + 3] =
                    new Quaternionf(q[k + 3]).slerp(attack.rotations()[k + 3], (float) legs);
            solve(points, j, sole, pelvis);
        }
        points[0] = a[0].lerp(attack.points()[0], legs);
        return new DartMotion.Pose(points, rotations);
    }

    static void solve(Vec3[] p, int h, Vec3 sole, double angle) {
        var delta = sole.add(0, ANKLE, 0).subtract(p[h]);
        var axis = delta.lengthSqr() < 1e-10 ? new Vec3(0, -1, 0) : delta.normalize();
        double d = Math.clamp(delta.length(), THIGH - SHIN + .00001, THIGH + SHIN - .00001);
        var pole = new Vec3(Math.sin(angle), 0, Math.cos(angle));
        var bend = pole.subtract(axis.scale(axis.dot(pole))).normalize();
        double along = (THIGH * THIGH - SHIN * SHIN + d * d) / (2 * d);
        p[h + 1] =
                p[h].add(axis.scale(along))
                        .add(bend.scale(Math.sqrt(Math.max(0, THIGH * THIGH - along * along))));
        p[h + 2] = p[h].add(axis.scale(d));
        p[h + 3] = p[h + 2].add(0, -ANKLE, 0);
    }
}
