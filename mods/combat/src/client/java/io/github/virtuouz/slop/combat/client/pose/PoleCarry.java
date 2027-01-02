package io.github.virtuouz.slop.combat.client.pose;

import io.github.virtuouz.slop.combat.impl.pose.Stance;
import io.github.virtuouz.slop.combat.impl.pose.Waiting;
import java.io.DataInputStream;
import java.io.IOException;
import org.joml.Vector3f;

/** The four-step side carry, sampled by distance per player and hand. */
final class PoleCarry {
    private final Stance[] cycle = new Stance[112];
    private final Stance standing;
    private double phase;
    private float moving, wide;
    private Stance shown, outgoing;
    private float pickup;

    PoleCarry(String name, int side, PoleCarry previous) {
        if (previous != null) {
            phase = previous.phase;
            moving = previous.moving;
            outgoing = previous.shown;
        }
        try (var in =
                new DataInputStream(
                        PoleCarry.class.getResourceAsStream("/carry/" + name + ".bin"))) {
            for (int i = 0; i < cycle.length; i++) cycle[i] = Waiting.read(in, 0, side);
            standing = Waiting.read(in, 0, side);
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    // The drawing already has the swing-foot arc. Stance.mix adds a separate
    // pickup for a stance change, which lifts both feet between stride samples.
    private static Stance blend(Stance from, Stance to, float body, float legs) {
        return from.mix(to, body, legs)
                .feet(
                        from.mainFoot().mix(to.mainFoot(), legs),
                        from.otherFoot().mix(to.otherFoot(), legs));
    }

    Stance sample(boolean wideGrip, Stance guard, double distance, float elapsed, float combat) {
        phase = (phase + distance * 4 / .215) % cycle.length;
        int i = (int) phase;
        float target = elapsed > 0 ? Math.clamp((float) distance / (.19f * elapsed), 0, 1) : moving;
        moving += Math.clamp(target - moving, -elapsed / 5, elapsed / 5);
        float spread = wideGrip ? 1 : 0;
        wide += Math.clamp(spread - wide, -elapsed / 5, elapsed / 5);
        var step =
                blend(
                        cycle[i],
                        cycle[(i + 1) % cycle.length],
                        (float) (phase - i),
                        (float) (phase - i));
        var pose = blend(standing, step, moving, moving);
        float ready = combat * combat * (3 - 2 * combat);
        // Keep the walking legs until the fighter brakes.
        // A raised guard rides the walking hips. Leaving its fists at a fixed
        // world height pumps both arms against the belt every half stride.
        float lift = (pose.hips().y - guard.hips().y) * moving;
        pose = blend(pose, guard.moved(0, lift, 0), ready, ready * (1 - moving));
        var a = pose.main();
        var b = pose.other();
        var axis = new Vector3f(a.fist()).sub(b.fist()).normalize();
        // Waiting.read uses a single-hand rotation for the first binary row.
        // The lever instead goes through both sockets throughout the change.
        var turn = Stance.turned(axis, new Vector3f(0, -1, 0));
        pose =
                pose.hands(
                        a.holding(new Vector3f(a.fist()).fma(2 * wide, axis), turn),
                        b.holding(new Vector3f(b.fist()).fma(-1.5f * wide, axis), turn));
        // A live change of poles keeps the stride and moves both arms to the new grip.
        if (outgoing != null) {
            pickup = Math.min(1, pickup + elapsed / 5);
            float weight = pickup * pickup * (3 - 2 * pickup);
            pose = blend(outgoing, pose, weight, weight);
            if (pickup == 1) outgoing = null;
        }
        shown = pose;
        return pose;
    }
}
