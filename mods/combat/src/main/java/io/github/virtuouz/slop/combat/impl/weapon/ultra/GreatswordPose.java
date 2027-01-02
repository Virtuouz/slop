package io.github.virtuouz.slop.combat.impl.weapon.ultra;

import io.github.virtuouz.slop.combat.impl.pose.Limb;
import io.github.virtuouz.slop.combat.impl.pose.Skeleton;
import io.github.virtuouz.slop.combat.impl.pose.Stance;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** The lead hand carries the steel and the other holds the same place through a join. */
public final class GreatswordPose {
    private GreatswordPose() {}

    private static Limb moved(Limb limb, Vector3f offset) {
        return new Limb(new Vector3f(limb.at()).add(offset), limb.turn(), limb.bend());
    }

    public static Stance.Solved carry(
            Stance.Solved ready,
            Limb mainLeg,
            Limb otherLeg,
            float speed,
            float phase,
            boolean crouch) {
        float walking = Math.clamp(speed * 2, 0, 1);
        float sway = (float) Math.sin(.6662f * phase);
        var hips = new Vector3f(mainLeg.at()).lerp(otherLeg.at(), .5f);
        // Keep section data even at full stride. The next pickup needs the same
        // joint layout on every limb when it extends the last guard velocity.
        var stride =
                new Stance.Solved(
                        ready.neck(),
                        ready.chest(),
                        ready.waist(),
                        ready.head(),
                        ready.main(),
                        ready.other(),
                        mainLeg,
                        otherLeg,
                        hips,
                        0);
        var legs = ready.shifted(stride, ready, walking);
        var step = new Vector3f(hips).sub(ready.hips()).mul(walking);
        if (crouch) step.y -= .125f * 16 / .9375f;
        var swing = new Vector3f(step).add(.8f * walking * sway, 0, -.45f * walking * sway);
        return new Stance.Solved(
                new Vector3f(ready.neck()).add(step),
                ready.chest(),
                ready.waist(),
                ready.head(),
                moved(ready.main(), swing),
                moved(ready.other(), swing),
                legs.mainLeg(),
                legs.otherLeg(),
                new Vector3f(ready.hips()).add(step),
                0);
    }

    public static Limb grip(Limb main, Limb other, Vector3f blade, int side) {
        var target = Skeleton.fist(main, -side).fma(-.24f * 16 / .9375f, blade);
        return moved(other, target.sub(Skeleton.fist(other, side)));
    }

    public static Stance.Solved trade(Stance.Solved pose, float elapsed) {
        if (elapsed <= 0 || elapsed >= 3) return pose;
        float jolt = (float) Math.pow(Math.sin(Math.PI * elapsed / 3), 2);
        return new Stance.Solved(
                pose.neck(),
                new Quaternionf(pose.chest()).rotateLocalX(-.09f * jolt),
                pose.waist(),
                new Quaternionf(pose.head()).rotateLocalX(-.15f * jolt),
                pose.main(),
                pose.other(),
                pose.mainLeg(),
                pose.otherLeg(),
                pose.hips(),
                pose.followed());
    }
}
