package io.github.virtuouz.slop.combat.impl.pose;

import io.github.virtuouz.slop.combat.impl.clip.Clip;
import java.util.function.DoubleSupplier;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * One hand in one's own view with what it holds, in blocks from the eyes: x to the right, y up and
 * z back.
 *
 * @param fist its middle
 * @param forearm where the forearm points, from the elbow to the fist
 * @param weapon takes +z to where the weapon points and +y to where its edge faces
 */
public record OwnHold(Vector3f fist, Vector3f forearm, Quaternionf weapon) {
    static DoubleSupplier wrist = () -> 28;

    /** Authored eye tracks and legacy stances share the client's wrist setting. */
    public static void wristLimit(DoubleSupplier degrees) {
        wrist = degrees;
    }

    // The box of the arm has to go on until it is out of sight, however wide the view is.
    private static final float FAR = 6;
    // A forearm never points back by more than this, as a sine.
    private static final float AHEAD = -0.05F;
    // As near to the eyes as that the arm may not come, or one would look into it.
    private static final float CLEAR = 0.2F;

    /** Both hands must cover the whole move on its clip clock. */
    public static boolean covers(@Nullable Clip clip, double end) {
        return clip != null
                && !clip.own().isEmpty()
                && clip.own().values().stream().allMatch(track -> track.ticks() >= end);
    }

    /**
     * @param elbow where it is, from the eyes. Only a wish: the closed fist decides how far the
     *     weapon can tilt from standing square to the forearm
     */
    public static OwnHold of(Vector3f fist, Vector3f elbow, Quaternionf weapon) {
        Vector3f along = new Vector3f(fist).sub(elbow);
        if (along.lengthSquared() < 1.0E-6F) {
            along.set(0, 1, -1);
        }
        return new OwnHold(fist, along.normalize(), weapon).gripped();
    }

    /**
     * Without a drawing for the own view: what the hand does outside, drawn together so that it
     * stays in the picture.
     *
     * @param fist from the eyes
     * @param side 1 for a right hand, -1 for a left one
     */
    public static OwnHold usual(Vector3f fist, Quaternionf weapon, int side) {
        Vector3f at =
                new Vector3f(
                        0.3F * side + 0.55F * fist.x,
                        -0.38F + 0.45F * (fist.y + 0.5F),
                        -0.62F + 0.3F * Math.clamp(fist.z + 0.45F, -0.6F, 0.6F));
        return of(at, new Vector3f(0.5F * side, -0.75F, 0.1F), weapon);
    }

    public Vector3f blade() {
        return weapon.transform(new Vector3f(0, 0, 1));
    }

    public Vector3f flat() {
        return weapon.transform(new Vector3f(1, 0, 0));
    }

    public OwnHold mix(OwnHold to, float how) {
        if (how >= 1) {
            return to;
        }
        Quaternionf way = new Quaternionf().rotationTo(forearm, to.forearm);
        return new OwnHold(
                        new Vector3f(fist).lerp(to.fist, how),
                        new Quaternionf()
                                .slerp(way, how)
                                .transform(new Vector3f(forearm))
                                .normalize(),
                        new Quaternionf(weapon).slerp(to.weapon, how))
                .gripped();
    }

    public OwnHold nearHaft(OwnHold reference) {
        return new OwnHold(fist, forearm, Stance.nearestFace(reference.weapon, weapon));
    }

    public OwnHold catchHaft(OwnHold from, OwnHold to, float left) {
        return mended(from.nearHaft(to), to, left);
    }

    /** Makes up for a jump, see {@link Stance#mended}. */
    public OwnHold mended(OwnHold from, OwnHold to, float left) {
        if (left <= 0) {
            return this;
        }
        return shifted(from, to, left).gripped();
    }

    /** Keep the intermediate turns free until the full correction is known. */
    public OwnHold shifted(OwnHold from, OwnHold to, float left) {
        return new OwnHold(
                Stance.mended(fist, from.fist, to.fist, left),
                Stance.turned(forearm, from.forearm, to.forearm, left),
                Stance.mended(weapon, from.weapon, to.weapon, left));
    }

    /**
     * The whole arm turns with the weapon where the fist couldn't hold it. Nor may the elbow come
     * to lie ahead of the fist: one would see the arm from its wrong end.
     */
    public OwnHold gripped() {
        Vector3f blade = blade();
        Vector3f held = Forearm.held(forearm, blade);
        if (held.z > -AHEAD) {
            // Move onto the forward rim. If the blade points back, relax the tilt
            // enough to reach that rim even when the wrist can turn a full 90 degrees.
            float radius = (float) Math.sqrt(1 - AHEAD * AHEAD);
            float width = (float) Math.hypot(blade.x, blade.y);
            if (width < 1e-5F) {
                held = new Vector3f(held.x, held.y, 0);
                if (held.lengthSquared() < 1e-8F) held.set(0, 1, 0);
                held.normalize(radius).z = -AHEAD;
            } else {
                float along =
                        Math.clamp((held.dot(blade) + AHEAD * blade.z) / width, -radius, radius);
                float across = (float) Math.sqrt(Math.max(0, radius * radius - along * along));
                var axis = new Vector3f(blade.x, blade.y, 0).div(width);
                var perpendicular = new Vector3f(-axis.y, axis.x, 0);
                held =
                        new Vector3f(0, 0, -AHEAD)
                                .fma(along, axis)
                                .fma(Math.copySign(across, held.dot(perpendicular)), perpendicular);
            }
        }
        return new OwnHold(fist, held, weapon);
    }

    /** Everything turned about the upright line through the eyes, to the left. */
    public OwnHold around(float angle) {
        return new OwnHold(
                new Vector3f(fist).rotateY(angle),
                new Vector3f(forearm).rotateY(angle),
                new Quaternionf(weapon).rotateLocalY(angle));
    }

    /**
     * The arm to draw: it comes from out of sight and never passes through the eyes.
     *
     * @param side 1 for a right arm, -1 for a left one
     */
    public OwnArm arm(int side, boolean slim) {
        return OwnArm.of(new Vector3f(fist).fma(-FAR, forearm), fist, blade(), side, slim);
    }

    /** Whether the line of the arm leaves the eyes alone. */
    public boolean clear() {
        float along = Math.max(0, fist.dot(forearm));
        return new Vector3f(fist).fma(-along, forearm).length() > CLEAR;
    }
}
