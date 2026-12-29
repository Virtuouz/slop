package io.github.virtuouz.slop.armor.client.shell;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.FastColor;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The model of one shell in one form: boxes on the parts of the player model, sorted by what is
 * drawn together. The files are written by {@code mods/armor/art/export.mjs}.
 */
final class ShellModel {
    /** What a box hangs on. The order is that of the files. */
    enum Limb {
        HEAD,
        BODY,
        RIGHT_ARM,
        LEFT_ARM,
        RIGHT_LEG,
        LEFT_LEG,
        /** Cloth that hangs from the belt, in front and behind, and swings with the legs. */
        FRONT,
        BACK;

        private static final List<Limb> ALL = List.of(values());
    }

    /** What is drawn of it. */
    enum Layer {
        /** All of it, from near. */
        NEAR,
        /** From far: only what makes the outline. */
        FAR,
        /** What shines by itself, once more on top of the rest. */
        GLOW,
        /** The plates that a trim lies on, with the places of vanilla's trim pictures. */
        TRIM
    }

    /** How many steps a bend has, see {@link Bends}. */
    static final int LEVELS = 5;

    // What a face rides on: one of the levels, or two neighbors, as cloth that bends with the limb.
    private static final int RIDES = LEVELS + LEVELS - 1;

    private static final int PIECES = 4;
    private static final int NUMBERS = 22;
    // One more tells how much later than others an ember breathes, a part of a breath.
    private static final int EMBER = NUMBERS;

    // Of a corner: x, y, z, u, v.
    private static final int CORNER = 5;
    // Of a face: four corners, where it looks, how bright it is at least, and for embers when they
    // breathe, else less than 0.
    private static final int FACE = 4 * CORNER + 5;
    private static final int LATER = FACE - 1;
    // From this light on a face shines as a whole, and not only a line or a link in it.
    private static final int SHINES = 8;

    private static final int HAS_TRIM = 1;
    private static final int HAS_SOFT = 2;
    private static final int HAS_BACK = 4;
    private static final int HAS_OUTLINE = 8;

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

    private final float[][] faces;
    private final float[][][] gems;
    private final boolean pulses;
    private final boolean[] has = new boolean[Layer.values().length * PIECES];

    private ShellModel(float[][] faces, float[][][] gems, boolean pulses) {
        this.faces = faces;
        this.gems = gems;
        this.pulses = pulses;
        int each = faces.length / has.length;
        for (int i = 0; i < faces.length; i++) {
            has[i / each] |= faces[i].length > 0;
        }
    }

    /**
     * @param slim whether it is on slim arms. Only arms have two versions
     * @param back whether it is what a cape or an elytra would hide
     */
    private static int index(
            Layer layer, int piece, Limb limb, boolean slim, boolean back, int ride) {
        int index = layer.ordinal();
        index = index * PIECES + piece;
        index = index * Limb.ALL.size() + limb.ordinal();
        index = index * 2 + (slim ? 1 : 0);
        index = index * 2 + (back ? 1 : 0);
        return index * RIDES + ride;
    }

    static ShellModel read(JsonObject file) {
        JsonArray size = file.getAsJsonArray("texture");
        int count = Layer.values().length * PIECES * Limb.ALL.size() * 2 * 2 * RIDES;
        List<List<float[]>> sorted = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            sorted.add(new ArrayList<>());
        }
        for (var entry : file.getAsJsonArray("boxes")) {
            JsonArray box = entry.getAsJsonArray();
            if (box.size() != NUMBERS && box.size() != NUMBERS + 1) {
                throw new IllegalArgumentException("A box needs " + NUMBERS + " numbers: " + box);
            }
            float[] n = new float[NUMBERS + 1];
            n[EMBER] = -1;
            for (int i = 0; i < box.size(); i++) {
                n[i] = box.get(i).getAsFloat();
            }
            add(n, size.get(0).getAsInt(), size.get(1).getAsInt(), sorted);
        }
        float[][] faces = new float[count][];
        for (int i = 0; i < count; i++) {
            List<float[]> group = sorted.get(i);
            faces[i] = new float[group.size() * FACE];
            for (int j = 0; j < group.size(); j++) {
                System.arraycopy(group.get(j), 0, faces[i], j * FACE, FACE);
            }
        }
        return new ShellModel(
                faces, gems(file), file.has("pulses") && file.get("pulses").getAsBoolean());
    }

    private static float[][][] gems(JsonObject file) {
        if (!file.has("gems")) {
            return new float[0][][];
        }
        float[][][] gems = new Gson().fromJson(file.get("gems"), float[][][].class);
        if (gems.length != PIECES
                || !Stream.of(gems).flatMap(Stream::of).allMatch(place -> place.length == 3)) {
            throw new IllegalArgumentException("Gems need x, y and z for each of four pieces");
        }
        return gems;
    }

    /**
     * Where a gem sits, in the pixels of the part it is on, or null if the model doesn't say.
     *
     * @param place 0 for the first gem, 1 for the second
     */
    float @Nullable [] gem(int piece, int place) {
        return piece < gems.length && place < gems[piece].length ? gems[piece][place] : null;
    }

    private static void add(float[] n, int wide, int high, List<List<float[]>> to) {
        Limb limb = Limb.ALL.get((int) n[0]);
        int level = (int) n[1];
        int piece = (int) n[2];
        int arms = (int) n[3];
        int has = (int) n[4];
        Quaternionf turn =
                new Quaternionf()
                        .rotationZYX(
                                (float) Math.toRadians(n[13]),
                                (float) Math.toRadians(n[12]),
                                (float) Math.toRadians(n[11]));
        for (int side = 0; side < CORNERS.length; side++) {
            if (((int) n[19] & 1 << side) == 0) {
                continue;
            }
            float[] whole = face(n, side, turn, wide, high);
            List<Layer> layers = new ArrayList<>(List.of(Layer.NEAR));
            if ((has & HAS_OUTLINE) != 0) {
                layers.add(Layer.FAR);
            }
            if (((int) n[20] & 1 << side) != 0) {
                layers.add(Layer.GLOW);
            }
            for (Slice slice : slices(whole, limb, level, side, (has & HAS_SOFT) != 0)) {
                for (int slim = 0; slim < 2; slim++) {
                    if (arms != 0 && arms != slim + 1) {
                        continue;
                    }
                    boolean back = (has & HAS_BACK) != 0;
                    float[] face = slice.face;
                    for (Layer layer : layers) {
                        to.get(index(layer, piece, limb, slim == 1, back, slice.ride)).add(face);
                    }
                    if ((has & HAS_TRIM) != 0) {
                        to.get(index(Layer.TRIM, piece, limb, slim == 1, back, slice.ride))
                                .add(TrimMap.lay(face, limb, piece, slim == 1, FACE, CORNER));
                    }
                }
            }
        }
    }

    private record Slice(float[] face, int ride) {}

    /**
     * Cloth lies close on the skin and has to bend as it does, or the skin comes through. So it is
     * cut at every level of the bend, and each cut goes with its own level.
     */
    private static List<Slice> slices(float[] face, Limb limb, int level, int side, boolean soft) {
        Bends bends = Bends.of(limb);
        if (!soft || bends == null) {
            return List.of(new Slice(face, level));
        }
        float top = face[1] * 16;
        float bottom = face[2 * CORNER + 1] * 16;
        if (side >= 4) {
            return List.of(new Slice(face, bends.level(top)));
        }
        List<Slice> slices = new ArrayList<>();
        float from = top;
        for (int i = 0; i <= LEVELS; i++) {
            float to = i == LEVELS ? bottom : Math.min(bottom, bends.height(i));
            if (to <= from) {
                continue;
            }
            float[] slice = face.clone();
            for (int number = 1; number < CORNER; number++) {
                if (number == 2 || number == 3) {
                    continue; // Upright: only the height and its place in the picture change.
                }
                float first = face[number];
                float last = face[2 * CORNER + number];
                float a = first + (last - first) * (from - top) / (bottom - top);
                float b = first + (last - first) * (to - top) / (bottom - top);
                slice[number] = a;
                slice[CORNER + number] = a;
                slice[2 * CORNER + number] = b;
                slice[3 * CORNER + number] = b;
            }
            int above = bends.level(from);
            int below = bends.level(to);
            slices.add(new Slice(slice, above == below ? above : LEVELS + above));
            from = to;
        }
        return slices;
    }

    private static float[] face(float[] n, int side, Quaternionf turn, int wide, int high) {
        float[] face = new float[FACE];
        // Box UV, as the game's own: width, height, depth and the corner of the box's picture.
        float w = n[14];
        float h = n[15];
        float d = n[16];
        float u = n[17] + new float[] {d, 0, d + w, 2 * d + w, d, d + w}[side];
        float v = n[18] + (side < 4 ? d : 0);
        float across = side == 1 || side == 2 ? d : w;
        float down = side < 4 ? h : d;
        for (int i = 0; i < 4; i++) {
            int[] corner = CORNERS[side][i];
            // The files' boxes stand upright and look at us, the game's hang head down.
            Vector3f at =
                    new Vector3f(
                                    (1 - 2 * corner[0]) * n[8],
                                    (1 - 2 * corner[1]) * n[9],
                                    (2 * corner[2] - 1) * n[10])
                            .rotate(turn)
                            .add(n[5], n[6], n[7]);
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
        face[4 * CORNER + 3] = n[21];
        face[LATER] = n[EMBER];
        return face;
    }

    /** Whether what shines grows a little brighter and darker, slowly. */
    boolean pulses() {
        return pulses;
    }

    boolean has(Layer layer, int piece) {
        return has[layer.ordinal() * PIECES + piece];
    }

    /**
     * Draws what is on one limb.
     *
     * @param levels where each level of its bend is
     * @param metal what everything else is tinted with
     * @param color what shines by itself is tinted with
     * @param fromCamera whether the poses start at the camera. Then the faces that look away are
     *     left out, about half of all: the boxes are closed, so nobody sees them
     */
    void draw(
            Layer layer,
            int piece,
            Limb limb,
            boolean slim,
            boolean back,
            PoseStack.Pose[] levels,
            VertexConsumer out,
            int light,
            int metal,
            int color,
            boolean fromCamera) {
        int first = index(layer, piece, limb, slim, back, 0);
        for (int ride = 0; ride < RIDES; ride++) {
            float[] data = faces[first + ride];
            if (data.length > 0) {
                boolean two = ride >= LEVELS;
                draw(
                        data,
                        levels[two ? ride - LEVELS : ride],
                        levels[two ? ride - LEVELS + 1 : ride],
                        out,
                        light,
                        metal,
                        color,
                        fromCamera);
            }
        }
    }

    private static void draw(
            float[] data,
            PoseStack.Pose above,
            PoseStack.Pose below,
            VertexConsumer out,
            int light,
            int metal,
            int color,
            boolean fromCamera) {
        int block = LightTexture.block(light);
        int sky = LightTexture.sky(light);
        // A bent face looks in more than one direction.
        boolean cull = fromCamera && above == below;
        // The upper two corners of each face go with one place, the lower two with the other. This
        // runs thousands of times a frame, so the numbers are read once.
        float[] place = numbers(above);
        float[] other = above == below ? place : numbers(below);
        for (int at = 0; at < data.length; at += FACE) {
            float x = data[at + 4 * CORNER];
            float y = data[at + 4 * CORNER + 1];
            float z = data[at + 4 * CORNER + 2];
            if (cull && looksAway(place, data, at, x, y, z)) {
                continue;
            }
            int own = (int) data[at + 4 * CORNER + 3];
            int lit = own > block ? LightTexture.pack(own, sky) : light;
            float later = data[at + LATER];
            int tint = own < SHINES ? metal : color;
            if (later >= 0) {
                tint = FastColor.ARGB32.multiply(tint, Embers.color(later));
            }
            for (int corner = 0; corner < 4; corner++) {
                float[] m = corner < 2 ? place : other;
                int c = at + corner * CORNER;
                float px = data[c];
                float py = data[c + 1];
                float pz = data[c + 2];
                out.addVertex(
                        m[0] * px + m[1] * py + m[2] * pz + m[3],
                        m[4] * px + m[5] * py + m[6] * pz + m[7],
                        m[8] * px + m[9] * py + m[10] * pz + m[11],
                        tint,
                        data[c + 3],
                        data[c + 4],
                        OverlayTexture.NO_OVERLAY,
                        lit,
                        m[12] * x + m[13] * y + m[14] * z,
                        m[15] * x + m[16] * y + m[17] * z,
                        m[18] * x + m[19] * y + m[20] * z);
            }
        }
    }

    /** Whether the camera, at 0, 0, 0, is behind a face. */
    private static boolean looksAway(float[] m, float[] data, int at, float x, float y, float z) {
        float px = data[at];
        float py = data[at + 1];
        float pz = data[at + 2];
        return (m[12] * x + m[13] * y + m[14] * z) * (m[0] * px + m[1] * py + m[2] * pz + m[3])
                        + (m[15] * x + m[16] * y + m[17] * z)
                                * (m[4] * px + m[5] * py + m[6] * pz + m[7])
                        + (m[18] * x + m[19] * y + m[20] * z)
                                * (m[8] * px + m[9] * py + m[10] * pz + m[11])
                > 0;
    }

    /** Three rows that move a point, then three that turn a direction. */
    private static float[] numbers(PoseStack.Pose pose) {
        Matrix4f p = pose.pose();
        Matrix3f n = pose.normal();
        return new float[] {
            p.m00(), p.m10(), p.m20(), p.m30(), p.m01(), p.m11(), p.m21(), p.m31(), p.m02(),
            p.m12(), p.m22(), p.m32(), n.m00, n.m10, n.m20, n.m01, n.m11, n.m21, n.m02, n.m12,
            n.m22,
        };
    }
}
