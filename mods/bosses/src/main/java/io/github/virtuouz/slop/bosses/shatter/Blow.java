package io.github.virtuouz.slop.bosses.shatter;

import net.minecraft.world.phys.Vec3;

/**
 * Where something strikes the ground: along a line, as an arm that comes down on it, or in one
 * point. Heights don't matter.
 *
 * @param half from the middle of the line to its end
 */
public record Blow(Vec3 at, Vec3 half) {
    static Blow point(Vec3 at) {
        return new Blow(at, Vec3.ZERO);
    }

    /** The place on the line that is nearest. */
    public Vec3 nearest(double x, double z) {
        double length = half.x * half.x + half.z * half.z;
        if (length == 0) {
            return at;
        }
        double share = ((x - at.x) * half.x + (z - at.z) * half.z) / length;
        return at.add(half.scale(Math.clamp(share, -1, 1)));
    }

    public double away(double x, double z) {
        Vec3 near = nearest(x, z);
        return Math.hypot(x - near.x, z - near.z);
    }
}
