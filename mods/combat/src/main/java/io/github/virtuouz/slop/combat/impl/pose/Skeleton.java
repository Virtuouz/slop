package io.github.virtuouz.slop.combat.impl.pose;

import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;

/**
 * A whole body in one moment, as the player model counts: in pixels, x to the player's left, y down
 * from the neck of someone standing and z back.
 *
 * @param neck where head and chest meet
 * @param chest how the chest is turned
 * @param waist how the lower end of the body stays with the hips
 * @param hand the arm with the weapon
 * @param front the leg across from it
 * @param blade where the blade points
 * @param flat where its flat side faces
 * @param otherBlade where the blade in the other hand points, of a pair
 * @param otherFlat where the flat side of that one faces
 * @param held how far from the weapon's grip toward its tip the main hand holds it
 */
public record Skeleton(
        Vector3f neck,
        Quaternionf chest,
        Bend waist,
        Limb hand,
        Limb other,
        Limb front,
        Limb rear,
        Vector3f blade,
        Vector3f flat,
        Vector3f otherBlade,
        Vector3f otherFlat,
        float held) {
    /** From the shoulder to the middle of the fist. */
    public static final float ARM = 9;

    static final float ELBOW = 4;
    static final float LOWER = ARM - ELBOW;
    // An arm reaches so far without effort, and so far at most.
    private static final float EASY = 8.5F;
    private static final float STRETCHED = 8.95F;
    // Where an arm points before the elbow is turned with it.
    private static final Vector3f FORWARD = new Vector3f(0, 0.25F, -1).normalize();
    private static final float LEG = 12;
    private static final float KNEE = 6;
    private static final float WAIST = 8;
    // Arms and blade follow the look around here, above the ground.
    private static final float SHOULDERS = 21;

    /**
     * @param p a pose's numbers, see {@link Channel}
     * @param side 1 for a right-handed player, -1 for a left-handed one
     * @param yaw how far the look is off the body to the right, in radians
     * @param pitch how far it is down
     * @param slim whether the arms are the narrow ones
     * @param legs how much the hips move, 0 for a rider's
     * @param holding what the hands do with their weapons
     * @param length how long the main hand's weapon is from its grip to its tip
     * @param otherLength the same for the other hand's
     */
    public static Skeleton of(
            double[] p,
            Gait.Step step,
            int side,
            float yaw,
            float pitch,
            boolean slim,
            double legs,
            Holding holding,
            float length,
            float otherLength) {
        int hips = Channel.HIPS.at();
        int turn = Channel.TURN.at();
        int lean = Channel.LEAN.at();
        double aim = Math.clamp(p[Channel.AIM.at()], 0.0, 1.0);
        double moving = step.moving();
        double still = 1 - moving;

        // What the way of moving adds to the hips, and so to everything above them.
        double sunk =
                legs
                        * ((step.bounce() - step.drop()) * moving
                                - 3 * step.sneak()
                                - 3.5 * step.landing()
                                - 0.6 * step.air());
        double hipSide = legs * p[hips] * (1 - 0.5 * moving);
        double hipUp = legs * p[hips + 1] * (1 - 0.6 * moving) + sunk;
        double hipForward = legs * (p[hips + 2] * (1 - 0.7 * moving) - 2 * step.sneak());
        double hipTurn = p[turn] * (1 - 0.6 * moving) + 5 * step.swing() * moving;
        Vector3f middle = place(side, hipSide, 12 + hipUp, hipForward);

        float lookYaw = (float) (yaw * aim);
        float lookPitch = (float) (pitch * aim * 0.8);
        float bend =
                (float)
                        Math.toRadians(
                                p[lean]
                                        + moving * step.forward() * (3 + 22 * step.sprint())
                                        + 22 * step.sneak()
                                        + 10 * step.landing()
                                        + Math.max(0, Math.toDegrees(lookPitch)) * 0.35);
        float chestTurn =
                side * (float) Math.toRadians(p[turn + 1] - 7 * step.swing() * moving * (1 - aim))
                        + lookYaw;
        Quaternionf chest =
                new Quaternionf()
                        .rotationZYX(-side * (float) Math.toRadians(p[lean + 1]), chestTurn, bend);
        float pelvisTurn = side * (float) Math.toRadians(hipTurn);
        Bend waist = new Bend(-bend, WAIST, pelvisTurn - chestTurn);
        Vector3f neck =
                new Vector3f(middle)
                        .sub(chest.transform(waist.move(new Vector3f(0, 12, 0)), new Vector3f()));

        // The arms swing against the legs, less so while they are busy.
        double swing = step.swing() * moving * (1 - aim);
        double far = 1.5 + 5 * step.sprint();
        Vector3f mainHand =
                hand(
                        p,
                        Channel.HAND,
                        side,
                        sunk,
                        swing * far * 0.5,
                        lookYaw,
                        lookPitch,
                        bend,
                        p[lean]);
        Vector3f otherHand =
                hand(
                        p,
                        Channel.OTHER_HAND,
                        side,
                        sunk,
                        -swing * far * 1.3,
                        lookYaw,
                        lookPitch,
                        bend,
                        p[lean]);
        Vector3f blade = pointing(p, Channel.BLADE, side, lookYaw, lookPitch);
        Vector3f otherBlade = pointing(p, Channel.OTHER_BLADE, side, lookYaw, lookPitch);
        Shaft shaft = Shaft.of(p, length, 1);
        float held = holding == Holding.BOTH ? shaft.main() : 0;
        if (legs >= 1) {
            // In the air there is room below.
            float room = 24 + 24 * (float) step.air();
            above(blade, room - mainHand.y, length - held + 1.6F);
            above(otherBlade, room - otherHand.y, otherLength + 1.6F);
        }
        float aside = slim ? 0.5F : 1;
        Vector3f mainRoot = shoulder(neck, chest, -side);
        Vector3f otherRoot = shoulder(neck, chest, side);
        Vector3f flat = facing(p, Channel.FLAT, side, side, lookYaw, lookPitch);
        Vector3f otherFlat = facing(p, Channel.OTHER_FLAT, side, -side, lookYaw, lookPitch);
        Vector3f mainForearm = pointing(p, Channel.ARM, side, lookYaw, lookPitch);
        Vector3f otherForearm = pointing(p, Channel.OTHER_ARM, side, lookYaw, lookPitch);
        Vector3f mainPole = elbow(chest, -side, mainRoot, mainHand);
        Vector3f otherPole = elbow(chest, side, otherRoot, otherHand);
        Limb main =
                arm(
                        mainRoot,
                        mainHand,
                        Forearm.held(mainForearm, blade),
                        mainPole,
                        -side * aside);
        Limb other = arm(otherRoot, otherHand, otherPole, side * aside);
        if (holding == Holding.PAIR) {
            Vector3f forearm = Forearm.held(otherForearm, otherBlade);
            other = arm(otherRoot, otherHand, forearm, otherPole, side * aside);
        }
        float grasp =
                holding == Holding.BOTH
                        ? (float) Math.clamp(p[Channel.HOLD.at() + 2], 0.0, 1.0)
                        : 0;
        if (grasp > 0) {
            Vector3f mainLower = Forearm.held(mainForearm, blade).mul(LOWER);
            Vector3f otherLower = Forearm.held(otherForearm, blade).mul(LOWER);
            // Both forearms and the shaft between the fists are known, and so is the way from the
            // one elbow to the other, which are each an upper arm away from their shoulder.
            Vector3f from = new Vector3f(mainRoot).add(mainLower).sub(otherLower);
            Vector3f half =
                    shaft.reach(from, blade, otherRoot, 1.98F * ELBOW, 1).sub(otherRoot).div(2);
            float left = (float) Math.sqrt(Math.max(0, ELBOW * ELBOW - half.lengthSquared()));
            Vector3f both =
                    Weapon.square(new Vector3f(mainHand).sub(mainLower).sub(mainRoot), half.normalize(new Vector3f()))
                            .mul(left);
            Vector3f mainTo = new Vector3f(mainRoot).add(mainLower).add(both).sub(half);
            Vector3f otherTo = new Vector3f(otherRoot).add(otherLower).add(both).add(half);
            mainHand.lerp(mainTo, grasp);
            otherHand.lerp(otherTo, grasp);
            Vector3f forearm = forearm(other).lerp(otherLower.div(LOWER), grasp).normalize();
            main = arm(mainRoot, mainHand, mainLower.div(LOWER), mainPole, -side * aside);
            other = arm(otherRoot, otherHand, forearm, otherPole, side * aside);
            // What is still out of reach tilts the weapon to where both hands can have it.
            Vector3f line = fist(main, -side * aside).sub(fist(other, side * aside));
            blade.lerp(line.normalize(-Math.signum(shaft.other())), grasp).normalize();
        }

        Quaternionf pelvis = new Quaternionf().rotationY(pelvisTurn);
        Limb front =
                leg(
                        hip(middle, pelvis, side),
                        foot(
                                p,
                                Channel.FRONT_FOOT,
                                step.front(),
                                -2,
                                step.frontTurn(),
                                step.frontLift(),
                                step,
                                1),
                        side,
                        (float) (0.25 * still),
                        pelvis);
        Limb rear =
                leg(
                        hip(middle, pelvis, -side),
                        foot(
                                p,
                                Channel.REAR_FOOT,
                                step.rear(),
                                2,
                                step.rearTurn(),
                                step.rearLift(),
                                step,
                                -1),
                        side,
                        (float) (-0.4 * still),
                        pelvis);

        return new Skeleton(
                neck,
                chest,
                waist,
                main,
                other,
                front,
                rear,
                blade,
                flat,
                otherBlade,
                otherFlat,
                held);
    }

    private static Vector3f pointing(
            double[] p, Channel channel, int side, float yaw, float pitch) {
        int at = channel.at();
        Vector3f blade =
                new Vector3f((float) (-side * p[at]), (float) -p[at + 1], (float) -p[at + 2]);
        return look(blade.normalize(), yaw, pitch);
    }

    private static Vector3f facing(
            double[] p, Channel channel, int side, int hand, float yaw, float pitch) {
        int at = channel.at();
        Vector3f flat =
                new Vector3f((float) (-side * p[at]), (float) -p[at + 1], (float) -p[at + 2]);
        return look(Edge.inHand(flat, hand), yaw, pitch);
    }

    /**
     * How far a weapon slides through the fist toward its tip, in blocks. Held in line with the
     * forearm, its other end would come out of the arm.
     *
     * @param along the cosine of the angle between blade and forearm
     */
    public static float slide(float along) {
        float how = Math.clamp((along - 0.3F) / 0.5F, 0, 1);
        return 0.1F * how * how * (3 - 2 * how);
    }

    /**
     * Raises a blade so far that its tip stays out of the ground, however long the weapon is.
     *
     * @param blade where it points, down being y
     * @param height how high the hand is
     * @param length from the hand to the tip
     */
    public static Vector3f above(Vector3f blade, float height, float length) {
        float most = Math.max(0, height) / length;
        float aside = (float) Math.sqrt(blade.x * blade.x + blade.z * blade.z);
        if (blade.y <= most || aside < 1.0E-3F) {
            return blade;
        }
        float stretch = (float) Math.sqrt(1 - most * most) / aside;
        return blade.set(blade.x * stretch, most, blade.z * stretch);
    }

    /**
     * Where an elbow points: down and a little out for an arm held forward, and turned with the arm
     * from there, so that it never flips over.
     *
     * @param x -1 for the right arm, 1 for the left one
     */
    private static Vector3f elbow(Quaternionf chest, int x, Vector3f shoulder, Vector3f hand) {
        Vector3f way = new Vector3f(hand).sub(shoulder);
        chest.transformInverse(way);
        Quaternionf turn = new Quaternionf().rotationTo(FORWARD, way.normalize());
        return chest.transform(turn.transform(new Vector3f(0.5F * x, 0.6F, 0)));
    }

    /** The chest of a pose that stands, seen from behind as a pose counts. */
    private record Chest(Vector3f neck, Quaternionf turn) {
        static Chest of(double[] p) {
            int hips = Channel.HIPS.at();
            int turn = Channel.TURN.at();
            int lean = Channel.LEAN.at();
            float bend = (float) Math.toRadians(p[lean]);
            float chestTurn = (float) Math.toRadians(p[turn + 1]);
            Quaternionf chest =
                    new Quaternionf()
                            .rotationZYX((float) -Math.toRadians(p[lean + 1]), chestTurn, bend);
            Bend waist = new Bend(-bend, WAIST, (float) Math.toRadians(p[turn]) - chestTurn);
            Vector3f neck =
                    place(1, p[hips], 12 + p[hips + 1], p[hips + 2])
                            .sub(chest.transform(waist.move(new Vector3f(0, 12, 0)), new Vector3f()));
            return new Chest(neck, chest);
        }

        Vector3f shoulder(int hand) {
            return Skeleton.shoulder(neck, turn, -hand);
        }
    }

    /**
     * Where the shoulder of a pose is, as a pose counts.
     *
     * @param hand 1 for the main hand's, -1 for the other's
     */
    static Vector3f shoulder(double[] p, int hand) {
        Vector3f shoulder = Chest.of(p).shoulder(hand);
        return new Vector3f(-shoulder.x, 24 - shoulder.y, -shoulder.z);
    }

    /**
     * Where the forearm of a pose points if its elbow is free.
     *
     * @param to where the hand is, both as a pose counts
     */
    static Vector3f free(double[] p, int hand, Vector3f to) {
        Chest chest = Chest.of(p);
        Vector3f shoulder = chest.shoulder(hand);
        Vector3f fist = place(1, to.x, to.y, to.z);
        Limb arm = arm(shoulder, fist, elbow(chest.turn, -hand, shoulder, fist), -hand);
        return forearm(arm).negate();
    }

    /** Where a bent arm's lower part points. */
    static Vector3f forearm(Limb arm) {
        return arm.point(new Vector3f(0, ARM, 0))
                .sub(arm.point(new Vector3f(0, ELBOW + Bend.HALF, 0)))
                .normalize();
    }

    /** The arm with a pose's weapon while standing. */
    static Weapon.Arm arm(double[] p, int hand) {
        Chest chest = Chest.of(p);
        Vector3f shoulder = chest.shoulder(hand);
        int at = (hand > 0 ? Channel.HAND : Channel.OTHER_HAND).at();
        Vector3f fist = place(1, p[at], p[at + 1], p[at + 2]);
        Vector3f forearm = pointing(p, hand > 0 ? Channel.ARM : Channel.OTHER_ARM, 1, 0, 0);
        Limb arm =
                arm(shoulder, fist, forearm, elbow(chest.turn, -hand, shoulder, fist), -hand);
        return new Weapon.Arm(
                shoulder,
                arm.point(new Vector3f(0, ELBOW, 0)),
                arm.point(new Vector3f(0, ARM, 0)),
                -hand,
                false);
    }

    /**
     * An arm whose forearm points as given, with its fist as near to {@code hand} as that lets it.
     *
     * @param pole where the elbow points while the arm is straight
     */
    private static Limb arm(
            Vector3f shoulder, Vector3f hand, Vector3f forearm, Vector3f pole, float aside) {
        return Limb.pointing(shoulder, hand, ARM, ELBOW, true, forearm, pole, aside);
    }

    /**
     * An arm whose fist is at {@code hand}, and whose elbow points to {@code pole}. It is never
     * quite straight: an elbow would snap there.
     */
    public static Limb arm(Vector3f shoulder, Vector3f hand, Vector3f pole, float aside) {
        Vector3f way = new Vector3f(hand).sub(shoulder);
        float far = way.length();
        if (far > EASY) {
            float left = STRETCHED - EASY;
            float soft = EASY + left * (1 - (float) Math.exp((EASY - far) / left));
            return Limb.reach(
                    shoulder, way.mul(soft / far).add(shoulder), ARM, ELBOW, true, pole, aside);
        }
        return Limb.reach(shoulder, hand, ARM, ELBOW, true, pole, aside);
    }

    /** Where the middle of an arm's fist is, whose box is {@code aside} its pivot. */
    public static Vector3f fist(Limb arm, float aside) {
        return arm.point(new Vector3f(aside, ARM, 0));
    }

    private static Vector3f place(int side, double right, double up, double forward) {
        return new Vector3f((float) (-side * right), (float) (24 - up), (float) -forward);
    }

    private static Vector3f look(Vector3f v, float yaw, float pitch) {
        return v.rotateX(pitch).rotateY(yaw);
    }

    private static Vector3f hand(
            double[] p,
            Channel channel,
            int side,
            double sunk,
            double swing,
            float yaw,
            float pitch,
            float bend,
            double drawn) {
        int at = channel.at();
        Vector3f hand = place(side, p[at], p[at + 1] + sunk, p[at + 2] + swing);
        // Leaning further than the pose was drawn takes the hands along.
        hand.y -= 12;
        hand.rotateX(bend - (float) Math.toRadians(drawn));
        hand.y += 12;
        float around = 24 - SHOULDERS;
        hand.y -= around;
        look(hand, yaw, pitch);
        hand.y += around;
        return hand;
    }

    /**
     * @param x -1 for the right one, 1 for the left
     */
    Vector3f shoulder(int x) {
        return shoulder(neck, chest, x);
    }

    // Two pixels below the neck, and beside the chest.
    private static Vector3f shoulder(Vector3f neck, Quaternionf chest, int x) {
        return chest.transform(new Vector3f(5 * x, 2, 0)).add(neck);
    }

    private static Vector3f hip(Vector3f middle, Quaternionf pelvis, int x) {
        return pelvis.transform(new Vector3f(1.9F * x, 0, 0)).add(middle);
    }

    /** Where a foot is: as drawn when standing, by its steps when walking. */
    private static Vector3d foot(
            double[] p,
            Channel channel,
            Vector3d walk,
            double beside,
            double turned,
            double lift,
            Gait.Step step,
            int ahead) {
        int at = channel.at();
        Vector3d foot = new Vector3d(p[at], p[at + 1] + lift, p[at + 2]);
        // As seen from above, turning to the main hand's side.
        double a = Math.toRadians(turned);
        foot.set(
                foot.x * Math.cos(a) + foot.z * Math.sin(a),
                foot.y,
                foot.z * Math.cos(a) - foot.x * Math.sin(a));
        Vector3d stepping = new Vector3d(walk).add(beside, 0, 0);
        // Sideways the feet pass in front of each other.
        stepping.z += ahead * 2 * (1 - Math.abs(step.forward()));
        foot.lerp(stepping, step.moving());
        // In the air one knee goes up, and falling both feet reach for the ground.
        double up = Math.clamp(0.6 + step.rise() * 1.6, 0.0, 1.0);
        Vector3d jump =
                ahead > 0
                        ? new Vector3d(beside, 1 + 4 * up, 3.5)
                        : new Vector3d(beside, 1 + 1.5 * up, -4 * up - 1);
        return foot.lerp(jump, step.air());
    }

    private static Limb leg(Vector3f hip, Vector3d foot, int side, float out, Quaternionf pelvis) {
        Vector3f target = place(side, foot.x, foot.y, foot.z);
        Vector3f pole = pelvis.transform(new Vector3f(side * out, 0, -1));
        Limb leg = Limb.reach(hip, target, LEG, KNEE, false, pole, 0);
        // A tilted sole's lower edge would sink into the ground.
        Vector3f shin = leg.end().transform(new Vector3f(0, 1, 0));
        float edge = 2 * (float) Math.sqrt(Math.max(0, 1 - shin.y * shin.y));
        target.y -= edge;
        return Limb.reach(hip, target, LEG, KNEE, false, pole, 0);
    }
}
