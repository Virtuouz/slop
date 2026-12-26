package io.github.virtuouz.slop.combat.impl.pose;

import java.util.List;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * A weapon among a pose's numbers: where it points, and where its flat side faces. Counts in x to
 * the main hand's side, y up and z forward, as poses do.
 *
 * @param hand 1 for the main hand's, -1 for the other's
 */
record Weapon(Channel blade, Channel flat, int hand) {
    static final List<Weapon> ALL =
            List.of(
                    new Weapon(Channel.BLADE, Channel.FLAT, 1),
                    new Weapon(Channel.OTHER_BLADE, Channel.OTHER_FLAT, -1),
                    new Weapon(Channel.VIEW_BLADE, Channel.VIEW_FLAT, 1),
                    new Weapon(Channel.VIEW_OTHER_BLADE, Channel.VIEW_OTHER_FLAT, -1));

    /**
     * The arm that holds a weapon, whose elbow does nothing for the wrist yet.
     *
     * @param shoulder where it is, or anything above the elbow, as the model or the own view counts
     * @param z whether z goes the other way there than in a pose, or all three do
     */
    record Arm(Vector3f shoulder, Vector3f elbow, Vector3f hand, int side, boolean z) {
        Wrist wrist(Vector3f blade, Vector3f edge) {
            return Wrist.of(shoulder, elbow, hand, here(blade), here(edge), side);
        }

        private Vector3f here(Vector3f v) {
            return z ? new Vector3f(v.x, v.y, -v.z) : new Vector3f(v).negate();
        }
    }

    /** The arm that holds this weapon in a pose. */
    Arm arm(double[] pose) {
        return blade.own() ? OwnView.arm(pose, hand) : Skeleton.arm(pose, hand);
    }

    /**
     * @param aside how far to the main hand's side, in degrees
     * @param up how far up. Past 90 it points back over the head
     */
    static double[] pointing(double aside, double up) {
        double a = Math.toRadians(aside);
        double e = Math.toRadians(up);
        return new double[] {Math.sin(a) * Math.cos(e), Math.sin(e), Math.cos(a) * Math.cos(e)};
    }

    /** What says where the forearm of the hand it is in points. */
    Channel arm() {
        if (blade.own()) {
            return hand > 0 ? Channel.VIEW_ARM : Channel.VIEW_OTHER_ARM;
        }
        return hand > 0 ? Channel.ARM : Channel.OTHER_ARM;
    }

    boolean is(Channel channel) {
        return channel == blade || channel == flat;
    }

    Vector3f blade(double[] pose) {
        return get(pose, blade);
    }

    /** Where the side that strikes points. */
    Vector3f edge(double[] pose) {
        Vector3f blade = blade(pose);
        // Seen from the other side, x to the side, y up and z forward are left-handed.
        return square(get(pose, flat).cross(blade).mul(hand), blade);
    }

    void write(double[] pose, Vector3f pointing, Vector3f edge) {
        put(pose, blade, pointing);
        put(pose, flat, new Vector3f(pointing).cross(edge).mul(hand));
    }

    /** Turns the weapon in the hand: to the main hand's side, and up, in degrees. */
    void turn(double[] pose, double aside, double up) {
        Quaternionf by =
                new Quaternionf()
                        .rotateY((float) Math.toRadians(aside))
                        .rotateX((float) -Math.toRadians(up));
        put(pose, blade, by.transform(get(pose, blade)));
        put(pose, flat, by.transform(get(pose, flat)));
    }

    /** What of {@code v} is across {@code along}, as a direction. */
    static Vector3f square(Vector3f v, Vector3f along) {
        Vector3f across = new Vector3f(v).fma(-v.dot(along), along);
        if (across.lengthSquared() < 1.0E-8F) {
            // Any side will do.
            across.set(along.y, along.z, along.x);
            across.fma(-across.dot(along), along);
        }
        return across.normalize();
    }

    static Vector3f get(double[] pose, Channel channel) {
        int at = channel.at();
        Vector3f v = new Vector3f((float) pose[at], (float) pose[at + 1], (float) pose[at + 2]);
        return v.lengthSquared() < 1.0E-8F ? v.set(0, 1, 0) : v.normalize();
    }

    static void put(double[] pose, Channel channel, Vector3f v) {
        int at = channel.at();
        pose[at] = v.x;
        pose[at + 1] = v.y;
        pose[at + 2] = v.z;
    }
}
