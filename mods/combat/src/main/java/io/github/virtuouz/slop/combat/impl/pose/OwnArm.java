package io.github.virtuouz.slop.combat.impl.pose;

import java.util.ArrayList;
import java.util.List;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The arm in one's own view: the game's plain block of an arm, from a shoulder out of sight to a
 * hand that a weapon's grip goes through. Counts in blocks from the eyes: x to the right, y up and
 * z back.
 *
 * @param quads its surface, with places on the player's skin
 * @param forearm where it points
 * @param fist where its hand is
 */
public record OwnArm(List<Quad> quads, Vector3f forearm, Vector3f fist) {
    // A little smaller than the game would draw it so near, which lets a weapon look its size.
    static final float PIXEL = 0.8F / 16;
    // From the middle of the grip to the arm's end, in pixels: as deep as in the hand of others.
    private static final float END = 2;
    // How far the arm goes on behind the shoulder, in blocks, so that its end is never seen.
    private static final float MORE = 0.7F;
    // How long the arm on the skin is, in pixels.
    private static final float LONG = 12;

    /**
     * One flat piece.
     *
     * @param corners in the order that shows its front
     * @param uv for every corner the place on the skin, in the skin's pixels
     * @param skin whether it is skin, or else the second layer around it
     */
    public record Quad(Vector3f[] corners, float[] uv, Vector3f normal, boolean skin) {}

    /**
     * @param shoulder where the arm comes from
     * @param grip where the hand is to have the weapon
     * @param up where the thumb is to point, as far as it can
     * @param side 1 for the right arm, -1 for the left
     * @param slim whether the arm is a narrow one
     */
    public static OwnArm of(Vector3f shoulder, Vector3f grip, Vector3f up, int side, boolean slim) {
        Vector3f along = new Vector3f(grip).sub(shoulder);
        float far = along.length();
        along.normalize();
        Vector3f thumb = Weapon.square(up, along);
        Vector3f back = new Vector3f(along).cross(thumb).mul(side);
        Vector3f end = new Vector3f(grip).fma(END * PIXEL, along);
        Vector3f start = new Vector3f(end).fma(-LONG * PIXEL, along);
        Vector3f root = new Vector3f(end).fma(-Math.max(LONG * PIXEL, far + MORE), along);
        List<Quad> quads = new ArrayList<>();
        Skin skin = new Skin(side, slim, along, back, thumb);
        for (int layer = 0; layer < 2; layer++) {
            skin.tube(quads, start, 20, end, 32, layer == 0);
            // Where the arm on the skin is too short to come from out of sight, its edge goes on.
            skin.tube(quads, root, 20, start, 20.5F, layer == 0);
            skin.cap(quads, end, layer == 0);
        }
        return new OwnArm(quads, along, new Vector3f(grip));
    }

    /**
     * Keep the drawn forearm, even when the elbow comes in front of the fist. Only the sleeve above
     * the elbow extends back out of frame.
     */
    public static OwnArm bent(OwnHold hold, int side, int weaponSide, boolean slim) {
        var along = hold.forearm();
        var fist = hold.fist();
        float size = Math.clamp(-fist.z * .68F, 1, 1.8F);
        var elbow = new Vector3f(fist).fma(-5 * PIXEL * size, along);
        // Leave room below the fists for a planted head. Open the elbows to the
        // weapon side as the haft points down, then follow the lift from below.
        float plant = Math.clamp(.35F - hold.blade().y * 1.6F, 0, 1);
        plant *= plant * (3 - 2 * plant);
        // Anchor just past the image border instead of behind the eye. A sleeve
        // running all the way to the near plane widens into a spike in wide view.
        var root =
                new Vector3f(weaponSide * 1.28F + side * .83F, -1.9F, -.98F)
                        .lerp(
                                new Vector3f(
                                        weaponSide * 3.4F, side == weaponSide ? .52F : -.4F, -.98F),
                                plant);
        var upper = new Vector3f(elbow).sub(root);
        if (upper.lengthSquared() < 1e-6F) upper.set(0, 1, -1);
        upper.normalize();
        var top = skin(upper, hold.blade(), side, slim, size);
        var lower = skin(along, hold.blade(), side, slim, size);
        var end = new Vector3f(fist).fma(END * PIXEL * size, along);
        var quads = new ArrayList<Quad>();
        for (boolean first : new boolean[] {true, false}) {
            top.tube(quads, root, 20, new Vector3f(elbow).fma(.08F, upper), 25, first);
            lower.tube(quads, new Vector3f(elbow).fma(-.08F, along), 25, end, 32, first);
            lower.cap(quads, end, first);
        }
        return new OwnArm(quads, along, fist);
    }

    /** Two separately keyed boxes. Keep the skin and sleeve layers on both. */
    public static OwnArm grip(
            OwnHold held, Vector3f elbow, Quaternionf hand, int side, boolean slim) {
        var fist = held.fist();
        var along = new Vector3f(fist).sub(elbow).normalize();
        var palm = hand.transform(new Vector3f(0, 0, 1));
        var lower = skin(along, held.blade(), side, slim, .9F);
        var glove = skin(palm, hand.transform(new Vector3f(0, 1, 0)), side, slim, .9F);
        var end = new Vector3f(fist).fma(.09F, palm);
        var quads = new ArrayList<Quad>();
        for (boolean first : new boolean[] {true, false}) {
            lower.tube(quads, elbow, 20, new Vector3f(fist).fma(-.06F, along), 28, first);
            glove.tube(quads, new Vector3f(fist).fma(-.09F, palm), 28, end, 32, first);
            glove.cap(quads, end, first);
        }
        return new OwnArm(quads, along, fist);
    }

    private static Skin skin(Vector3f along, Vector3f up, int side, boolean slim, float size) {
        var thumb = Weapon.square(up, along);
        return new Skin(
                side,
                slim,
                along,
                new Vector3f(along).cross(thumb).mul(side * size),
                thumb.mul(size));
    }

    /** An arm's directions, and where its sides are on a player's skin. */
    private record Skin(int side, boolean slim, Vector3f along, Vector3f back, Vector3f thumb) {
        // How far the second layer is from the skin, in pixels.
        private static final float LAYER = 0.25F;

        void tube(List<Quad> quads, Vector3f from, float v0, Vector3f to, float v1, boolean first) {
            for (int face = 0; face < 4; face++) {
                Vector3f[] corners = {
                    corner(from, face, first),
                    corner(from, face + 1, first),
                    corner(to, face + 1, first),
                    corner(to, face, first)
                };
                float u = u(face, 0);
                float w = u(face, 1);
                float[] uv = {u, v0, w, v0, w, v1, u, v1};
                Vector3f away = new Vector3f((face & 1) == 0 ? back : thumb);
                quads.add(quad(corners, uv, face == 0 || face == 1 ? away : away.negate(), first));
            }
        }

        /** The hand's flat end. */
        void cap(List<Quad> quads, Vector3f end, boolean first) {
            Vector3f at = new Vector3f(end).fma(first ? 0 : LAYER * PIXEL, along);
            Vector3f[] corners = new Vector3f[4];
            for (int i = 0; i < 4; i++) {
                corners[i] = corner(at, i, first);
            }
            float u = left() + 4 + width();
            float w = u + width();
            quads.add(quad(corners, new float[] {w, 16, w, 20, u, 20, u, 16}, along, first));
        }

        private Vector3f corner(Vector3f at, int number, boolean first) {
            float more = first ? 0 : LAYER;
            float wide = (width() / 2 + more) * PIXEL;
            float high = (2 + more) * PIXEL;
            int n = number & 3;
            return new Vector3f(at)
                    .fma(n == 0 || n == 1 ? wide : -wide, back)
                    .fma(n == 1 || n == 2 ? high : -high, thumb);
        }

        private float width() {
            return slim ? 3 : 4;
        }

        private int left() {
            return side > 0 ? 40 : 32;
        }

        /** Across a side, from its first corner at 0 to the next at 1. */
        private float u(int face, float across) {
            // The sides go around the arm: the back of the hand, the thumb, the palm, the little
            // finger. The left arm's follow each other the other way.
            float width = width();
            if (side > 0) {
                return left()
                        + switch (face) {
                            case 0 -> 4 * across;
                            case 1 -> 4 + width * across;
                            case 2 -> 4 + width + 4 * across;
                            default -> 8 + width + width * across;
                        };
            }
            return left()
                    + switch (face) {
                        case 0 -> 8 + width - 4 * across;
                        case 1 -> 4 + width - width * across;
                        case 2 -> 4 - 4 * across;
                        default -> 8 + 2 * width - width * across;
                    };
        }

        private Quad quad(Vector3f[] corners, float[] uv, Vector3f away, boolean first) {
            Vector3f normal =
                    new Vector3f(corners[2])
                            .sub(corners[0])
                            .cross(new Vector3f(corners[3]).sub(corners[1]));
            if (normal.dot(away) < 0) {
                normal.negate();
                swap(corners, uv);
            }
            for (int i = 0; i < 4; i++) {
                uv[2 * i + 1] += side > 0 ? (first ? 0 : 16) : 32;
                uv[2 * i] += side < 0 && !first ? 16 : 0;
            }
            return new Quad(corners, uv, normal.normalize(), first);
        }

        private static void swap(Vector3f[] corners, float[] uv) {
            Vector3f corner = corners[1];
            corners[1] = corners[3];
            corners[3] = corner;
            for (int i = 2; i < 4; i++) {
                float place = uv[i];
                uv[i] = uv[i + 4];
                uv[i + 4] = place;
            }
        }
    }
}
