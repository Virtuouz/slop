package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.combat.impl.clip.Clip;
import io.github.virtuouz.slop.combat.impl.clip.Drawing;
import io.github.virtuouz.slop.combat.impl.pose.Limb;
import io.github.virtuouz.slop.combat.impl.pose.Stance;
import org.joml.Vector3f;

/** Three fit windows on the weapons clock. The reaction owns travel, the dance owns the hands. */
record CavePose(Stance.Solved body, double right, double back, double pitch, double lift) {
    private static final Clip CLIP = MobDance.load("cave");
    private static final double LANDING = landingAngle();
    private static final ActorReaction FALL = hit(true);
    private static final ActorReaction BUCKLE = hit(false);

    private static ActorReaction hit(boolean fatal) {
        var motion = new ActorReaction();
        motion.hit(0, 4, 1, .3, 0, fatal);
        return motion;
    }

    static CavePose sample(double frame) {
        if (frame < 1500) return standing((frame - 1451) / 1.5, 0, 0);
        if (frame < 1609) {
            double t = frame < 1600 ? Math.min(16, (frame - 1500) / 1.5) : (frame - 1605) * .75;
            var stagger = BUCKLE.sample(Math.max(0, t - 8));
            return standing(16 + t, stagger.offset().x * .25, stagger.pose()[2] * .35);
        }
        // Stop at first contact. The general reaction has a rebound unsuited to this shelf.
        double fraction = Math.clamp((frame - 1609) / 16, 0, 1);
        var fall = FALL.sample(6.5 * fraction);
        var pose = Drawing.joints(CLIP, 36 + 10 * fraction, false);
        double pitch = LANDING * Math.clamp(-fall.pose()[3] / 89, 0, 1);
        double support = Math.max(heels(pose, pitch), crown(pose, pitch));
        double arc = 4 * fraction * (1 - fraction);
        return new CavePose(
                pose,
                fall.offset().x * .72,
                -fall.offset().z * .72,
                pitch,
                (support - 24 + arc * 2) / 16);
    }

    private static CavePose standing(double tick, double right, double back) {
        var pose = Drawing.joints(CLIP, Math.clamp(tick, 0, 32), false);
        return new CavePose(pose, right, back, 0, (heels(pose, 0) - 24) / 16);
    }

    private static double landingAngle() {
        var end = Drawing.joints(CLIP, 46, false);
        double low = -Math.PI / 2, high = 0;
        for (int i = 0; i < 22; i++) {
            double mid = (low + high) / 2;
            if (heels(end, mid) > crown(end, mid)) high = mid;
            else low = mid;
        }
        return high;
    }

    private static double depth(Stance.Solved pose, Vector3f p, double angle) {
        return new Vector3f(p).sub(pose.hips()).rotateX((float) angle).add(pose.hips()).y;
    }

    static double crown(Stance.Solved pose, double angle) {
        double result = Double.NEGATIVE_INFINITY;
        for (int x : new int[] {-5, 5})
            for (int y : new int[] {-8, 0}) {
                var corner = pose.head().transform(new Vector3f(x, y, 4)).add(pose.neck());
                result = Math.max(result, depth(pose, corner, angle));
            }
        return result;
    }

    static double heels(Stance.Solved pose, double angle) {
        double result = Double.NEGATIVE_INFINITY;
        for (Limb leg : new Limb[] {pose.mainLeg(), pose.otherLeg()})
            for (int x : new int[] {-2, 2})
                for (int z : new int[] {-2, 2})
                    result =
                            Math.max(result, depth(pose, leg.point(new Vector3f(x, 12, z)), angle));
        return result;
    }
}
