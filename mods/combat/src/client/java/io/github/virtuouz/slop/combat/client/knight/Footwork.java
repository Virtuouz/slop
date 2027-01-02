package io.github.virtuouz.slop.combat.client.knight;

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
    // Keep one travel vector for each swing. A turn can redirect the next foot.
    private final Vec3[] travel = {Vec3.ZERO, Vec3.ZERO};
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

    void tick(Guard row, Vec3 root, double yaw, boolean driven, Floor floor) {
        var v = previous == null ? Vec3.ZERO : root.subtract(previous).multiply(1, 0, 1);
        boolean reset =
                guard != row
                        || v.length() > .32
                        || previous != null && Math.abs(previous.y - root.y) > 1.1;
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
        // Graph travel and knockback move the root without a walking input.
        boolean moving = !reset && !driven && speed > .012;
        double rate = Math.clamp(speed / .19, .55, .75);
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
                if (t < rate || t >= hold && t < hold + rate || amount <= .2)
                    travel[k] =
                            v.normalize().scale(Math.max(.17, speed) * Math.min(1, speed / .118));
                double u = Math.max(0, (t - hold) / (10 - hold));
                double stride = t < hold ? hold / 2 - t : hold * (ease(u) - .5);
                var target = root.add(base).add(travel[k].scale(stride));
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

    KnightMotion.Pose draw(
            Vec3 root,
            float yaw,
            float pitch,
            double partial,
            boolean sneak,
            double clock,
            KnightMotion.Pose attack,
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
                                    .610 * .610
                                            - pads[k].subtract(socket).horizontalDistanceSqr()));
            height = Math.min(height, Math.max(.09, pads[k].y + ANKLE + reach));
        }
        var delta = new Quaternionf().rotationY((float) (chest - guard.chest));
        q[1] = new Quaternionf(delta).mul(q[1]);

        q[0] = new Quaternionf().rotationX(pitch);
        var hip = new Vec3(0, height, 0);
        for (int i : new int[] {1, 3, 4, 5, 6, 11, 12, 13})
            a[i] = hip.add(new Vec3(delta.transform(a[i].subtract(a[0]).toVector3f())));
        a[0] = hip;
        // The shoulder girdle rolls behind the shield on alternate supports.
        var roll = new Quaternionf().rotationZ((float) (.035 * w * beat));
        q[1] = new Quaternionf(roll).mul(q[1]);
        for (int i : new int[] {1, 3, 4, 5, 6, 11, 12, 13})
            a[i] = hip.add(new Vec3(roll.transform(a[i].subtract(hip).toVector3f())));
        q[2] = new Quaternionf(delta).mul(q[2]);
        a[10] = a[6];
        a[17] = a[13].add(new Vec3(q[3].transform(new org.joml.Vector3f(0, 0, .215f))));
        for (int k = 0; k < 2; k++) {
            int side = k * 2 - 1, j = 7 + 7 * k;
            double angle =
                    lower + (side == guard.lead ? 0 : guard.turn * (1 - w) - guard.lead * .297 * w);
            q[k + 4] = new Quaternionf().rotationY((float) angle);
            a[j] = hip.add(new Vec3(side * SOCKET, 0, 0).yRot((float) pelvis));
            solve(a, j, pads[k], pelvis + (.84 - .81 * w) * wrap(angle - pelvis));
        }
        var base = new KnightMotion.Pose(a, q);
        if (weight <= 0) return base;
        if (weight == 1 && w == 0) return attack;
        var out = base.mix(attack, weight);
        if (w == 0) return out;
        var legs = base.mix(attack, weight * (1 - w));
        var shift = legs.points()[0].subtract(out.points()[0]);
        for (int i = 0; i < 18; i++)
            out.points()[i] =
                    i >= 7 && i <= 9 || i >= 14 && i <= 16
                            ? legs.points()[i]
                            : out.points()[i].add(shift);
        for (int i : new int[] {4, 5}) out.rotations()[i] = legs.rotations()[i];
        return out;
    }

    static void solve(Vec3[] p, int h, Vec3 sole, double angle) {
        var delta = sole.add(0, ANKLE, 0).subtract(p[h]);
        var axis = delta.lengthSqr() < 1e-10 ? new Vec3(0, -1, 0) : delta.normalize();
        double d = Math.clamp(delta.length(), THIGH - SHIN + .00001, .610);
        var pole = new Vec3(Math.sin(angle), 0, Math.cos(angle));
        var bend = pole.subtract(axis.scale(axis.dot(pole))).normalize();
        bend(p, h, d, axis, bend);
    }

    static void bend(Vec3[] p, int h, double d, Vec3 axis, Vec3 bend) {
        double along = (THIGH * THIGH - SHIN * SHIN + d * d) / (2 * d);
        p[h + 1] =
                p[h].add(axis.scale(along))
                        .add(bend.scale(Math.sqrt(Math.max(0, THIGH * THIGH - along * along))));
        p[h + 2] = p[h].add(axis.scale(d));
    }
}
