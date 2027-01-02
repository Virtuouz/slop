package io.github.virtuouz.slop.combat.impl.pose;

import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * A whole body by what matters of it: where hips, fists and feet are, how trunk, head and weapons
 * are turned, and where elbows and knees point. Two of them can be mixed without breaking an arm,
 * because the limbs are only worked out afterwards, by {@link #solve}. Counts as the player model
 * does: in pixels, x to the left, y down from the neck of someone standing, z back.
 *
 * @param waistTurn orientation halfway down the trunk, in the same space as the chest
 * @param spineWeight fades the extra joint in and out across moves without a waist track
 * @param main the hand of the weapon, and the leg on its side
 */
public record Stance(
        Vector3f hips,
        Quaternionf pelvis,
        Quaternionf chest,
        Quaternionf head,
        Hand main,
        Hand other,
        Foot mainFoot,
        Foot otherFoot,
        Quaternionf waistTurn,
        float spineWeight) {
    public Stance(
            Vector3f hips,
            Quaternionf pelvis,
            Quaternionf chest,
            Quaternionf head,
            Hand main,
            Hand other,
            Foot mainFoot,
            Foot otherFoot) {
        this(hips, pelvis, chest, head, main, other, mainFoot, otherFoot, chest, 0);
    }

    private Bend curve(Quaternionf trunk) {
        if (spineWeight == 0) return waist(pelvis, trunk);
        Bend bent = Bend.torso(pelvis, waistTurn, trunk);
        return spineWeight == 1 ? bent : waist(pelvis, trunk).mix(bent, spineWeight);
    }

    /** Around here, above the feet, blades and arms follow the look up and down. */
    public static final float SHOULDERS = 24 - 21;

    private static final float WAIST = 8;
    private static final float ELBOW = 4;
    private static final float LEG = 12;
    private static final float KNEE = 6;
    // An arm further out than this would be stretched. The body goes along instead.
    static final float REACH = 8.95F;
    // An arm that is folded up all the way still keeps the fist so far from the shoulder.
    private static final float NEAREST = 4.7F;
    private static final float NEAR = 0.01F;
    private static final int TRIES = 24;
    // The chest leans after a look up or down by at most this part of it.
    private static final float LOOKS = 0.6F;
    // The hips rise or sink with it by at most this far.
    private static final float RISES = 4;
    private static final float MOST_LIFT = 2.5F;
    // The chest leans after a hand at most this far in one try, in radians.
    private static final float LEANS = 0.12F;

    // From so many degrees on, the elbow moves to help the wrist, and at so many it does all it
    // can.
    private static final double EASY = 26;
    private static final double HARD = 34;
    private static final int TURNS = 100;
    private static final int STEP = 10;

    /**
     * @param fist its middle
     * @param elbow which way it points
     * @param weapon takes +z to where the weapon points and +y to where its edge faces
     */
    public record Hand(
            Vector3f fist, Vector3f elbow, Quaternionf weapon, @Nullable Quaternionf wrist) {
        public Hand(Vector3f fist, Vector3f elbow, Quaternionf weapon) {
            this(fist, elbow, weapon, null);
        }

        public Hand holding(Vector3f position, Quaternionf rotation) {
            return new Hand(position, elbow, rotation, wrist);
        }

        Hand mix(Hand to, float how) {
            return new Hand(
                    new Vector3f(fist).lerp(to.fist, how),
                    toward(elbow, to.elbow, how),
                    new Quaternionf(weapon).slerp(to.weapon, how),
                    Bend.mixWrist(wrist, to.wrist, how));
        }

        public Vector3f blade() {
            return weapon.transform(new Vector3f(0, 0, 1));
        }

        /** Where the front of the weapon's picture faces, see {@link Edge}. */
        public Vector3f flat() {
            return weapon.transform(new Vector3f(1, 0, 0));
        }
    }

    /**
     * @param sole its middle
     * @param knee which way it points
     */
    public record Foot(Vector3f sole, Vector3f knee) {
        public Foot mix(Foot to, float how) {
            return new Foot(new Vector3f(sole).lerp(to.sole, how), toward(knee, to.knee, how));
        }

        public Foot moved(float x, float y, float z) {
            return new Foot(new Vector3f(sole).add(x, y, z), knee);
        }
    }

    /**
     * The limbs of a stance.
     *
     * @param hips where they are, which is elsewhere if a hand was far out of reach
     * @param followed how far the shoulders went after such a hand, in pixels
     */
    public record Solved(
            Vector3f neck,
            Quaternionf chest,
            Bend waist,
            Quaternionf head,
            Limb main,
            Limb other,
            Limb mainLeg,
            Limb otherLeg,
            Vector3f hips,
            float followed) {
        /** A new plant can move the whole solved body even when the grip is continuous. */
        public Solved shifted(Solved from, Solved to, float scale) {
            if (waist.sections() != null
                    || from.waist.sections() != null
                    || to.waist.sections() != null) {
                var trunk =
                        continued(
                                new Limb(neck, chest, waist),
                                new Limb(from.neck, from.chest, from.waist),
                                new Limb(to.neck, to.chest, to.waist),
                                scale);
                return new Solved(
                        trunk.at(),
                        trunk.turn(),
                        trunk.bend(),
                        mended(head, from.head, to.head, scale),
                        continued(main, from.main, to.main, scale, socket(trunk, main)),
                        continued(other, from.other, to.other, scale, socket(trunk, other)),
                        continued(mainLeg, from.mainLeg, to.mainLeg, scale),
                        continued(otherLeg, from.otherLeg, to.otherLeg, scale),
                        mended(hips, from.hips, to.hips, scale),
                        followed);
            }
            Vector3f middle = mended(hips, from.hips, to.hips, scale);
            Quaternionf trunk = mended(chest, from.chest, to.chest, scale);
            Bend belt = shifted(waist, from.waist, to.waist, scale);
            Vector3f top = Stance.neck(middle, trunk, belt);
            // Keep the pivots on the moving trunk, even across a large turn.
            Quaternionf turn = new Quaternionf(trunk).mul(new Quaternionf(chest).conjugate());
            Vector3f shoulder = turn.transform(new Vector3f(main.at()).sub(neck)).add(top);
            Vector3f opposite = turn.transform(new Vector3f(other.at()).sub(neck)).add(top);
            Vector3f hip =
                    turned(
                            new Vector3f(mainLeg.at()).sub(hips),
                            new Vector3f(from.mainLeg.at()).sub(from.hips),
                            new Vector3f(to.mainLeg.at()).sub(to.hips),
                            scale);
            return new Solved(
                    top,
                    trunk,
                    belt,
                    mended(head, from.head, to.head, scale),
                    shifted(shoulder, main, from.main, to.main, scale),
                    shifted(opposite, other, from.other, to.other, scale),
                    shifted(
                            new Vector3f(middle).add(hip),
                            mainLeg,
                            from.mainLeg,
                            to.mainLeg,
                            scale),
                    shifted(
                            new Vector3f(middle).sub(hip),
                            otherLeg,
                            from.otherLeg,
                            to.otherLeg,
                            scale),
                    middle,
                    followed);
        }

        private static Limb continued(Limb a, Limb b, Limb c, float w) {
            return continued(a, b, c, w, mended(a.at(), b.at(), c.at(), w));
        }

        // Transport the authored shoulder in chest space. Extrapolating its world
        // position independently would fling the root off a rotating torso.
        private Vector3f socket(Limb trunk, Limb arm) {
            var local = chest.transformInverse(new Vector3f(arm.at()).sub(neck));
            return trunk.turn().transform(local).add(trunk.at());
        }

        private static Limb continued(Limb a, Limb b, Limb c, float w, Vector3f pivot) {
            // Carry each station in model space. Adding a wrist displacement in
            // a rotating shoulder frame would also swing it around the shoulder.
            Bend ref =
                    a.bend().sections() != null
                            ? a.bend()
                            : b.bend().sections() != null ? b.bend() : c.bend();
            var shape = ref.sections();
            float y = shape.joint(), z = shape.end(), x = ref.aside();
            var turn = mended(a.turn(), b.turn(), c.turn(), w);
            var inverse = new Quaternionf(turn).conjugate();
            var lower =
                    new Quaternionf(inverse)
                            .mul(mended(middle(a, y), middle(b, y), middle(c, y), w));
            var last = new Quaternionf(inverse).mul(mended(a.end(), b.end(), c.end(), w));
            var mid =
                    inverse.transform(station(a, b, c, w, x, y).sub(pivot))
                            .sub(lower.transform(new Vector3f(x, 0, 0)));
            var tip =
                    inverse.transform(station(a, b, c, w, x, z).sub(pivot))
                            .sub(last.transform(new Vector3f(x, 0, 0)));
            return new Limb(
                    pivot,
                    turn,
                    new Bend(0, y, 0, null, x, null, new Sections(y, z, mid, tip, lower, last)));
        }

        private static Quaternionf middle(Limb arm, float y) {
            return new Quaternionf(arm.turn()).mul(arm.bend().rotation(y));
        }

        private static Vector3f station(Limb a, Limb b, Limb c, float w, float x, float y) {
            return mended(
                    a.point(new Vector3f(x, y, 0)),
                    b.point(new Vector3f(x, y, 0)),
                    c.point(new Vector3f(x, y, 0)),
                    w);
        }

        public static Limb shiftArm(Limb arm, Limb from, Limb to, float scale) {
            return shifted(arm.at(), arm, from, to, scale);
        }

        private static Limb shifted(Vector3f pivot, Limb limb, Limb from, Limb to, float scale) {
            return new Limb(
                    pivot,
                    mended(limb.turn(), from.turn(), to.turn(), scale),
                    shifted(limb.bend(), from.bend(), to.bend(), scale));
        }

        private static Bend shifted(Bend bend, Bend from, Bend to, float scale) {
            if (bend.sections() != null || from.sections() != null || to.sections() != null)
                return Sections.shift(bend, from, to, scale);
            if (bend.spine() != null || from.spine() != null || to.spine() != null) {
                Spine current = Spine.of(bend);
                Spine a = Spine.of(from);
                Spine b = Spine.of(to);
                return new Bend(
                        0,
                        6,
                        0,
                        null,
                        0,
                        new Spine(
                                mended(current.waist(), a.waist(), b.waist(), scale),
                                mended(current.belt(), a.belt(), b.belt(), scale)));
            }
            return new Bend(
                    bend.angle() + scale * delta(from.angle(), to.angle()),
                    bend.joint(),
                    bend.twist() + scale * delta(from.twist(), to.twist()),
                    bend.wrist() == null && from.wrist() == null && to.wrist() == null
                            ? null
                            : mended(
                                    orIdentity(bend.wrist()),
                                    orIdentity(from.wrist()),
                                    orIdentity(to.wrist()),
                                    scale),
                    bend.wrist() != null
                            ? bend.aside()
                            : from.wrist() != null ? from.aside() : to.aside());
        }

        private static float delta(float a, float b) {
            return (float) Math.IEEEremainder(a - b, 2 * Math.PI);
        }
    }

    /** A direction between two others, the short way around. */
    private static Vector3f toward(Vector3f from, Vector3f to, float how) {
        Quaternionf way = new Quaternionf().rotationTo(from, to);
        return new Quaternionf().slerp(way, how).transform(new Vector3f(from)).normalize();
    }

    /** The turn of a weapon that points and faces so. */
    public static Quaternionf turned(Vector3f blade, Vector3f edge) {
        Vector3f z = new Vector3f(blade).normalize();
        Vector3f y = Weapon.square(edge, z);
        return new Matrix3f(new Vector3f(y).cross(z), y, z)
                .getNormalizedRotation(new Quaternionf());
    }

    public Stance mix(Stance to, float how) {
        return mix(to, how, how);
    }

    /**
     * @param legs how much the hips and feet go there
     */
    public Stance mix(Stance to, float how, float legs) {
        if (how >= 1 && legs >= 1) {
            return to;
        }
        return new Stance(
                new Vector3f(hips).lerp(to.hips, legs),
                new Quaternionf(pelvis).slerp(to.pelvis, legs),
                new Quaternionf(chest).slerp(to.chest, how),
                new Quaternionf(head).slerp(to.head, how),
                main.mix(to.main, how),
                other.mix(to.other, how),
                stepped(mainFoot, to.mainFoot, legs),
                stepped(otherFoot, to.otherFoot, legs),
                new Quaternionf(waistTurn).slerp(to.waistTurn, how),
                spineWeight + (to.spineWeight - spineWeight) * how);
    }

    /** A foot that comes to stand somewhere else goes there and doesn't slide. */
    private static Foot stepped(Foot from, Foot to, float how) {
        float lift = Math.min(MOST_LIFT, 0.6F * from.sole.distance(to.sole));
        return from.mix(to, how).moved(0, -lift * 4 * how * (1 - how), 0);
    }

    /**
     * Makes up for a jump: this stance, moved and turned by what is left of the difference between
     * two others.
     *
     * @param from where the body was
     * @param to where this movement had it at that moment
     * @param left how much of the difference is left
     */
    public Stance mended(Stance from, Stance to, float left) {
        if (left <= 0) {
            return this;
        }
        return new Stance(
                mended(hips, from.hips, to.hips, left),
                mended(pelvis, from.pelvis, to.pelvis, left),
                mended(chest, from.chest, to.chest, left),
                mended(head, from.head, to.head, left),
                mended(main, from.main, to.main, left),
                mended(other, from.other, to.other, left),
                new Foot(
                        mended(mainFoot.sole, from.mainFoot.sole, to.mainFoot.sole, left),
                        turned(mainFoot.knee, from.mainFoot.knee, to.mainFoot.knee, left)),
                new Foot(
                        mended(otherFoot.sole, from.otherFoot.sole, to.otherFoot.sole, left),
                        turned(otherFoot.knee, from.otherFoot.knee, to.otherFoot.knee, left)),
                mended(waistTurn, from.waistTurn, to.waistTurn, left),
                Math.clamp(spineWeight + (from.spineWeight - to.spineWeight) * left, 0, 1));
    }

    /**
     * Blend hands directly from the catch. Adding the pickup offset can push a low cut underground.
     */
    public Stance caught(Stance from, Stance to, float left) {
        if (left <= 0) return this;
        return mended(from, to, left)
                .hands(from.main.mix(main, 1 - left), from.other.mix(other, 1 - left));
    }

    private static Quaternionf orIdentity(@Nullable Quaternionf q) {
        return q == null ? new Quaternionf() : q;
    }

    /**
     * Choose once against the pickup frame. Rechoosing as the haft swings can reverse mid-blend.
     */
    public Stance catchHaft(Stance from, Stance to, float left, boolean planted) {
        if (left <= 0) return this;
        Stance pose = planted ? caught(from, to, left) : mended(from, to, left);
        var start = nearestFace(to.main.weapon, from.main.weapon);
        var turn = mended(main.weapon, start, to.main.weapon, left);
        return pose.hands(pose.main.holding(pose.main.fist, turn), pose.other);
    }

    /** Local +Z is the haft. Absolute dot ignores the sign of a quaternion. */
    static Quaternionf nearestFace(Quaternionf reference, Quaternionf turn) {
        var other = new Quaternionf(turn).mul(0, 0, 1, 0);
        return Math.abs(reference.dot(other)) > Math.abs(reference.dot(turn)) ? other : turn;
    }

    public Stance nearHaft(Stance reference) {
        return hands(
                main.holding(main.fist, nearestFace(reference.main.weapon, main.weapon)), other);
    }

    private static Hand mended(Hand hand, Hand from, Hand to, float left) {
        return new Hand(
                mended(hand.fist, from.fist, to.fist, left),
                turned(hand.elbow, from.elbow, to.elbow, left),
                mended(hand.weapon, from.weapon, to.weapon, left),
                hand.wrist == null && from.wrist == null && to.wrist == null
                        ? null
                        : mended(
                                orIdentity(hand.wrist),
                                orIdentity(from.wrist),
                                orIdentity(to.wrist),
                                left));
    }

    static Vector3f mended(Vector3f at, Vector3f from, Vector3f to, float left) {
        return new Vector3f(from).sub(to).mul(left).add(at);
    }

    public static Quaternionf mended(Quaternionf at, Quaternionf from, Quaternionf to, float left) {
        Quaternionf off = new Quaternionf(from).mul(new Quaternionf(to).conjugate());
        return scaled(off, left).mul(at).normalize();
    }

    static Vector3f turned(Vector3f at, Vector3f from, Vector3f to, float left) {
        Quaternionf off = new Quaternionf().rotationTo(to, from);
        return scaled(off, left).transform(new Vector3f(at));
    }

    // A velocity sample can be much shorter than the time we advance it.
    // Use the short rotation even when the two samples have opposite signs.
    private static Quaternionf scaled(Quaternionf delta, float scale) {
        float sine = (float) Math.sqrt(delta.x * delta.x + delta.y * delta.y + delta.z * delta.z);
        if (sine == 0) return delta.identity();
        double half = Math.atan2(sine, Math.abs(delta.w)) * scale;
        float factor = (float) (Math.sin(half) / sine);
        if (delta.w < 0) factor = -factor;
        return delta.set(
                delta.x * factor, delta.y * factor, delta.z * factor, (float) Math.cos(half));
    }

    /** Trunk, head and arms turned about the upright, over hips that stay: a rider. */
    public Stance around(float angle) {
        if (angle == 0) {
            return this;
        }
        return new Stance(
                hips,
                pelvis,
                new Quaternionf(chest).rotateLocalY(angle),
                new Quaternionf(head).rotateLocalY(angle),
                around(main, angle),
                around(other, angle),
                mainFoot,
                otherFoot,
                new Quaternionf(waistTurn).rotateLocalY(angle),
                spineWeight);
    }

    private static Hand around(Hand hand, float angle) {
        return new Hand(
                new Vector3f(hand.fist).rotateY(angle),
                new Vector3f(hand.elbow).rotateY(angle),
                new Quaternionf(hand.weapon).rotateLocalY(angle),
                hand.wrist);
    }

    /** With hips and head as another has them. */
    public Stance on(Vector3f hips, Quaternionf pelvis, Quaternionf head) {
        return new Stance(
                hips,
                pelvis,
                chest,
                head,
                main,
                other,
                mainFoot,
                otherFoot,
                waistTurn,
                spineWeight);
    }

    /**
     * A body without a drawing takes its weapons where they have to be: the chest turns with the
     * main hand, and the elbows find their places by themselves.
     *
     * @param armed whether the other hand has a weapon of its own
     */
    public Stance carrying(int side, boolean armed) {
        // From straight ahead of its shoulder, and further the further the hand crosses over.
        float across = Math.clamp((main.fist.x + 5 * side) * side / 9, -1, 1);
        float turn = -side * across * 0.6F;
        Quaternionf body = new Quaternionf(chest).rotateLocalY(turn);
        Vector3f neck = neck(hips, body, curve(body));
        return new Stance(
                hips,
                pelvis,
                body,
                head,
                free(main, neck, body, -side),
                armed ? free(other, neck, body, side) : other,
                mainFoot,
                otherFoot,
                waistTurn,
                spineWeight);
    }

    private static Hand free(Hand hand, Vector3f neck, Quaternionf chest, int x) {
        return new Hand(
                hand.fist,
                natural(shoulder(neck, chest, x), chest, hand.fist, x),
                hand.weapon,
                hand.wrist);
    }

    /** The chest leans further forward, by so many radians. */
    public Stance leaning(float by) {
        return new Stance(
                hips,
                pelvis,
                new Quaternionf(chest).rotateLocalX(by),
                head,
                main,
                other,
                mainFoot,
                otherFoot,
                waistTurn,
                spineWeight);
    }

    public Stance feet(Foot main, Foot other) {
        return new Stance(
                hips,
                pelvis,
                chest,
                head,
                this.main,
                this.other,
                main,
                other,
                waistTurn,
                spineWeight);
    }

    public Stance hands(Hand main, Hand other) {
        return new Stance(
                hips,
                pelvis,
                chest,
                head,
                main,
                other,
                mainFoot,
                otherFoot,
                waistTurn,
                spineWeight);
    }

    /** All of it somewhere else, by so many pixels. */
    public Stance moved(float x, float y, float z) {
        return new Stance(
                new Vector3f(hips).add(x, y, z),
                pelvis,
                chest,
                head,
                new Hand(new Vector3f(main.fist).add(x, y, z), main.elbow, main.weapon, main.wrist),
                new Hand(
                        new Vector3f(other.fist).add(x, y, z),
                        other.elbow,
                        other.weapon,
                        other.wrist),
                mainFoot.moved(x, y, z),
                otherFoot.moved(x, y, z),
                waistTurn,
                spineWeight);
    }

    /** The hips lower, and the feet where they are. */
    public Stance sunk(float by) {
        return new Stance(
                new Vector3f(hips).add(0, by, 0),
                pelvis,
                chest,
                head,
                main,
                other,
                mainFoot,
                otherFoot,
                waistTurn,
                spineWeight);
    }

    /**
     * Follows the look: arms and weapons all of it, around the shoulders of somebody who stands
     * straight. The body does what it can to keep its own shoulders in the same place between them:
     * it leans, and it rises or sinks in the knees.
     *
     * @param down in radians
     */
    public Stance looking(float down) {
        if (down == 0) {
            return this;
        }
        Vector3f here = neck(hips, chest, curve(chest)).add(0, 2, 0);
        Vector3f way =
                new Vector3f(here)
                        .sub(0, SHOULDERS, 0)
                        .rotateX(down)
                        .add(0, SHOULDERS, 0)
                        .sub(here);
        Vector3f back = here.sub(hips);
        Vector3f leaning = new Vector3f(0, -back.z, back.y);
        float most = LOOKS * Math.abs(down);
        float lean = Math.clamp(way.dot(leaning) / leaning.lengthSquared(), -most, most);
        float rise = Math.clamp(way.y - lean * leaning.y, -RISES, RISES);
        // Up only as far as the legs reach.
        rise = Math.max(rise, Math.min(0, Math.max(highest(mainFoot), highest(otherFoot))));
        return new Stance(
                new Vector3f(hips).add(0, rise, 0),
                pelvis,
                new Quaternionf(chest).rotateLocalX(lean),
                head,
                tilted(main, down),
                tilted(other, down),
                mainFoot,
                otherFoot,
                waistTurn,
                spineWeight);
    }

    /** How far the hips could rise over a foot before the leg is straight. Up is less. */
    private float highest(Foot foot) {
        float x = foot.sole.x - hips.x;
        float z = foot.sole.z - hips.z;
        float far = Math.min(LEG * LEG - 4, x * x + z * z);
        return foot.sole.y - (float) Math.sqrt(LEG * LEG - 2 - far) - hips.y;
    }

    private static Hand tilted(Hand hand, float down) {
        return new Hand(
                new Vector3f(hand.fist).sub(0, SHOULDERS, 0).rotateX(down).add(0, SHOULDERS, 0),
                new Vector3f(hand.elbow).rotateX(down),
                new Quaternionf(hand.weapon).rotateLocalX(down),
                hand.wrist);
    }

    /** How the lower end of a body bends so that the hips stay as they are under the chest. */
    public static Bend waist(Quaternionf pelvis, Quaternionf chest) {
        Quaternionf lower = new Quaternionf(chest).conjugate().mul(pelvis);
        Vector3f down = lower.transform(new Vector3f(0, 1, 0));
        float bend = (float) Math.atan2(down.z, down.y);
        Vector3f right = lower.transform(new Vector3f(1, 0, 0)).rotateX(-bend);
        return new Bend(bend, WAIST, (float) Math.atan2(-right.z, right.x));
    }

    /** Where the neck is over the hips. */
    public static Vector3f neck(Vector3f hips, Quaternionf chest, Bend waist) {
        return new Vector3f(hips).sub(chest.transform(waist.move(new Vector3f(0, 12, 0))));
    }

    /**
     * Works out the limbs. The fists are where the stance has them, always: if one is out of reach,
     * the shoulder and the body go along.
     *
     * @param side 1 for a right-handed player, -1 for a left-handed one
     * @param slim whether the arms are the narrow ones
     * @param armed whether the other hand has a weapon of its own
     */
    public Solved solve(int side, boolean slim, boolean armed) {
        return solve(side, slim, armed, 0, 0);
    }

    /** Guard locomotion has no planted edges. Let each knee ease into extension. */
    public Solved solveGuard(int side, boolean slim, boolean armed) {
        return solve(side, slim, armed, 0, 0, true);
    }

    /** A loaded foot targets the named edge of the sole, two pixels from its centre. */
    public Solved solve(int side, boolean slim, boolean armed, int near, int far) {
        return solve(side, slim, armed, near, far, false);
    }

    private Solved solve(int side, boolean slim, boolean armed, int near, int far, boolean guard) {
        float aside = slim ? 0.5F : 1;
        Vector3f middle = new Vector3f(hips);
        Quaternionf trunk = new Quaternionf(chest);
        Bend waist = curve(trunk);
        Vector3f neck = neck(middle, trunk, waist);
        for (int i = 0; i < TRIES; i++) {
            if (near != 0 || far != 0) {
                if (near != 0) lower(middle, mainFoot, -side, near);
                if (far != 0) lower(middle, otherFoot, side, far);
                neck = neck(middle, trunk, waist);
            }
            Vector3f pull = pull(neck, trunk, main, -side, aside);
            Vector3f second = pull(neck, trunk, other, side, aside);
            boolean first = pull.length() >= second.length();
            Vector3f wanted = first ? pull : second;
            if (wanted.length() < NEAR) {
                break;
            }
            // First the chest leans and turns after the hand, then the whole body goes.
            Vector3f arm = shoulder(neck, trunk, first ? -side : side).sub(middle);
            Vector3f around = new Vector3f(arm).cross(wanted).div(arm.lengthSquared());
            float angle = around.length();
            if (i < TRIES / 3 && angle > 1.0E-5F) {
                around.div(angle);
                float by = Math.min(LEANS, 0.6F * angle);
                trunk.premul(new Quaternionf().rotationAxis(by, around));
                waist = curve(trunk);
            } else {
                middle.add(wanted);
            }
            neck = neck(middle, trunk, waist);
        }
        Limb right = arm(neck, trunk, main, -side, aside, true);
        Limb left = arm(neck, trunk, other, side, aside, armed);
        return new Solved(
                neck,
                trunk,
                waist,
                head,
                right,
                left,
                leg(middle, mainFoot, -side, near, guard),
                leg(middle, otherFoot, side, far, guard),
                middle,
                neck.distance(neck(hips, chest, curve(chest))));
    }

    static Vector3f shoulder(Vector3f neck, Quaternionf chest, int x) {
        return chest.transform(new Vector3f(5 * x, 2, 0)).add(neck);
    }

    /** What is missing for an arm to get to its place, or how far it is too near to fold up. */
    private static Vector3f pull(Vector3f neck, Quaternionf chest, Hand hand, int x, float aside) {
        Vector3f way = new Vector3f(hand.fist).sub(shoulder(neck, chest, x));
        float far = way.length();
        // The fist hangs beside the shoulder's middle, which makes the way a bit longer.
        float reach = hand.wrist == null ? REACH : Skeleton.ARM;
        float most = (float) Math.sqrt(reach * reach + aside * aside);
        if (far < 1.0E-3F) {
            // Any way out will do.
            return new Vector3f(0, -NEAREST, 0);
        }
        return way.mul(1 - Math.clamp(far, NEAREST, most) / far);
    }

    private static Limb arm(
            Vector3f neck, Quaternionf chest, Hand hand, int x, float aside, boolean armed) {
        Vector3f shoulder = shoulder(neck, chest, x);
        Vector3f pole =
                armed && hand.wrist == null
                        ? eased(shoulder, neck, chest, hand, x, aside)
                        : new Vector3f(hand.elbow);
        Limb arm =
                Limb.reach(
                        shoulder,
                        hand.fist,
                        Skeleton.ARM,
                        ELBOW,
                        true,
                        pole,
                        x * aside,
                        hand.wrist != null);
        return hand.wrist == null ? arm : arm.wrist(hand.wrist, x * aside);
    }

    /**
     * Where the elbow points. As the stance says, unless the fist couldn't hold the weapon so or
     * the elbow would come over to the other side. Then it turns about the line from the shoulder
     * to the hand, just as far as it has to.
     */
    private static Vector3f eased(
            Vector3f shoulder, Vector3f neck, Quaternionf chest, Hand hand, int x, float aside) {
        Vector3f line = new Vector3f(hand.fist).sub(shoulder).normalize();
        double need = part((bad(shoulder, neck, chest, hand, hand.elbow, x, aside) - EASY));
        if (need <= 0) {
            return new Vector3f(hand.elbow);
        }
        double inward = Math.max(0, -x * chest.transformInverse(new Vector3f(hand.elbow)).x);
        double[] all = new double[2 * TURNS / STEP + 1];
        double least = Double.POSITIVE_INFINITY;
        for (int i = 0; i < all.length; i++) {
            int turn = i * STEP - TURNS;
            Vector3f pole =
                    new Vector3f(hand.elbow)
                            .rotateAxis((float) Math.toRadians(turn), line.x, line.y, line.z);
            double over = Math.max(0, bad(shoulder, neck, chest, hand, pole, x, aside) - EASY) / 8;
            // Rather out than in: the middle between a way out and a way in is no way at all.
            double in = Math.max(0, -x * chest.transformInverse(new Vector3f(pole)).x - inward);
            all[i] = over * over + Math.pow(turn / 70.0, 2) + 6 * in;
            least = Math.min(least, all[i]);
        }
        // All that are good have a say, so that the elbow never jumps from one to another.
        double sum = 0;
        double says = 0;
        for (int i = 0; i < all.length; i++) {
            double say = Math.exp(3 * (least - all[i]));
            sum += say * (i * STEP - TURNS);
            says += say;
        }
        return new Vector3f(hand.elbow)
                .rotateAxis((float) Math.toRadians(need * sum / says), line.x, line.y, line.z);
    }

    private static double part(double over) {
        double part = Math.clamp(over / (HARD - EASY), 0.0, 1.0);
        return part * part * (3 - 2 * part);
    }

    /** How far the weapon tilts in the fist, in degrees, and more if the elbow is out of place. */
    private static double bad(
            Vector3f shoulder,
            Vector3f neck,
            Quaternionf chest,
            Hand hand,
            Vector3f pole,
            int x,
            float aside) {
        Limb arm = Limb.reach(shoulder, hand.fist, Skeleton.ARM, ELBOW, true, pole, x * aside);
        // Pixels on the own side of the breastbone.
        float own = x * own(arm, neck, chest, x * aside);
        return Math.abs(tilt(arm, hand.blade(), x * aside)) + 12 * Math.max(0, 1 - own);
    }

    /** How far a weapon is from standing square to the forearm that holds it, in degrees. */
    public static double tilt(Limb arm, Vector3f blade, float aside) {
        Vector3f forearm =
                Skeleton.fist(arm, aside).sub(arm.point(new Vector3f(aside, ELBOW, 0))).normalize();
        return Math.toDegrees(Math.asin(Math.clamp(forearm.dot(blade), -1.0F, 1.0F)));
    }

    /** How far an elbow is to the model's left of the breastbone, in pixels. */
    public static float own(Limb arm, Vector3f neck, Quaternionf chest, float aside) {
        return chest.transformInverse(arm.point(new Vector3f(aside, ELBOW, 0)).sub(neck)).x;
    }

    /** Where an elbow points if nobody says anything: down and a little out. */
    public static Vector3f natural(Vector3f shoulder, Quaternionf chest, Vector3f fist, int x) {
        return Skeleton.elbow(chest, x, shoulder, fist).normalize();
    }

    // Give a short step to the hips before asking the knee to straighten.
    private void lower(Vector3f middle, Foot foot, int x, int edge) {
        Vector3f hip = pelvis.transform(new Vector3f(1.9F * x, 0, 0)).add(middle);
        Vector3f to = new Vector3f(foot.sole).sub(hip);
        float distance = to.length();
        float limit = edge > 0 ? 12.14F : 12.36F;
        if (distance > limit) middle.fma(1 - limit / distance, to);
    }

    private Limb leg(Vector3f middle, Foot foot, int x, int edge, boolean guard) {
        Vector3f hip = pelvis.transform(new Vector3f(1.9F * x, 0, 0)).add(middle);
        Vector3f sole = foot.sole;
        if (guard) {
            // At full reach the knee angle has an infinite slope. Round the
            // reach limit over half a pixel on either side (max loss 1/8 px).
            float distance = hip.distance(sole);
            float slack = LEG - distance;
            if (Math.abs(slack) < .5F) {
                float u = slack + .5F;
                sole = new Vector3f(hip).lerp(sole, (LEG - .5F * u * u) / distance);
            }
        }
        Limb leg = Limb.reach(hip, sole, LEG, KNEE, false, foot.knee, 0);
        // The calf turns the edge with it. Recompute the centre after each bend.
        for (int i = 0; edge != 0 && i < 8; i++) {
            Vector3f centre = leg.end().transform(new Vector3f(0, 0, -edge)).add(foot.sole);
            if (leg.point(new Vector3f(0, LEG, 0)).distanceSquared(centre) < .0001F) break;
            leg = Limb.reach(hip, centre, LEG, KNEE, false, foot.knee, 0);
        }
        return leg;
    }

    /** The hand at the end of an arm. */
    public static Hand hand(Limb arm, float aside, Quaternionf weapon) {
        return new Hand(
                Skeleton.fist(arm, aside),
                arm.turn().transform(new Vector3f(0, 0, 1)),
                new Quaternionf(weapon),
                arm.bend().wrist());
    }

    /**
     * The foot at the end of a leg. Its knee points straight away from the line between hip and
     * sole, not along the thigh's front: with the heel high behind, that is nearly the line itself,
     * and once the hips move the knee would turn out to the side.
     */
    public static Foot foot(Limb leg) {
        Vector3f sole = leg.point(new Vector3f(0, LEG, 0));
        Vector3f knee = leg.turn().transform(new Vector3f(0, 0, -1));
        Vector3f line = new Vector3f(sole).sub(leg.at());
        if (line.lengthSquared() > 1) {
            line.normalize();
            knee.sub(line.mul(knee.dot(line))).normalize();
        }
        return new Foot(sole, knee);
    }
}
