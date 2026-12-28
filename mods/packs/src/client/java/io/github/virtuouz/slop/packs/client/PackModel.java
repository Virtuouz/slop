package io.github.virtuouz.slop.packs.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * One pack: boxes in the space of the player's body, in blocks. The files are written by {@code
 * mods/packs/art/scripts/export.mjs}.
 */
final class PackModel {
    /** What is between the back and the pack. It decides about the straps. */
    enum Fit {
        PLAIN,
        ARMOR,
        WINGS
    }

    // Of a box: three rows of a matrix, two corners, whole sizes, its place in the picture, which
    // sides are drawn, and whether it is one of the large ones.
    private static final int NUMBERS = 25;

    // Of a corner: x, y, z, u, v. Of a face: four of them and where it looks.
    private static final int CORNER = 5;
    private static final int FACE = 4 * CORNER + 3;

    // As FACES in kit.mjs: the first corner, the one along the picture's width, the one along its
    // height.
    private static final int[][][] CORNERS = {
        {{1, 1, 0}, {0, 1, 0}, {1, 0, 0}}, // north
        {{1, 1, 1}, {1, 1, 0}, {1, 0, 1}}, // east
        {{0, 1, 0}, {0, 1, 1}, {0, 0, 0}}, // west
        {{0, 1, 1}, {1, 1, 1}, {0, 0, 1}}, // south
        {{1, 1, 1}, {0, 1, 1}, {1, 1, 0}}, // up
        {{1, 0, 1}, {0, 0, 1}, {1, 0, 0}}, // down
    };
    private static final int[][] LOOKS = {
        {0, 0, -1}, {1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 1, 0}, {0, -1, 0},
    };

    /**
     * Boxes that move together.
     *
     * @param pivot what they swing around
     * @param sway how far they swing forward and back, and sideways
     */
    record Group(Vector3f pivot, float[] sway, float[] faces, float[] large) {}

    private final Map<Fit, Group> straps = new EnumMap<>(Fit.class);
    private final Map<Fit, Float> back = new EnumMap<>(Fit.class);
    private final List<Group> pack = new ArrayList<>();
    private final Vector3f hold;
    private final Vector3f middle;
    private final float size;
    private final float low;
    private final float near;

    PackModel(JsonObject file) {
        float[] picture = numbers(file.get("texture"));
        JsonObject backs = file.getAsJsonObject("back");
        for (Fit fit : Fit.values()) {
            back.put(fit, backs.get(name(fit)).getAsFloat() / 16);
        }
        for (JsonElement element : file.getAsJsonArray("groups")) {
            JsonObject json = element.getAsJsonObject();
            String name = json.get("name").getAsString();
            List<float[]> all = new ArrayList<>();
            List<float[]> large = new ArrayList<>();
            for (JsonElement box : json.getAsJsonArray("boxes")) {
                add(numbers(box), picture, all, large);
            }
            boolean moves = json.has("sway");
            float[] pivot = moves ? numbers(json.get("pivot")) : new float[3];
            Group group =
                    new Group(
                            place(pivot[0], pivot[1], pivot[2]),
                            moves ? numbers(json.get("sway")) : new float[2],
                            join(all),
                            join(large));
            switch (name) {
                case "body" -> straps.put(Fit.PLAIN, group);
                case "body_armor" -> straps.put(Fit.ARMOR, group);
                case "body_wings" -> straps.put(Fit.WINGS, group);
                default -> pack.add(group);
            }
        }
        float[] at = numbers(file.get("hold"));
        hold = place(at[0], at[1], 0).add(0, 0, back(Fit.PLAIN));
        float[] box = numbers(file.get("box"));
        middle = place((box[0] + box[3]) / 2, (box[1] + box[4]) / 2, (box[2] + box[5]) / 2);
        size = Math.max(box[3] - box[0], box[4] - box[1]) / 16;
        low = box[1];
        near = file.get("near").getAsFloat();
    }

    private static String name(Fit fit) {
        return fit.name().toLowerCase(Locale.ROOT);
    }

    private static float[] numbers(JsonElement json) {
        JsonArray array = json.getAsJsonArray();
        float[] numbers = new float[array.size()];
        for (int i = 0; i < numbers.length; i++) {
            numbers[i] = array.get(i).getAsFloat();
        }
        return numbers;
    }

    /** The files' people stand on 0 and look at us, the game's hang from the neck head down. */
    private static Vector3f place(float x, float y, float z) {
        return new Vector3f(-x / 16, (24 - y) / 16, z / 16);
    }

    private static void add(float[] n, float[] picture, List<float[]> all, List<float[]> large) {
        if (n.length != NUMBERS) {
            throw new IllegalArgumentException("A box needs " + NUMBERS + " numbers");
        }
        float w = n[18];
        float h = n[19];
        float d = n[20];
        float[][] places = {
            {d, d, w, h},
            {0, d, d, h},
            {d + w, d, d, h},
            {2 * d + w, d, w, h},
            {d, 0, w, d},
            {d + w, 0, w, d},
        };
        for (int side = 0; side < 6; side++) {
            if (((int) n[23] & 1 << side) == 0) {
                continue;
            }
            Vector3f first = corner(n, CORNERS[side][0]);
            Vector3f across = corner(n, CORNERS[side][1]);
            Vector3f down = corner(n, CORNERS[side][2]);
            Vector3f last = new Vector3f(across).add(down).sub(first);
            float u = (n[21] + places[side][0]) / picture[0];
            float v = (n[22] + places[side][1]) / picture[1];
            float u2 = u + places[side][2] / picture[0];
            float v2 = v + places[side][3] / picture[1];
            int[] looks = LOOKS[side];
            float x = n[0] * looks[0] + n[1] * looks[1] + n[2] * looks[2];
            float y = n[4] * looks[0] + n[5] * looks[1] + n[6] * looks[2];
            float z = n[8] * looks[0] + n[9] * looks[1] + n[10] * looks[2];
            float[] face = {
                first.x, first.y, first.z, u, v, across.x, across.y, across.z, u2, v, last.x,
                last.y, last.z, u2, v2, down.x, down.y, down.z, u, v2, -x, -y, z,
            };
            all.add(face);
            if (n[24] != 0) {
                large.add(face);
            }
        }
    }

    private static Vector3f corner(float[] n, int[] corner) {
        float x = n[12 + 3 * corner[0]];
        float y = n[13 + 3 * corner[1]];
        float z = n[14 + 3 * corner[2]];
        return place(
                n[0] * x + n[1] * y + n[2] * z + n[3],
                n[4] * x + n[5] * y + n[6] * z + n[7],
                n[8] * x + n[9] * y + n[10] * z + n[11]);
    }

    private static float[] join(List<float[]> faces) {
        float[] joined = new float[faces.size() * FACE];
        for (int i = 0; i < faces.size(); i++) {
            System.arraycopy(faces.get(i), 0, joined, i * FACE, FACE);
        }
        return joined;
    }

    Group straps(Fit fit) {
        return straps.get(fit);
    }

    List<Group> pack() {
        return pack;
    }

    /** How far behind the middle of the body the pack begins. */
    float back(Fit fit) {
        return back.get(fit);
    }

    /** Where a small one is fastened. */
    Vector3f hold() {
        return hold;
    }

    /** The middle of the pack without its straps, and its longer side, for the item. */
    Vector3f middle() {
        return middle;
    }

    float size() {
        return size;
    }

    /** Its lowest point above the feet, in pixels. */
    float low() {
        return low;
    }

    /** How near it comes to the back of the head, in pixels, or 0 if it doesn't reach up there. */
    float near() {
        return near;
    }

    /**
     * @param fromCamera whether the pose starts at the camera. Then the faces that look away are
     *     left out, about half of them
     */
    static void draw(
            Group group,
            boolean near,
            PoseStack.Pose pose,
            VertexConsumer out,
            int light,
            boolean fromCamera) {
        Matrix4f p = pose.pose();
        Matrix3f n = pose.normal();
        float[] data = near ? group.faces : group.large;
        for (int at = 0; at < data.length; at += FACE) {
            float lx = data[at + 4 * CORNER];
            float ly = data[at + 4 * CORNER + 1];
            float lz = data[at + 4 * CORNER + 2];
            float nx = n.m00 * lx + n.m10 * ly + n.m20 * lz;
            float ny = n.m01 * lx + n.m11 * ly + n.m21 * lz;
            float nz = n.m02 * lx + n.m12 * ly + n.m22 * lz;
            for (int i = 0; i < 4; i++) {
                int c = at + i * CORNER;
                float cx = data[c];
                float cy = data[c + 1];
                float cz = data[c + 2];
                float x = p.m00() * cx + p.m10() * cy + p.m20() * cz + p.m30();
                float y = p.m01() * cx + p.m11() * cy + p.m21() * cz + p.m31();
                float z = p.m02() * cx + p.m12() * cy + p.m22() * cz + p.m32();
                if (i == 0 && fromCamera && x * nx + y * ny + z * nz > 0) {
                    break;
                }
                out.addVertex(
                        x,
                        y,
                        z,
                        -1,
                        data[c + 3],
                        data[c + 4],
                        OverlayTexture.NO_OVERLAY,
                        light,
                        nx,
                        ny,
                        nz);
            }
        }
    }
}
