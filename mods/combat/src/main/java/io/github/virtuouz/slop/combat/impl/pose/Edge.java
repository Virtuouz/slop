package io.github.virtuouz.slop.combat.impl.pose;

import org.joml.Vector3f;

/**
 * Which side of a weapon leads. A weapon's picture runs from the grip at the lower left to the tip
 * at the upper right, and what strikes is on its lower right side: a hammer's face, a curved
 * blade's edge.
 */
public final class Edge {
    private Edge() {}

    /**
     * Where the striking side points.
     *
     * @param flat where the picture's front faces
     */
    public static Vector3f of(Vector3f blade, Vector3f flat) {
        return new Vector3f(blade).cross(flat).normalize();
    }

    /**
     * Poses are mirrored for a left hand, but the picture in it isn't: to lead with the same side,
     * it shows its back.
     */
    static Vector3f inHand(Vector3f flat, int side) {
        return side < 0 ? flat.negate() : flat;
    }
}
