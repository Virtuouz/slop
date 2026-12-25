package io.github.virtuouz.slop.combat.impl.pose;

import java.util.ArrayList;
import java.util.List;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The arm in one's own view: from a shoulder out of sight over the elbow to a fist that closes
 * around a weapon's grip. The game's own arm is one box with a flat end, which can't hold anything.
 * Counts in blocks from the eyes: x to the right, y up and z back.
 *
 * @param quads its surface, with places on the player's skin
 * @param forearm where the forearm points
 */
public record OwnArm(List<Quad> quads, Vector3f forearm) {
    // A little smaller than the game would draw it so near, which lets a weapon look its size.
    private static final float PIXEL = 0.88F / 16;
    private static final float UPPER = 6.5F / 16;
    private static final float FOREARM = 8F / 16;
    // From the middle of the grip back to the wrist.
    private static final float WRIST = 2.7F * PIXEL;
    // How far a grip may lie aslant in the fist, so that the wrist needn't bend as much.
    private static final float ASLANT = (float) Math.toRadians(35);
    // The four fingers from the thumb down: how far each reaches out before it closes.
    private static final float[] FINGERS = {-0.15F, 0.15F, 0.05F, -0.3F};

    /**
     * One flat piece.
     *
     * @param corners in the order that shows its front
     * @param uv for every corner the place on the skin, in the skin's pixels
     * @param shade how bright it is, for what lies between the fingers
     * @param skin whether it is skin, or else the second layer around it
     */
    public record Quad(
            Vector3f[] corners, float[] uv, Vector3f normal, float shade, boolean skin) {}

    /**
     * A cross-section of the arm: its middle and the ways to the back of the hand and the thumb.
     */
    private record Ring(Vector3f at, Vector3f back, Vector3f thumb, float half, float v) {}

    /**
     * @param shoulder where the arm begins. It follows a fist that is too far away
     * @param grip where the middle of the fist is to be
     * @param blade where the weapon points
     * @param flat where its flat side faces
     * @param pole where the elbow points
     * @param side 1 for the right arm, -1 for the left
     * @param slim whether the arm is a narrow one
     */
    public static OwnArm of(
            Vector3f shoulder,
            Vector3f grip,
            Vector3f blade,
            Vector3f flat,
            Vector3f pole,
            int side,
            boolean slim) {
        Vector3f root = new Vector3f(shoulder);
        Vector3f along = new Vector3f(blade).normalize();
        Vector3f wrist = new Vector3f(grip);
        Vector3f elbow = new Vector3f();
        Vector3f forearm = new Vector3f();
        Vector3f up = new Vector3f();
        Vector3f out = new Vector3f();
        Vector3f back = new Vector3f();
        // Where the wrist is depends on how the fist is turned, and that on the forearm.
        for (int i = 0; i < 6; i++) {
            elbow(root, wrist, pole, elbow);
            forearm.set(wrist).sub(elbow).normalize();
            fist(along, flat, forearm, up, out);
            back.set(out).cross(up).mul(side);
            wrist.set(grip).fma(-WRIST, out).fma(0.3F * PIXEL, back);
        }
        List<Quad> quads = new ArrayList<>();
        Skin skin = new Skin(side, slim);
        hand(quads, skin, grip, back, up, out);
        List<Ring> rings = rings(root, elbow, wrist, back, out);
        for (int layer = 0; layer < 2; layer++) {
            for (int i = 0; i + 1 < rings.size(); i++) {
                tube(quads, skin, rings.get(i), rings.get(i + 1), layer == 0);
            }
        }
        return new OwnArm(quads, forearm);
    }

    /** Puts the elbow between shoulder and wrist, moving a shoulder that is too far off. */
    private static void elbow(Vector3f root, Vector3f wrist, Vector3f pole, Vector3f elbow) {
        Vector3f way = new Vector3f(wrist).sub(root);
        float most = (UPPER + FOREARM) * 0.985F;
        if (way.length() > most) {
            root.set(wrist).sub(way.normalize(most));
        }
        float far = Math.max(way.length(), 0.05F);
        way.normalize();
        float first = (UPPER * UPPER - FOREARM * FOREARM + far * far) / (2 * far);
        float aside = (float) Math.sqrt(Math.max(0, UPPER * UPPER - first * first));
        elbow.set(root).fma(first, way).fma(aside, square(pole, way));
    }

    /**
     * How the fist is turned: {@code up} from the little finger to the thumb, and {@code out} from
     * the wrist to the knuckles.
     */
    private static void fist(
            Vector3f along, Vector3f flat, Vector3f forearm, Vector3f up, Vector3f out) {
        // Mostly by the weapon, for a forearm may well be in line with it: knuckles forward under a
        // blade that points up, and down over one that points forward.
        Vector3f toward = square(new Vector3f(forearm).mul(0.4F).add(0, -1, -0.35F), along);
        float bent = (float) Math.asin(Math.clamp(forearm.dot(along), -1.0F, 1.0F));
        // Aslant in the hand first, and the rest is for the wrist.
        float slant = Math.clamp(bent * 0.6F, -ASLANT, ASLANT);
        up.set(along).mul((float) Math.cos(slant)).fma(-(float) Math.sin(slant), toward);
        out.set(square(toward, up));
        // The knuckles are in line with the edge as far as the wrist can turn.
        Vector3f edge = square(new Vector3f(along).cross(flat), up);
        if (edge.dot(out) < 0) {
            edge.negate();
        }
        out.lerp(edge, 0.4F * edge.dot(out)).normalize();
    }

    private static Vector3f square(Vector3f v, Vector3f to) {
        Vector3f square = new Vector3f(v).fma(-v.dot(to) / to.lengthSquared(), to);
        if (square.lengthSquared() < 1.0E-6F) {
            square.set(to.y, to.z, to.x).fma(-to.dot(to.y, to.z, to.x) / to.lengthSquared(), to);
        }
        return square.normalize();
    }

    private static List<Ring> rings(
            Vector3f root, Vector3f elbow, Vector3f wrist, Vector3f back, Vector3f out) {
        List<Ring> rings = new ArrayList<>();
        Vector3f upper = new Vector3f(elbow).sub(root).normalize();
        Vector3f fore = new Vector3f(wrist).sub(elbow).normalize();
        Vector3f bent = new Vector3f(upper).add(fore).normalize();
        Vector3f turning = new Vector3f(fore).add(out).normalize();
        // The arm turns with the hand as the wrist bends, and not around itself.
        Quaternionf wristed = new Quaternionf().rotationTo(out, fore);
        Vector3f forearm = wristed.transform(new Vector3f(back));
        Vector3f arm = new Quaternionf().rotationTo(fore, upper).transform(new Vector3f(forearm));
        rings.add(ring(root, upper, arm, 2, 20));
        rings.add(ring(new Vector3f(elbow).fma(-0.09F, upper), upper, arm, 2, 23.5F));
        rings.add(ring(elbow, bent, forearm, 2.05F, 24));
        rings.add(ring(new Vector3f(elbow).fma(0.09F, fore), fore, forearm, 2.05F, 24.5F));
        rings.add(ring(new Vector3f(wrist).fma(-0.08F, fore), fore, forearm, 1.8F, 28));
        rings.add(ring(wrist, turning, back, 1.7F, 29));
        rings.add(ring(new Vector3f(wrist).fma(0.05F, out), out, back, 1.75F, 29.5F));
        return rings;
    }

    private static Ring ring(Vector3f at, Vector3f along, Vector3f back, float half, float v) {
        Vector3f outer = square(back, along);
        return new Ring(new Vector3f(at), outer, new Vector3f(outer).cross(along), half, v);
    }

    private static void tube(List<Quad> quads, Skin skin, Ring from, Ring to, boolean first) {
        float more = first ? 0 : 0.28F;
        for (int face = 0; face < 4; face++) {
            Vector3f[] corners = {
                corner(from, face, skin, more),
                corner(from, face + 1, skin, more),
                corner(to, face + 1, skin, more),
                corner(to, face, skin, more)
            };
            float u = skin.u(face, 0);
            float w = skin.u(face, 1);
            float[] uv = {u, from.v, w, from.v, w, to.v, u, to.v};
            Vector3f away = side(from, face, skin).add(side(to, face, skin));
            quads.add(skin.quad(corners, uv, away, 1, first));
        }
    }

    // The sides go around the arm: the back of the hand, the thumb, the palm, the little finger.
    private static Vector3f side(Ring ring, int face, Skin skin) {
        Vector3f thumb = new Vector3f(ring.thumb).mul(skin.side);
        return switch (face & 3) {
            case 0 -> new Vector3f(ring.back);
            case 1 -> thumb;
            case 2 -> new Vector3f(ring.back).negate();
            default -> thumb.negate();
        };
    }

    private static Vector3f corner(Ring ring, int number, Skin skin, float more) {
        float wide = (ring.half * skin.thick() + more) * PIXEL;
        float high = (ring.half + more) * PIXEL;
        int n = number & 3;
        float x = n == 0 || n == 1 ? wide : -wide;
        float y = n == 1 || n == 2 ? high : -high;
        return new Vector3f(ring.at).fma(x, ring.back).fma(y * skin.side, ring.thumb);
    }

    /** The palm, four fingers and the thumb around a grip. */
    private static void hand(
            List<Quad> quads, Skin skin, Vector3f at, Vector3f back, Vector3f up, Vector3f out) {
        Box box = new Box(quads, skin, at, back, up, out);
        box.add(0.8F, 2.05F, -1.9F, 1.9F, -2.6F, 1.4F, 1);
        box.add(-1.6F, 0.8F, -1.8F, 1.75F, -2.8F, -1.55F, 1);
        for (int i = 0; i < FINGERS.length; i++) {
            float middle = 1.47F - 0.98F * i;
            float reach = 2.4F + FINGERS[i];
            float low = middle - 0.45F;
            float high = middle + 0.45F;
            // Every other finger is a little darker, or they would look like one block.
            float shade = i % 2 == 0 ? 1 : 0.93F;
            box.add(-1.4F, 1.9F, low, high, 1.3F, reach, shade);
            box.add(-2.3F, -1.2F, low, high, -1.1F + FINGERS[i], reach - 0.25F, shade);
        }
        // The thumb goes over the first finger.
        Vector3f base = new Vector3f(at).fma(-0.8F * PIXEL, back).fma(1.6F * PIXEL, up);
        base.fma(-1.5F * PIXEL, out);
        Vector3f tip = new Vector3f(at).fma(-2.6F * PIXEL, back).fma(0.95F * PIXEL, up);
        tip.fma(1.2F * PIXEL, out);
        Vector3f way = new Vector3f(tip).sub(base);
        float half = way.length() / 2 / PIXEL + 0.4F;
        way.normalize();
        Vector3f over = square(up, way);
        Vector3f beside = square(back, way);
        beside.fma(-beside.dot(over), over).normalize();
        Vector3f middle = base.lerp(tip, 0.5F);
        new Box(quads, skin, middle, beside, over, way)
                .add(-0.6F, 0.6F, -0.6F, 0.6F, -half, half, 1.03F);
    }

    /** Boxes in the hand's own directions: to its back, to the thumb and to the knuckles. */
    private record Box(
            List<Quad> quads, Skin skin, Vector3f at, Vector3f back, Vector3f up, Vector3f out) {
        void add(float x0, float x1, float y0, float y1, float z0, float z1, float shade) {
            float[][] ends = {{x0, x1}, {y0, y1}, {z0, z1}};
            for (int axis = 0; axis < 3; axis++) {
                for (int end = 0; end < 2; end++) {
                    Vector3f[] corners = new Vector3f[4];
                    float[] uv = new float[8];
                    for (int i = 0; i < 4; i++) {
                        float[] p = new float[3];
                        p[axis] = ends[axis][end];
                        p[(axis + 1) % 3] = ends[(axis + 1) % 3][i == 1 || i == 2 ? 1 : 0];
                        p[(axis + 2) % 3] = ends[(axis + 2) % 3][i / 2];
                        corners[i] = place(p[0], p[1], p[2]);
                        skin.hand(axis, end == 1, p, uv, 2 * i);
                    }
                    Vector3f away = new Vector3f(axis == 0 ? back : axis == 1 ? up : out);
                    // What faces another finger lies in its shadow.
                    float dark = axis == 1 && y1 - y0 < 1.1F ? 0.72F : 1;
                    quads.add(
                            skin.quad(
                                    corners,
                                    uv,
                                    end == 1 ? away : away.negate(),
                                    shade * dark,
                                    true));
                }
            }
        }

        private Vector3f place(float x, float y, float z) {
            return new Vector3f(at)
                    .fma(x * skin.thick() * PIXEL, back)
                    .fma(y * PIXEL, up)
                    .fma(z * PIXEL, out);
        }
    }

    /** Where an arm's sides are on a player's skin. */
    private record Skin(int side, float width, float left) {
        Skin(int side, boolean slim) {
            this(side, slim ? 3 : 4, side > 0 ? 40 : 32);
        }

        float thick() {
            return width / 4;
        }

        /** Across a side, from its first corner at 0 to the next at 1. */
        float u(int face, float across) {
            // The right arm's sides follow each other as here, the left arm's the other way.
            if (side > 0) {
                return left
                        + switch (face) {
                            case 0 -> 4 * across;
                            case 1 -> 4 + width * across;
                            case 2 -> 4 + width + 4 * across;
                            default -> 8 + width + width * across;
                        };
            }
            return left
                    + switch (face) {
                        case 0 -> 8 + width - 4 * across;
                        case 1 -> 4 + width - width * across;
                        case 2 -> 4 - 4 * across;
                        default -> 8 + 2 * width - width * across;
                    };
        }

        /** The skin's place for a point of the hand on one side of a box. */
        void hand(int axis, boolean far, float[] p, float[] uv, int at) {
            float x = Math.clamp((2 - p[0]) / 4, 0.02F, 0.98F);
            float y = Math.clamp((p[1] + 2) / 4, 0.02F, 0.98F);
            // The hand is the arm's last three pixels.
            float v = Math.clamp(30.3F + p[2] * 0.7F, 29, 31.95F);
            if (axis == 0) {
                uv[at] = u(far ? 0 : 2, far ? y : 1 - y);
            } else if (axis == 1) {
                uv[at] = u(far ? 1 : 3, far ? x : 1 - x);
            } else {
                // The knuckles go on where the back of the hand ends.
                uv[at] = u(0, y);
                v = 31 + 0.9F * x;
            }
            uv[at + 1] = v;
        }

        Quad quad(Vector3f[] corners, float[] uv, Vector3f away, float shade, boolean first) {
            Vector3f normal =
                    new Vector3f(corners[2])
                            .sub(corners[0])
                            .cross(new Vector3f(corners[3]).sub(corners[1]));
            if (normal.dot(away) < 0) {
                normal.negate();
                swap(corners, uv);
            }
            if (normal.lengthSquared() < 1.0E-12F) {
                normal.set(away);
            }
            float[] places = uv.clone();
            for (int i = 0; i < 4; i++) {
                places[2 * i + 1] += side > 0 ? (first ? 0 : 16) : 32;
                places[2 * i] += side < 0 && !first ? 16 : 0;
            }
            return new Quad(corners, places, normal.normalize(), Math.min(1, shade), first);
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
