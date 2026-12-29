package io.github.virtuouz.slop.occupations.client.body;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.LightTexture;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * A body, or what an occupation carries: boxes on the limbs. Some are only there with or without a
 * piece of armor, and some lie further out over a deeper one. The files are written by {@code
 * mods/occupations/art/export.mjs}.
 */
final class BoxModel {
    /** Where each limb is, for every level of its bend. */
    @FunctionalInterface
    interface Places {
        PoseStack.Pose[] of(Limb limb);
    }

    // What a face rides on: one of the levels, or two neighbors, as skin that bends with the limb.
    private static final int RIDES = Limb.LEVELS + Limb.LEVELS - 1;

    private static final int NUMBERS = 19;
    // Three depths, each with how much it moves and how much it widens a box.
    private static final int DEPTHS = 3;
    private static final int MOVED = NUMBERS + 2 * DEPTHS;

    // Of a corner: x, y, z, u, v. Of a face: four corners, where it looks and its own light.
    private static final int CORNER = 5;
    private static final int FACE = 4 * CORNER + 4;

    /** How many combinations of armor one model remembers. They are all small. */
    private static final int KEEP = 128;

    // Seen from outside: top left, top right, bottom right, bottom left. As FACES in lib.mjs.
    private static final int[][][] CORNERS = {
        {{1, 1, 0}, {0, 1, 0}, {0, 0, 0}, {1, 0, 0}}, // front
        {{1, 1, 1}, {1, 1, 0}, {1, 0, 0}, {1, 0, 1}}, // right
        {{0, 1, 0}, {0, 1, 1}, {0, 0, 1}, {0, 0, 0}}, // left
        {{0, 1, 1}, {1, 1, 1}, {1, 0, 1}, {0, 0, 1}}, // back
        {{1, 1, 1}, {0, 1, 1}, {0, 1, 0}, {1, 1, 0}}, // top
        {{1, 0, 1}, {0, 0, 1}, {0, 0, 0}, {1, 0, 0}}, // bottom
    };
    private static final int[][] LOOKS = {
        {0, 0, -1}, {-1, 0, 0}, {1, 0, 0}, {0, 0, 1}, {0, -1, 0}, {0, 1, 0},
    };

    /**
     * @param when for each combination of {@link Fit#worn} a bit that says whether it is there
     */
    private record Box(long when, float[] n) {}

    private final List<Box> boxes;
    private final float[] rest;
    private final int wide;
    private final int high;
    private final int hides;
    private final Map<Fit, float[][]> made = new HashMap<>();

    private BoxModel(List<Box> boxes, float[] rest, int wide, int high, int hides) {
        this.boxes = boxes;
        this.rest = rest;
        this.wide = wide;
        this.high = high;
        this.hides = hides;
    }

    static BoxModel read(JsonObject file) {
        JsonArray size = file.getAsJsonArray("texture");
        JsonArray depths = file.getAsJsonArray("rest");
        float[] rest = new float[DEPTHS];
        for (int i = 0; i < DEPTHS; i++) {
            rest[i] = depths.get(i).getAsFloat();
        }
        int hides = 0;
        if (file.has("hides")) {
            for (var limb : file.getAsJsonArray("hides")) {
                hides |= 1 << limb.getAsInt();
            }
        }
        List<Box> boxes = new ArrayList<>();
        for (var entry : file.getAsJsonArray("boxes")) {
            JsonArray box = entry.getAsJsonArray();
            if (box.size() != NUMBERS && box.size() != MOVED) {
                throw new IllegalArgumentException("A box needs " + NUMBERS + " numbers: " + box);
            }
            float[] n = new float[MOVED];
            for (int i = 0; i < box.size(); i++) {
                n[i] = i == 2 ? 0 : box.get(i).getAsFloat();
            }
            if (n[0] < 0 || n[0] >= Limb.ALL.size() || n[1] >= Limb.LEVELS) {
                throw new IllegalArgumentException("No such limb or level: " + box);
            }
            boxes.add(new Box(Long.parseUnsignedLong(box.get(2).getAsString(), 16), n));
        }
        return new BoxModel(
                List.copyOf(boxes), rest, size.get(0).getAsInt(), size.get(1).getAsInt(), hides);
    }

    /** Which limbs of the body it takes away, a bit for each. */
    int hides() {
        return hides;
    }

    /** All faces, sorted by limb and by what they ride on. */
    float[][] faces(Fit fit) {
        float[][] faces = made.get(fit);
        if (faces == null) {
            if (made.size() >= KEEP) {
                made.clear();
            }
            faces = make(fit);
            made.put(fit, faces);
        }
        return faces;
    }

    private float[][] make(Fit fit) {
        List<List<float[]>> sorted = new ArrayList<>();
        for (int i = 0; i < Limb.ALL.size() * RIDES; i++) {
            sorted.add(new ArrayList<>());
        }
        float[] deeper = {fit.snout() - rest[0], fit.back() - rest[1], fit.front() - rest[2]};
        for (Box box : boxes) {
            if ((box.when >>> fit.worn() & 1) == 0) {
                continue;
            }
            float[] n = box.n.clone();
            for (int i = 0; i < DEPTHS; i++) {
                n[5] += deeper[i] * n[NUMBERS + 2 * i];
                n[8] += deeper[i] * n[NUMBERS + 2 * i + 1];
            }
            add(n, sorted);
        }
        float[][] faces = new float[sorted.size()][];
        for (int i = 0; i < faces.length; i++) {
            List<float[]> group = sorted.get(i);
            faces[i] = new float[group.size() * FACE];
            for (int j = 0; j < group.size(); j++) {
                System.arraycopy(group.get(j), 0, faces[i], j * FACE, FACE);
            }
        }
        return faces;
    }

    private void add(float[] n, List<List<float[]>> to) {
        Limb limb = Limb.ALL.get((int) n[0]);
        Quaternionf turn =
                new Quaternionf()
                        .rotationZYX(
                                (float) Math.toRadians(n[11]),
                                (float) Math.toRadians(n[10]),
                                (float) Math.toRadians(n[9]));
        for (int side = 0; side < CORNERS.length; side++) {
            if (((int) n[17] & 1 << side) == 0) {
                continue;
            }
            float[] face = face(n, side, turn);
            int first = limb.ordinal() * RIDES;
            if (n[1] >= 0) {
                to.get(first + (int) n[1]).add(face);
            } else {
                slice(face, limb, side, first, to);
            }
        }
    }

    /** Skin is cut at every level of the bend, as the lining of armor is, and bends like it. */
    private static void slice(
            float[] face, Limb limb, int side, int first, List<List<float[]>> to) {
        float top = face[1] * 16;
        float bottom = face[2 * CORNER + 1] * 16;
        if (side >= 4) {
            to.get(first + limb.level(top)).add(face);
            return;
        }
        float from = top;
        for (int i = 0; i <= Limb.LEVELS; i++) {
            float until = i == Limb.LEVELS ? bottom : Math.min(bottom, limb.height(i));
            if (until <= from) {
                continue;
            }
            float[] slice = face.clone();
            // Upright: only the height and its place in the picture change.
            for (int number : new int[] {1, 4}) {
                float a = face[number];
                float b = face[2 * CORNER + number];
                float upper = a + (b - a) * (from - top) / (bottom - top);
                float lower = a + (b - a) * (until - top) / (bottom - top);
                slice[number] = upper;
                slice[CORNER + number] = upper;
                slice[2 * CORNER + number] = lower;
                slice[3 * CORNER + number] = lower;
            }
            int above = limb.level(from);
            int below = limb.level(until);
            to.get(first + (above == below ? above : Limb.LEVELS + above)).add(slice);
            from = until;
        }
    }

    private float[] face(float[] n, int side, Quaternionf turn) {
        float[] face = new float[FACE];
        // Box UV, as the game's own: width, height, depth and the corner of the box's picture.
        float w = n[12];
        float h = n[13];
        float d = n[14];
        float u = n[15] + new float[] {d, 0, d + w, 2 * d + w, d, d + w}[side];
        float v = n[16] + (side < 4 ? d : 0);
        float across = side == 1 || side == 2 ? d : w;
        float down = side < 4 ? h : d;
        for (int i = 0; i < 4; i++) {
            int[] corner = CORNERS[side][i];
            // The files' boxes stand upright and look at us, the game's hang head down.
            Vector3f at =
                    new Vector3f(
                                    (1 - 2 * corner[0]) * n[6],
                                    (1 - 2 * corner[1]) * n[7],
                                    (2 * corner[2] - 1) * n[8])
                            .rotate(turn)
                            .add(n[3], n[4], n[5]);
            face[i * CORNER] = at.x / 16;
            face[i * CORNER + 1] = at.y / 16;
            face[i * CORNER + 2] = at.z / 16;
            face[i * CORNER + 3] = (u + (i == 1 || i == 2 ? across : 0)) / wide;
            face[i * CORNER + 4] = (v + (i >= 2 ? down : 0)) / high;
        }
        int[] looks = LOOKS[side];
        Vector3f normal = new Vector3f(looks[0], looks[1], looks[2]).rotate(turn);
        face[4 * CORNER] = normal.x;
        face[4 * CORNER + 1] = normal.y;
        face[4 * CORNER + 2] = normal.z;
        face[4 * CORNER + 3] = n[18];
        return face;
    }

    /**
     * @param hidden limbs that aren't drawn, a bit for each
     */
    void draw(
            Fit fit,
            int hidden,
            Places places,
            VertexConsumer out,
            int light,
            int overlay,
            int color) {
        float[][] faces = faces(fit);
        for (Limb limb : Limb.ALL) {
            if ((hidden & 1 << limb.ordinal()) != 0) {
                continue;
            }
            PoseStack.Pose[] levels = null;
            for (int ride = 0; ride < RIDES; ride++) {
                float[] data = faces[limb.ordinal() * RIDES + ride];
                if (data.length == 0) {
                    continue;
                }
                if (levels == null) {
                    levels = places.of(limb);
                }
                boolean two = ride >= Limb.LEVELS;
                PoseStack.Pose above = levels[two ? ride - Limb.LEVELS : ride];
                PoseStack.Pose below = levels[two ? ride - Limb.LEVELS + 1 : ride];
                draw(data, above, below, out, light, overlay, color);
            }
        }
    }

    private static void draw(
            float[] data,
            PoseStack.Pose above,
            PoseStack.Pose below,
            VertexConsumer out,
            int light,
            int overlay,
            int color) {
        int block = LightTexture.block(light);
        int sky = LightTexture.sky(light);
        Matrix3f turn = above.normal();
        Vector3f normal = new Vector3f();
        Vector3f at = new Vector3f();
        for (int face = 0; face < data.length; face += FACE) {
            int looks = face + 4 * CORNER;
            normal.set(data[looks], data[looks + 1], data[looks + 2]).mul(turn);
            int own = (int) data[looks + 3];
            int lit = own > block ? LightTexture.pack(own, sky) : light;
            for (int corner = 0; corner < 4; corner++) {
                // The upper two corners go with one level, the lower two with the next.
                Matrix4f place = (corner < 2 ? above : below).pose();
                int c = face + corner * CORNER;
                place.transformPosition(data[c], data[c + 1], data[c + 2], at);
                out.addVertex(
                        at.x,
                        at.y,
                        at.z,
                        color,
                        data[c + 3],
                        data[c + 4],
                        overlay,
                        lit,
                        normal.x,
                        normal.y,
                        normal.z);
            }
        }
    }
}
