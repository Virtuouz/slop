package io.github.virtuouz.slop.combat.impl.clip;

import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Plan;
import io.github.virtuouz.slop.combat.impl.move.Track;
import io.github.virtuouz.slop.combat.impl.pose.Bend;
import io.github.virtuouz.slop.combat.impl.pose.Limb;
import io.github.virtuouz.slop.combat.impl.pose.OwnHold;
import io.github.virtuouz.slop.combat.impl.pose.Stance;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;

/**
 * One moment of a move as the player model stands in it: the body from the {@link Clip}, fists and
 * weapons from the blade path.
 */
public final class Drawing {
    private static final double SIZE = 0.9375 / 16;

    private Drawing() {}

    /** A place in blocks from the feet, x to the left, y up, z forward, in the model's pixels. */
    public static Vector3f place(Vector3d p, boolean mirrored) {
        double x = mirrored ? -p.x : p.x;
        return new Vector3f((float) (x / SIZE), (float) (24 - p.y / SIZE), (float) (-p.z / SIZE));
    }

    private static Vector3f way(Vector3d v, boolean mirrored) {
        return new Vector3f((float) (mirrored ? -v.x : v.x), (float) -v.y, (float) -v.z);
    }

    /** How a weapon on a path is turned in the model. */
    public static Quaternionf weapon(Track.Pose at, boolean mirrored) {
        return Stance.turned(
                way(at.turn().transform(new Vector3d(0, 0, 1)), mirrored),
                way(at.turn().transform(new Vector3d(0, 1, 0)), mirrored));
    }

    /**
     * The body as drawn.
     *
     * @param mirrored for a left-handed player
     */
    public static Stance body(Clip clip, Plan plan, String node, double tick, boolean mirrored) {
        Vector3f hips = place(clip.body().get("hips").at(tick).place(), mirrored);
        Quaternionf pelvis = turn(clip, "hips", tick, mirrored);
        Quaternionf chest = turn(clip, "chest", tick, mirrored);
        Vector3f neck = Stance.neck(hips, chest, Stance.waist(pelvis, chest));
        // Files have the main hand at the right.
        int side = mirrored ? -1 : 1;
        Limb main = limb(clip, "arm_r", "elbow_r", 4, tick, mirrored);
        Limb other = limb(clip, "arm_l", "elbow_l", 4, tick, mirrored);
        main = at(main, chest.transform(new Vector3f(-5 * side, 2, 0)).add(neck));
        other = at(other, chest.transform(new Vector3f(5 * side, 2, 0)).add(neck));
        Limb mainLeg = limb(clip, "leg_r", "knee_r", 6, tick, mirrored);
        Limb otherLeg = limb(clip, "leg_l", "knee_l", 6, tick, mirrored);
        mainLeg = at(mainLeg, pelvis.transform(new Vector3f(-1.9F * side, 0, 0)).add(hips));
        otherLeg = at(otherLeg, pelvis.transform(new Vector3f(1.9F * side, 0, 0)).add(hips));
        Quaternionf none = new Quaternionf();
        Stance drawn =
                new Stance(
                        hips,
                        pelvis,
                        chest,
                        turn(clip, "head", tick, mirrored),
                        Stance.hand(main, -side, none),
                        Stance.hand(other, side, none),
                        Stance.foot(mainLeg),
                        Stance.foot(otherLeg));
        return held(drawn, plan, node, tick, mirrored);
    }

    /** The same body with fists and weapons where the path has them. */
    public static Stance held(Stance body, Plan plan, String node, double tick, boolean mirrored) {
        Stance.Hand main = onPath(body.main(), plan, node, Graph.Side.MAIN, tick, mirrored);
        Stance.Hand other = onPath(body.other(), plan, node, Graph.Side.OFF, tick, mirrored);
        return body.hands(main, other);
    }

    private static Stance.Hand onPath(
            Stance.Hand hand,
            Plan plan,
            String node,
            Graph.Side side,
            double tick,
            boolean mirrored) {
        Track track = plan.track(node, side.track());
        if (track == null) {
            return hand;
        }
        Track.Pose at = track.at(tick);
        return new Stance.Hand(place(at.place(), mirrored), hand.elbow(), weapon(at, mirrored));
    }

    /**
     * The own view as drawn.
     *
     * @return the main hand and the other one, or null if the clip has none
     */
    @Nullable
    public static OwnHold[] own(Clip clip, double tick, boolean mirrored) {
        if (clip.own().isEmpty()) {
            return null;
        }
        return new OwnHold[] {
            own(clip, "hand_r", "elbow_r", tick, mirrored),
            own(clip, "hand_l", "elbow_l", tick, mirrored)
        };
    }

    private static OwnHold own(
            Clip clip, String hand, String elbow, double tick, boolean mirrored) {
        Track.Pose at = clip.own().get(hand).at(tick);
        Vector3f fist = seen(at.place(), mirrored);
        Vector3f from = seen(clip.own().get(elbow).at(tick).place(), mirrored);
        return OwnHold.of(fist, from, seen(at, mirrored));
    }

    /** How a weapon is turned in the own view. */
    public static Quaternionf seen(Track.Pose at, boolean mirrored) {
        return Stance.turned(
                seen(at.turn().transform(new Vector3d(0, 0, 1)), mirrored),
                seen(at.turn().transform(new Vector3d(0, 1, 0)), mirrored));
    }

    /** From the file's axes to those of the own view: x to the right, y up and z back. */
    public static Vector3f seen(Vector3d v, boolean mirrored) {
        return new Vector3f((float) (mirrored ? v.x : -v.x), (float) v.y, (float) -v.z);
    }

    private static Quaternionf turn(Clip clip, String joint, double tick, boolean mirrored) {
        Quaternionf turn = Rig.turn(clip.body().get(joint).at(tick).turn());
        if (mirrored) {
            turn.set(turn.x, -turn.y, -turn.z, turn.w);
        }
        return turn;
    }

    private static Limb limb(
            Clip clip, String upper, String hinge, float joint, double tick, boolean mirrored) {
        Quaternionf fold = Rig.turn(clip.body().get(hinge).at(tick).turn());
        float angle = (float) Math.IEEEremainder(2 * Math.atan2(fold.x, fold.w), 2 * Math.PI);
        return new Limb(
                new Vector3f(), turn(clip, upper, tick, mirrored), new Bend(angle, joint, 0));
    }

    private static Limb at(Limb limb, Vector3f root) {
        return new Limb(root, limb.turn(), limb.bend());
    }
}
