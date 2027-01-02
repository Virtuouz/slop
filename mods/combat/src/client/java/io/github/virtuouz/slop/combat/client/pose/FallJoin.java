package io.github.virtuouz.slop.combat.client.pose;

import io.github.virtuouz.slop.combat.impl.Knockdown;
import io.github.virtuouz.slop.combat.impl.pose.Limb;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Two rendered samples per body. A change of drawing continues the outgoing tangent, then follows
 * the new moving target with zero residual speed at the end.
 */
final class FallJoin {
    enum Drawing {
        STAND,
        HIT,
        FALL,
        ROLL
    }

    private record Sample(double time, float yaw, Limb[] joints) {}

    private Sample last, previous, from, before;
    private Drawing drawing;
    private float duration;
    private float facing;
    private boolean outOfRoll;

    private Knockdown.Phase phase;
    private long start;
    private int span;
    private float offset;

    // Packets can arrive between two pictures of one tick. Run the clip on one
    // continuous local clock. Carry the fraction still to play into the next phase.
    float tick(Knockdown.Motion motion, long serverTime, double now) {
        if (phase != motion.phase() || start != motion.start()) {
            float entry =
                    switch (motion.phase()) {
                        case FALL, DROP -> 0;
                        case LIE -> phase == Knockdown.Phase.DROP ? 6 : 8;
                        case RISE -> 20;
                    };
            double age = Math.clamp(serverTime - motion.start(), 0, motion.ticks());
            double origin = Math.floor(now) - age;
            if (phase != null && motion.phase().ordinal() == phase.ordinal() + 1) {
                origin = Math.clamp(phaseStart + span, now - 1.5, now + 1.5);
                // A prone body waits at frame 20 for clearance. Never jump
                // ahead by the time it spent there waiting for the packet.
                if (phase == Knockdown.Phase.LIE && last != null)
                    origin = Math.max(origin, last.time);
            }
            // A drop holds the last airborne key. Play the landing from there,
            // even if the tracking packet arrived a tick after ground contact.
            if (phase == Knockdown.Phase.DROP && motion.phase() == Knockdown.Phase.LIE)
                origin = now;
            phaseStart = origin;
            phase = motion.phase();
            span = motion.ticks();
            start = motion.start();
            offset = entry;
        }
        // A late packet must not hold the last falling frame and then skip
        // the first lying frame. Both are on the same authored timeline.
        float elapsed =
                (float)
                        Math.clamp(
                                now - phaseStart,
                                phase == Knockdown.Phase.FALL ? 0 : -1.5,
                                span + 1.5);
        if (phase == Knockdown.Phase.DROP)
            return Math.clamp(6 * elapsed / Math.max(1, span - 2), 0, 6);
        if (elapsed > span && phase == Knockdown.Phase.FALL) return 8 + elapsed - span;
        if (elapsed > span) elapsed = span;
        // Ease out of the held pose as the remote body interpolates to the floor.
        if (phase == Knockdown.Phase.LIE && offset == 6) {
            float t = Math.max(0, elapsed / span);
            return 6 + 14 * t * t * (3 - 2 * t);
        }
        if (phase == Knockdown.Phase.FALL && motion.strength() > 1.5)
            return Math.min(6, 6 * elapsed / (span - 2)) + Math.max(0, elapsed - span + 2);
        return offset
                + elapsed
                        * (phase == Knockdown.Phase.FALL
                                ? 8
                                : phase == Knockdown.Phase.LIE ? 20 - offset : 10)
                        / span;
    }

    private double phaseStart;
    private final Quaternionf[] target = new Quaternionf[6];

    // The closest arc can change sides halfway through a join when a shoulder
    // passes 180 degrees. Pick it once and follow that quaternion hemisphere.
    private Quaternionf turn(int index, Quaternionf a, Quaternionf b, float t) {
        var previousTarget = target[index];
        var q = new Quaternionf(b);
        if (q.dot(previousTarget == null ? a : previousTarget) < 0) q.mul(-1f);
        target[index] = q;
        float dot = Math.clamp(a.dot(q), -1, 1);
        if (dot > .999f) return new Quaternionf(a).nlerp(q, t);
        double angle = Math.acos(dot);
        return new Quaternionf(a)
                .mul((float) Math.sin(angle * (1 - t)))
                .add(new Quaternionf(q).mul((float) Math.sin(angle * t)))
                .normalize();
    }

    float face(Drawing next, double now, float yaw) {
        if (last != null && (now < last.time || now - last.time > 1.5)) {
            previous = last = from = before = null;
        }
        if (next != Drawing.FALL) phase = null;
        if (next != drawing) {
            java.util.Arrays.fill(target, null);
            outOfRoll = drawing == Drawing.ROLL && next == Drawing.STAND;
            drawing = next;
            duration = next == Drawing.FALL || next == Drawing.HIT ? 2 : 3;
            from = last;
            before = previous;
        }
        if (from != null && now >= from.time + duration) from = before = null;
        facing = yaw;
        if (from != null) {
            float t = progress(now);
            float start = from.yaw;
            if (before != null) start += Mth.wrapDegrees(start - before.yaw) * advance(t);
            facing = start + Mth.wrapDegrees(yaw - start) * weight(t);
        }
        return facing;
    }

    private float progress(double now) {
        return (float) Math.clamp((now - from.time) / duration, 0, 1);
    }

    private static float weight(float t) {
        return t * t * (3 - 2 * t);
    }

    // (1-smoothstep(t)) / (1+2t) = (1-t)^2, the cubic Hermite velocity term.
    private float advance(float t) {
        return (float) (duration * t / ((1 + 2 * t) * (from.time - before.time)));
    }

    private static Limb mix(Limb a, Limb b, float t) {
        return new Limb(
                new Vector3f(a.at()).lerp(b.at(), t),
                new Quaternionf(a.turn()).slerp(b.turn(), t).normalize(),
                a.bend().mix(b.bend(), t));
    }

    private static float bottom(Limb leg) {
        float bottom = 0;
        for (int x = -2; x <= 2; x += 4)
            for (int z = -2; z <= 2; z += 4) {
                var corner = leg.bend().move(new Vector3f(x, 12, z));
                bottom = Math.max(bottom, leg.at().y + leg.turn().transform(corner).y);
            }
        return bottom;
    }

    boolean draw(HumanoidModel<?> h, double now) {
        var parts = new ModelPart[] {h.body, h.head, h.leftArm, h.leftLeg, h.rightArm, h.rightLeg};
        Limb[] joints = new Limb[parts.length];
        for (int i = 0; i < parts.length; i++) {
            var p = parts[i];
            Limb goal = new Limb(new Vector3f(p.x, p.y, p.z), ThirdPerson.turned(p), Bending.of(p));
            if (from != null) {
                float t = progress(now);
                Limb origin = from.joints[i];
                if (before != null) origin = mix(origin, before.joints[i], -advance(t));
                float w = weight(t);
                goal =
                        new Limb(
                                new Vector3f(origin.at()).lerp(goal.at(), w),
                                turn(i, origin.turn(), goal.turn(), w),
                                origin.bend().mix(goal.bend(), w));
                ThirdPerson.place(p, goal, 1);
            }
            joints[i] = goal;
        }
        // A tilted boot lands on a corner. Keep the whole drawing above the
        // floor through the tuck and handoff, without moving the entity.
        boolean plant = drawing == Drawing.ROLL || outOfRoll && from != null;
        if (plant) {
            float lift = Math.max(bottom(joints[3]), bottom(joints[5])) - 24;
            // Ease the change of speed over the last pixel of clearance.
            if (Math.abs(lift) < 1) lift = .25f * (lift + 1) * (lift + 1);
            if (outOfRoll) lift *= 1 - weight(progress(now));
            if (lift > 0)
                for (int i = 0; i < parts.length; i++) {
                    joints[i].at().y -= lift;
                    parts[i].y -= lift;
                }
        }
        if (last == null || now > last.time) {
            previous = last;
            last = new Sample(now, facing, joints);
        }
        return from != null || plant;
    }
}
