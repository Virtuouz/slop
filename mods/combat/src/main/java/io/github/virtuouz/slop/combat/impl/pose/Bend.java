package io.github.virtuouz.slop.combat.impl.pose;

import org.joml.Vector3f;

/**
 * How a straight box of the player model bends at a joint, like an elbow, a knee or the waist. The
 * box hangs down from its pivot, and everything is in the model's pixels.
 *
 * @param angle how far the part below the joint is turned, in radians. Below 0 it goes forward, as
 *     an elbow does, above 0 back, as a knee does
 * @param joint how far down the joint is
 * @param twist how far the part below the joint is turned around the box's own length, in radians
 */
public record Bend(float angle, float joint, float twist) {
    /** The bend takes this much of the box above the joint, and as much below. */
    public static final float HALF = 2;

    public static final Bend NONE = new Bend(0, 0, 0);

    public boolean straight() {
        return Math.abs(angle) < 1.0E-3F && Math.abs(twist) < 1.0E-3F;
    }

    /** How much of the turn a point {@code y} down has, 0 to 1. */
    public float part(float y) {
        return Math.clamp((y - joint + HALF) / (2 * HALF), 0, 1);
    }

    /** Moves a point of the straight box to where the bent one has it. */
    public Vector3f move(Vector3f p) {
        float s = p.y - joint + HALF;
        if (s <= 0) {
            return p;
        }
        float part = Math.min(1, s / (2 * HALF));
        if (twist != 0) {
            p.rotateY(twist * part);
        }
        if (Math.abs(angle) < 1.0E-3F) {
            return p;
        }
        // Along an arc through the joint's range, and straight on after it.
        float turned = angle * part;
        float radius = 2 * HALF / angle;
        float over = Math.max(0, s - 2 * HALF);
        float sin = (float) Math.sin(turned);
        float cos = (float) Math.cos(turned);
        return p.set(
                p.x,
                joint - HALF + radius * sin - p.z * sin + over * cos,
                radius * (1 - cos) + p.z * cos + over * sin);
    }

    /**
     * How much further the end of a limb gets than if its joint were a corner.
     *
     * @param upper where the part above the joint points, and {@code lower} the one below
     */
    static Vector3f round(Vector3f upper, Vector3f lower) {
        float angle = upper.angle(lower);
        Vector3f both = new Vector3f(upper).add(lower);
        if (angle < 1.0E-2F || both.lengthSquared() < 1.0E-6F) {
            return new Vector3f();
        }
        // The arc goes across the corner.
        float across = 4 * HALF / angle * (float) Math.sin(angle / 2);
        return both.mul(across / both.length() - HALF);
    }

    /** Turns a direction as the box is turned {@code y} down. */
    public Vector3f turn(Vector3f direction, float y) {
        float part = part(y);
        return direction.rotateY(twist * part).rotateX(angle * part);
    }

    public Bend times(float how) {
        return new Bend(angle * how, joint, twist * how);
    }
}
