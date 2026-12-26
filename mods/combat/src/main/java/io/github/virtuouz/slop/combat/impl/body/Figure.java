package io.github.virtuouz.slop.combat.impl.body;

import io.github.virtuouz.slop.combat.impl.pose.Bend;
import io.github.virtuouz.slop.combat.impl.pose.Limb;
import io.github.virtuouz.slop.combat.impl.pose.Skeleton;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * A whole body in one moment, as the player model counts: in pixels, x to the player's left, y down
 * from the neck of someone standing and z back. Unlike a {@link Skeleton} it may lie, kneel or turn
 * any way.
 *
 * @param head how the head is turned
 * @param body the chest and how it bends to the hips
 * @param hand the main hand's arm
 * @param foot the leg on the same side
 * @param blade where the main hand's weapon points
 * @param flat where its flat side faces
 * @param laid where the main hand's item lies if it is on the ground
 */
public record Figure(
        Quaternionf head,
        Limb body,
        Limb hand,
        Limb other,
        Limb foot,
        Limb otherFoot,
        Vector3f blade,
        Vector3f flat,
        Vector3f laid) {
    private static final float LEG = 12;
    private static final float KNEE = 6;
    private static final float WAIST = 8;
    private static final float UP = 24;
    // A chest leans so much further toward somebody out of reach, in degrees for each pixel.
    private static final float LEAN = 2;
    private static final float LEANS = 26;
    // The same toward a hand to hold, which has to be reached.
    private static final float STRETCH = 7;
    // A neck turns no further than this to look at somebody.
    private static final float NECK = 1.3F;

    /**
     * @param p a pose's numbers, see {@link BodyChannel}
     * @param side 1 for a right-handed player, -1 for a left-handed one
     * @param slim whether the arms are the narrow ones
     * @param yaw how far the look is off the body to the right, in radians
     * @param pitch how far it is down
     * @param other the other one, or null
     */
    public static Figure of(
            double[] p, int side, boolean slim, float yaw, float pitch, @Nullable Meeting other) {
        float lean = 0;
        if (other != null) {
            float far = other.body().z - Meeting.AHEAD;
            float how = Math.max(one(p, BodyChannel.TOUCH, 0), one(p, BodyChannel.TOUCH, 1));
            lean = Math.clamp(LEAN * far, -LEANS / 2, LEANS) * how;
            far = other.middle().z - Meeting.AHEAD;
            how = Math.max(one(p, BodyChannel.CLASP, 0), one(p, BodyChannel.CLASP, 1));
            lean = Math.min(lean + Math.clamp(STRETCH * far, 0, LEANS) * how, LEANS);
        }
        Quaternionf chest =
                new Quaternionf()
                        .rotationZYX(
                                -side * angle(p, BodyChannel.CHEST, 2),
                                side * angle(p, BodyChannel.CHEST, 1),
                                angle(p, BodyChannel.CHEST, 0) + (float) Math.toRadians(lean));
        Bend waist =
                new Bend(
                        -angle(p, BodyChannel.WAIST, 0) - (float) Math.toRadians(lean),
                        WAIST,
                        -side * angle(p, BodyChannel.WAIST, 1));
        int hips = BodyChannel.HIPS.at();
        Vector3f middle = place(side, p[hips], 12 + p[hips + 1], p[hips + 2]);
        Vector3f neck =
                new Vector3f(middle)
                        .sub(chest.transform(waist.move(new Vector3f(0, 12, 0)), new Vector3f()));
        Limb body = new Limb(neck, chest, waist);

        float aside = slim ? 0.5F : 1;
        Limb hand =
                arm(p, neck, chest, -side, aside, BodyChannel.HAND, BodyChannel.ELBOW, side, other);
        Limb second =
                arm(
                        p,
                        neck,
                        chest,
                        side,
                        aside,
                        BodyChannel.OTHER_HAND,
                        BodyChannel.OTHER_ELBOW,
                        side,
                        other);
        Quaternionf pelvis = body.end();
        return new Figure(
                head(p, side, yaw, pitch, neck, other),
                body,
                hand,
                second,
                leg(p, middle, pelvis, -side, BodyChannel.FOOT, BodyChannel.KNEE, side),
                leg(p, middle, pelvis, side, BodyChannel.OTHER_FOOT, BodyChannel.OTHER_KNEE, side),
                pointing(p, BodyChannel.BLADE).mul(-side, -1, -1),
                vector(p, BodyChannel.FLAT).mul(-side, -1, -1).normalize(),
                place(side, vector(p, BodyChannel.LAID_AT)));
    }

    private static Quaternionf head(
            double[] p, int side, float yaw, float pitch, Vector3f neck, @Nullable Meeting other) {
        Quaternionf head =
                new Quaternionf()
                        .rotationZYX(
                                -side * angle(p, BodyChannel.HEAD, 2),
                                side * angle(p, BodyChannel.HEAD, 1),
                                angle(p, BodyChannel.HEAD, 0));
        float look = Math.clamp(one(p, BodyChannel.LOOK, 0), 0, 1);
        head.slerp(new Quaternionf().rotationYXZ(Math.clamp(yaw, -NECK, NECK), pitch, 0), look);
        float heeds = Math.clamp(one(p, BodyChannel.LOOK_AT_OTHER, 0), 0, 1);
        if (other != null && heeds > 0) {
            // From the own eyes, four pixels over the neck.
            Vector3f way = place(side, other.eyes()).sub(neck).add(0, 4, 0);
            float flat = (float) Math.sqrt(way.x * way.x + way.z * way.z);
            float turn = (float) Math.atan2(-way.x, -way.z);
            // Whoever is behind is looked for over the shoulder.
            head.slerp(
                    new Quaternionf()
                            .rotationYXZ(
                                    Math.clamp(turn, -NECK, NECK),
                                    Math.clamp((float) Math.atan2(way.y, flat), -1.1F, 1.1F),
                                    0),
                    heeds);
        }
        return head;
    }

    private static Limb arm(
            double[] p,
            Vector3f neck,
            Quaternionf chest,
            int x,
            float aside,
            BodyChannel hand,
            BodyChannel elbow,
            int side,
            @Nullable Meeting other) {
        Vector3f shoulder = chest.transform(new Vector3f(5 * x, 2, 0)).add(neck);
        Vector3f to = vector(p, hand);
        if (other != null) {
            int which = hand == BodyChannel.HAND ? 0 : 1;
            toward(to, other.body(), one(p, BodyChannel.TOUCH, which));
            // Arms that are too short point down to the other one, not over them.
            float far = Math.clamp((other.body().z - Meeting.AHEAD), 0, 12);
            to.y -= far * one(p, BodyChannel.TOUCH, which);
            toward(to, other.middle(), one(p, BodyChannel.CLASP, which));
        }
        Vector3f pole = vector(p, elbow).mul(-side, -1, -1);
        return Skeleton.arm(shoulder, place(side, to), pole, x * aside);
    }

    /** Moves a hand along with a place that was drawn as {@link Meeting#AHEAD} in front. */
    private static void toward(Vector3f hand, Vector3f place, float how) {
        hand.add(place.x * how, place.y * how, (place.z - Meeting.AHEAD) * how);
    }

    private static Limb leg(
            double[] p,
            Vector3f middle,
            Quaternionf pelvis,
            int x,
            BodyChannel foot,
            BodyChannel knee,
            int side) {
        Vector3f hip = pelvis.transform(new Vector3f(1.9F * x, 0, 0)).add(middle);
        Vector3f pole = pelvis.transform(new Vector3f(x * one(p, knee, 0), 0, -1));
        return Limb.reach(hip, place(side, vector(p, foot)), LEG, KNEE, false, pole, 0);
    }

    /** A direction given by two angles, seen from the player. */
    static Vector3f pointing(double[] p, BodyChannel channel) {
        float a = angle(p, channel, 0);
        float up = angle(p, channel, 1);
        return new Vector3f(
                (float) (Math.sin(a) * Math.cos(up)),
                (float) Math.sin(up),
                (float) (Math.cos(a) * Math.cos(up)));
    }

    static Vector3f vector(double[] p, BodyChannel channel) {
        int at = channel.at();
        return new Vector3f((float) p[at], (float) p[at + 1], (float) p[at + 2]);
    }

    private static float one(double[] p, BodyChannel channel, int n) {
        return (float) p[channel.at() + n];
    }

    private static float angle(double[] p, BodyChannel channel, int n) {
        return (float) Math.toRadians(p[channel.at() + n]);
    }

    private static Vector3f place(int side, Vector3f seen) {
        return place(side, seen.x, seen.y, seen.z);
    }

    private static Vector3f place(int side, double right, double up, double forward) {
        return new Vector3f((float) (-side * right), (float) (UP - up), (float) -forward);
    }
}
