package io.github.virtuouz.slop.occupations.client.body;

import java.util.List;

/**
 * What a box hangs on. The order is that of the files, and the numbers are pixels: the limb bends
 * at {@code joint} down from its pivot, or not at all with 0.
 */
enum Limb {
    HEAD(0),
    BODY(0),
    // An arm turns 2 pixels below its top.
    RIGHT_ARM(4),
    LEFT_ARM(4),
    RIGHT_LEG(6),
    LEFT_LEG(6),
    /** The tails of a coat, the front ones each on its own leg. */
    RIGHT_TAIL(0),
    LEFT_TAIL(0),
    BACK_TAIL(0),
    /** Cloth across, in front and behind. */
    FRONT(0),
    BACK(0),
    /** What is carried on the back. */
    GEAR(0),
    /** What of it hangs or trails. */
    LOOSE(0),
    RIGHT_EAR(0),
    LEFT_EAR(0),
    /** An apron, which both knees push. */
    APRON(0);

    static final List<Limb> ALL = List.of(values());

    /** Half of the stretch that bends, and how many steps the bend has. As armor has them. */
    static final int HALF = 2;

    static final int LEVELS = 5;

    final int joint;

    Limb(int joint) {
        this.joint = joint;
    }

    /** How far down from the pivot a level is. */
    int height(int level) {
        return joint - HALF + level;
    }

    /** The level nearest to a height. */
    int level(float height) {
        return Math.clamp(Math.round(height - height(0)), 0, LEVELS - 1);
    }
}
