package io.github.virtuouz.slop.bosses.celophane;

import net.minecraft.world.phys.Vec3;

/**
 * The rhythm of her barrage, in bars of three. On one a large ring lies on a player, on two a
 * smaller one to the left of it, on three one to its right, as seen from her. So whoever goes
 * toward her or away from her on one is safe until the next bar, and that is what there is to
 * learn.
 */
final class Waltz {
    static final int BEATS = 3;

    private Waltz() {}

    /**
     * Where a ring is wished for on two or three.
     *
     * @param one the middle of the large ring of this bar
     * @param from where she is
     * @param beat 1 for two, 2 for three
     * @param away from the middle of the one to that of the other, in blocks
     */
    static Vec3 beside(Vec3 one, Vec3 from, int beat, double away) {
        Vec3 way = one.subtract(from).multiply(1, 0, 1);
        way = way.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : way.normalize();
        Vec3 left = new Vec3(way.z, 0, -way.x);
        return one.add(left.scale(beat == 1 ? away : -away));
    }
}
