package io.github.virtuouz.slop.combat.impl.pose;

import org.joml.Vector3f;

/**
 * Two hands on one weapon.
 *
 * @param main how far from the weapon's grip toward its tip the main hand is
 * @param other how far from the main hand the other one is, against the way to the tip where it is
 *     below 0
 */
public record Shaft(float main, float other) {
    // Fists are 4 pixels high. Closer than this they would be one, and much further apart no two
    // arms hold a weapon.
    private static final float NEAR = 4.4F;
    private static final float FAR = 9;

    /**
     * @param pose a pose's numbers, whose {@link Channel#HOLD} counts in parts of the weapon
     * @param length from the weapon's grip to its tip
     * @param pixel how long one of the model's pixels is, in what {@code length} counts
     */
    public static Shaft of(double[] pose, float length, float pixel) {
        int at = Channel.HOLD.at();
        float main = (float) pose[at] * length;
        float apart = (float) (pose[at + 1] - pose[at]) * length;
        float size = Math.clamp(Math.abs(apart), NEAR * pixel, FAR * pixel);
        return new Shaft(main, apart > 0 ? size : -size);
    }

    /**
     * Where on the weapon the other hand takes hold: as drawn, or as far toward the main hand as an
     * arm that is too short makes it slide.
     *
     * @param hand where the main hand is
     * @param blade where the weapon points
     * @param shoulder the other arm's
     * @param arm how far that arm reaches
     */
    public Vector3f reach(
            Vector3f hand, Vector3f blade, Vector3f shoulder, float arm, float pixel) {
        Vector3f way = new Vector3f(blade).normalize(Math.signum(other));
        float most = Math.abs(other);
        Vector3f from = new Vector3f(hand).sub(shoulder);
        // How far along the shaft it is to the edge of what the arm reaches.
        float along = from.dot(way);
        float inside = along * along - from.lengthSquared() + arm * arm;
        float edge = inside <= 0 ? -along : -along + (float) Math.sqrt(inside);
        float there = Math.clamp(edge, Math.min(NEAR * pixel, most), most);
        return new Vector3f(hand).fma(there, way);
    }
}
