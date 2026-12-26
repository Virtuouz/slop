package io.github.virtuouz.slop.combat.impl.pose;

import org.joml.Vector3f;

/**
 * What a wrist has to do to hold a weapon as it is held. A hand that has done nothing yet holds a
 * weapon across the forearm, with the side that strikes away from it and the thumb away from the
 * upper arm.
 *
 * @param along how far the weapon tilts forward in the grip, toward the line of the forearm, in
 *     degrees. Beyond 90 its striking side would point back at the arm
 * @param bent how far the hand is bent to a flat side of the weapon
 * @param turned how far the forearm is turned about itself, to the outside being positive
 */
public record Wrist(double along, double bent, double turned) {
    /** So far a loose grip and the wrist let a weapon tilt forward, and so far back. */
    public static final double FORWARD = 90;

    public static final double BACK = -45;
    public static final double BENDS = 70;
    public static final double TURNS = 90;

    // What an elbow does for the wrist: so far up to the outside, and so far in front of the body.
    private static final int OUT = 100;
    private static final int IN = -30;
    private static final int STEP = 13;

    /**
     * @param x -1 for the right arm, 1 for the left one
     * @param edge where the weapon's striking side points
     */
    static Wrist of(
            Vector3f shoulder,
            Vector3f elbow,
            Vector3f hand,
            Vector3f blade,
            Vector3f edge,
            int x) {
        Vector3f forearm = new Vector3f(hand).sub(elbow).normalize();
        Vector3f flat = new Vector3f(blade).cross(edge);
        double tilt = Math.atan2(forearm.dot(blade), forearm.dot(edge));
        double bent = Math.asin(Math.clamp(forearm.dot(flat), -1, 1));
        // The thumb as it would be if the hand were neither tilted nor bent, and as it is at ease.
        Vector3f thumb =
                new Vector3f(blade).mul((float) Math.cos(tilt)).fma((float) -Math.sin(tilt), edge);
        Vector3f ease = Weapon.square(new Vector3f(shoulder).sub(elbow), forearm);
        double turned = Math.atan2(new Vector3f(ease).cross(thumb).dot(forearm), ease.dot(thumb));
        return new Wrist(Math.toDegrees(tilt), Math.toDegrees(bent), -x * Math.toDegrees(turned));
    }

    /** How much more than a wrist can do this is, in degrees. */
    public double over() {
        return tilted(FORWARD, BACK) + bent(BENDS) + turned(TURNS);
    }

    /**
     * How hard it is: nothing at ease, and 1 near the limits. Nowhere does it jump, also where a
     * hand bent all the way over could be tilted and turned any way.
     *
     * @param turns how far the forearm turns with ease
     */
    double hard(double turns) {
        double part = Math.min(1, 4 * Math.cos(Math.toRadians(bent)));
        return (2 * bent(45) + part * (tilted(70, -25) + turned(turns))) / 30;
    }

    private double tilted(double forward, double back) {
        double middle = (forward + back) / 2;
        double off = Math.abs(Math.IEEEremainder(along - middle, 360));
        return Math.max(0, off - (forward - back) / 2);
    }

    private double bent(double most) {
        return Math.max(0, Math.abs(bent) - most);
    }

    private double turned(double most) {
        return Math.max(0, Math.abs(turned) - most);
    }

    /**
     * Turns an elbow about the line from shoulder to hand, so far that the wrist has it easy.
     *
     * @param pole where the elbow points if it is free, across that line
     * @param upper how long the upper arm is, and {@code lower} the forearm
     */
    static Vector3f ease(
            Vector3f shoulder,
            Vector3f hand,
            Vector3f pole,
            float upper,
            float lower,
            Vector3f blade,
            Vector3f edge,
            int x) {
        Vector3f way = new Vector3f(hand).sub(shoulder);
        float far = Math.clamp(way.length(), Math.abs(upper - lower) + 0.1F, upper + lower - 0.01F);
        way.normalize();
        Vector3f across = Weapon.square(pole, way);
        float along = (far * far + upper * upper - lower * lower) / (2 * far);
        float off = (float) Math.sqrt(Math.max(0, upper * upper - along * along));
        Vector3f root = new Vector3f();
        Vector3f end = new Vector3f(way).mul(far);
        double sum = 0;
        double all = 0;
        for (int turn = IN; turn <= OUT; turn += STEP) {
            Vector3f to = turned(across, way, turn, x);
            Vector3f elbow = new Vector3f(way).mul(along).fma(off, to);
            double hard = of(root, elbow, end, blade, edge, x).hard(60);
            double raised = turn / 60.0;
            // All that are good have a say, so that the elbow never jumps from one to another.
            double say = Math.exp(-(raised * raised + 1 * hard));
            sum += say * turn;
            all += say;
        }
        return turned(across, way, all < 1.0E-9 ? 0 : sum / all, x);
    }

    private static Vector3f turned(Vector3f across, Vector3f way, double degrees, int x) {
        return new Vector3f(across)
                .rotateAxis((float) Math.toRadians(-x * degrees), way.x, way.y, way.z);
    }
}
