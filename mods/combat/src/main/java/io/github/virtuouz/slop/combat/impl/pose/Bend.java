package io.github.virtuouz.slop.combat.impl.pose;

import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * How a straight box of the player model bends at a joint, like an elbow, a knee or the waist. The
 * box hangs down from its pivot, and everything is in the model's pixels.
 *
 * @param spine two full turns along a torso, replacing the single hinge when present
 * @param angle how far the part below the joint is turned, in radians. Below 0 it goes forward, as
 *     an elbow does, above 0 back, as a knee does
 * @param joint how far down the joint is
 * @param twist how far the part below the joint is turned around the box's own length, in radians
 */
public record Bend(
        float angle,
        float joint,
        float twist,
        @Nullable Quaternionf wrist,
        float aside,
        @Nullable Spine spine,
        @Nullable Sections sections) {
    public Bend(
            float angle,
            float joint,
            float twist,
            @Nullable Quaternionf wrist,
            float aside,
            @Nullable Spine spine) {
        this(angle, joint, twist, wrist, aside, spine, null);
    }

    public Bend(float angle, float joint, float twist, @Nullable Quaternionf wrist, float aside) {
        this(angle, joint, twist, wrist, aside, null);
    }

    public Bend(float angle, float joint, float twist) {
        this(angle, joint, twist, null, 0);
    }

    public static Bend torso(Quaternionf pelvis, Quaternionf waist, Quaternionf chest) {
        Quaternionf inverse = new Quaternionf(chest).conjugate();
        return new Bend(
                0,
                6,
                0,
                null,
                0,
                new Spine(new Quaternionf(inverse).mul(waist), inverse.mul(pelvis)));
    }

    public Quaternionf rotation(float y) {
        if (sections != null) return sections.rotation(y);
        if (spine != null) return spine.rotation(y);
        float how = part(y);
        return new Quaternionf().rotationX(angle * how).rotateY(twist * how);
    }

    public static final int MAX_PIECES = 10;

    public int pieces() {
        if (sections != null) return 10;
        if (spine != null) return 8;
        return wrist == null ? 5 : MAX_PIECES;
    }

    public float cut(int i) {
        if (sections != null)
            return i <= 5
                    ? sections.joint() * i / 5
                    : sections.joint() + (sections.end() - sections.joint()) * (i - 5) / 5;
        if (spine != null) return 2 + i;
        if (i > 5) return CUFF + (PALM - CUFF) * (i - 5) / 5;
        return joint + HALF * (2F * i / 5 - 1);
    }

    // The socket stays in the fist. Only the last two pixels turn rigidly with it.
    public static final float CUFF = Skeleton.ARM - 3;
    public static final float PALM = Skeleton.ARM - 1;

    @Nullable
    static Quaternionf mixWrist(@Nullable Quaternionf a, @Nullable Quaternionf b, float how) {
        if (a == null && b == null) return null;
        if (how == 0) return a;
        if (how == 1) return b;
        return (a == null ? new Quaternionf() : new Quaternionf(a))
                .slerp(b == null ? new Quaternionf() : b, how);
    }

    public Quaternionf end(Quaternionf turn) {
        if (sections != null) return turn.mul(sections.last());
        if (spine != null) return turn.mul(spine.belt());
        turn.rotateX(angle).rotateY(twist);
        return wrist == null ? turn : turn.mul(wrist);
    }

    private Quaternionf palm(float y) {
        return y >= PALM ? wrist : new Quaternionf().slerp(wrist, (y - CUFF) / (PALM - CUFF));
    }

    /** The bend takes this much of the box above the joint, and as much below. */
    public static final float HALF = 2;

    public static final Bend NONE = new Bend(0, 0, 0);

    public boolean straight() {
        return sections == null
                && spine == null
                && wrist == null
                && Math.abs(angle) < 1.0E-3F
                && Math.abs(twist) < 1.0E-3F;
    }

    /** How much of the turn a point {@code y} down has, 0 to 1. */
    public float part(float y) {
        return Math.clamp((y - joint + HALF) / (2 * HALF), 0, 1);
    }

    /** Moves a point of the straight box to where the bent one has it. */
    public Vector3f move(Vector3f p) {
        if (sections != null) return sections.move(p);
        if (spine != null) return spine.move(p);
        if (wrist != null && p.y > CUFF) {
            if (p.y < PALM) {
                // Keep the centre line inside the sleeve as the fist folds over.
                float part = (p.y - CUFF) / (PALM - CUFF);
                var end =
                        wrist.transform(new Vector3f(0, PALM - Skeleton.ARM, 0))
                                .add(aside, Skeleton.ARM, 0);
                var centre = new Vector3f(aside, CUFF, 0).lerp(end, part);
                palm(p.y).transform(p.sub(aside, p.y, 0)).add(centre);
            } else {
                wrist.transform(p.sub(aside, Skeleton.ARM, 0)).add(aside, Skeleton.ARM, 0);
            }
            // Continue along the forearm even if a corner rotates above the elbow.
            Vector3f delta = p.sub(0, CUFF, 0).rotateY(twist).rotateX(angle);
            return delta.add(elbow(new Vector3f(0, CUFF, 0)));
        }
        return elbow(p);
    }

    private Vector3f elbow(Vector3f p) {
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

    /** Turns a direction as the box is turned {@code y} down. */
    public Vector3f turn(Vector3f direction, float y) {
        if (sections != null) return rotation(y).transform(direction);
        if (spine != null) return rotation(y).transform(direction);
        if (wrist != null && y > CUFF) palm(y).transform(direction);
        float part = part(y);
        return direction.rotateY(twist * part).rotateX(angle * part);
    }

    public Bend times(float how) {
        if (sections != null) return how == 1 ? this : NONE.mix(this, how);
        if (spine != null) return NONE.mix(this, how);
        return new Bend(angle * how, joint, twist * how, mixWrist(null, wrist, how), aside);
    }

    /** Part of the way from this bend to another. */
    public Bend mix(Bend to, float how) {
        if (sections != null || to.sections != null)
            return how == 1 ? to : how == 0 ? this : Sections.shift(this, to, this, how);
        if (spine != null || to.spine != null) {
            if (how == 0) return this;
            if (how == 1) return to;
            return new Bend(0, 6, 0, null, 0, Spine.of(this).mix(Spine.of(to), how));
        }
        // A box that hangs straight has no joint of its own.
        float from = straight() ? to.joint : joint;
        float into = to.straight() ? from : to.joint;
        return new Bend(
                angle + (to.angle - angle) * how,
                from + (into - from) * how,
                twist + (to.twist - twist) * how,
                mixWrist(wrist, to.wrist, how),
                wrist == null ? to.aside : aside);
    }
}
