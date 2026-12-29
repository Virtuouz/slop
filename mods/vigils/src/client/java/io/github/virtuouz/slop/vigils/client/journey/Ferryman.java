package io.github.virtuouz.slop.vigils.client.journey;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.virtuouz.slop.vigils.SlopVigils;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import org.joml.Vector3f;

/**
 * The one who is only ever seen in black water. His boxes come from {@code art/scripts}, in pixels
 * from the middle of his feet; he looks to where z falls.
 */
final class Ferryman {
    static final ResourceLocation TEXTURE = SlopVigils.id("textures/entity/ferryman.png");

    private static Ferryman one;

    /** The left, upper, front corner of each face as it is painted, then to its right and down. */
    private enum Face {
        NORTH(1, 1, 0, 0, 1, 0, 1, 0, 0, 0, 0, -1),
        EAST(1, 1, 1, 1, 1, 0, 1, 0, 1, 1, 0, 0),
        WEST(0, 1, 0, 0, 1, 1, 0, 0, 0, -1, 0, 0),
        SOUTH(0, 1, 1, 1, 1, 1, 0, 0, 1, 0, 0, 1),
        UP(1, 1, 1, 0, 1, 1, 1, 1, 0, 0, 1, 0),
        DOWN(1, 0, 1, 0, 0, 1, 1, 0, 0, 0, -1, 0);

        private final int[] of;

        Face(int... of) {
            this.of = of;
        }

        /** The corner at one end of its width and height, each 0 or 1. */
        int at(int axis, int across, int down) {
            return of[axis] + across * (of[3 + axis] - of[axis]) + down * (of[6 + axis] - of[axis]);
        }

        int out(int axis) {
            return of[9 + axis];
        }
    }

    /** Turned by the first nine numbers and moved by the last three. */
    private record Box(
            float[] turn, float[] off, float[] from, int[] size, int[] uv, boolean glows) {
        int wide(Face face) {
            return face == Face.EAST || face == Face.WEST ? size[2] : size[0];
        }

        int high(Face face) {
            return face == Face.UP || face == Face.DOWN ? size[2] : size[1];
        }

        int u(Face face) {
            return uv[0]
                    + switch (face) {
                        case EAST -> 0;
                        case NORTH, UP -> size[2];
                        case WEST, DOWN -> size[2] + size[0];
                        case SOUTH -> 2 * size[2] + size[0];
                    };
        }

        int v(Face face) {
            return uv[1] + (face == Face.UP || face == Face.DOWN ? 0 : size[2]);
        }

        Vector3f place(float x, float y, float z) {
            return turn(x, y, z).add(off[0], off[1], off[2]);
        }

        Vector3f turn(float x, float y, float z) {
            return new Vector3f(
                    turn[0] * x + turn[1] * y + turn[2] * z,
                    turn[3] * x + turn[4] * y + turn[5] * z,
                    turn[6] * x + turn[7] * y + turn[8] * z);
        }
    }

    /** How a corner is lit: where it is and which way it faces, 0xAARRGGBB. */
    interface Light {
        int at(Vector3f place, Vector3f out, boolean glows);
    }

    private final List<Box> boxes = new ArrayList<>();
    private final int width;
    private final int height;
    private final int[] paint;
    private final float[] low = {1000, 1000, 1000};
    private final float[] top = {-1000, -1000, -1000};

    static Ferryman get() {
        if (one == null) {
            one = new Ferryman();
        }
        return one;
    }

    private Ferryman() {
        JsonObject all;
        try (InputStream in = open("vigil/ferryman.json");
                InputStream picture = open("textures/entity/ferryman.png");
                NativeImage image = NativeImage.read(picture)) {
            all =
                    JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8))
                            .getAsJsonObject();
            width = image.getWidth();
            height = image.getHeight();
            paint = image.getPixelsRGBA();
        } catch (IOException e) {
            throw new IllegalStateException("Could not read the ferryman", e);
        }
        for (var entry : all.getAsJsonArray("boxes")) {
            JsonObject box = entry.getAsJsonObject();
            float[] at = numbers(box.getAsJsonArray("at"));
            boxes.add(
                    new Box(
                            new float[] {
                                at[0], at[1], at[2], at[4], at[5], at[6], at[8], at[9], at[10]
                            },
                            new float[] {at[3], at[7], at[11]},
                            numbers(box.getAsJsonArray("from")),
                            whole(box.getAsJsonArray("size")),
                            whole(box.getAsJsonArray("uv")),
                            box.has("glows")));
        }
        for (Box box : boxes) {
            for (int i = 0; i < 8; i++) {
                Vector3f corner =
                        box.place(
                                box.from[0] + (i & 1) * box.size[0],
                                box.from[1] + (i >> 1 & 1) * box.size[1],
                                box.from[2] + (i >> 2) * box.size[2]);
                for (int axis = 0; axis < 3; axis++) {
                    low[axis] = Math.min(low[axis], corner.get(axis));
                    top[axis] = Math.max(top[axis], corner.get(axis));
                }
            }
        }
    }

    private static InputStream open(String file) {
        InputStream in = Ferryman.class.getResourceAsStream("/assets/slop_vigils/" + file);
        if (in == null) {
            throw new IllegalStateException("The mod is broken: " + file + " is missing");
        }
        return in;
    }

    private static float[] numbers(JsonArray from) {
        float[] all = new float[from.size()];
        for (int i = 0; i < all.length; i++) {
            all[i] = from.get(i).getAsFloat();
        }
        return all;
    }

    private static int[] whole(JsonArray from) {
        int[] all = new int[from.size()];
        for (int i = 0; i < all.length; i++) {
            all[i] = from.get(i).getAsInt();
        }
        return all;
    }

    /** Draws all of him, in his own pixels. */
    void draw(VertexConsumer out, Light light) {
        for (Box box : boxes) {
            for (Face face : Face.values()) {
                Vector3f way = box.turn(face.out(0), face.out(1), face.out(2));
                float u = box.u(face);
                float v = box.v(face);
                for (int i = 0; i < 4; i++) {
                    int across = i >> 1;
                    int down = i == 1 || i == 2 ? 1 : 0;
                    Vector3f at =
                            box.place(
                                    box.from[0] + face.at(0, across, down) * box.size[0],
                                    box.from[1] + face.at(1, across, down) * box.size[1],
                                    box.from[2] + face.at(2, across, down) * box.size[2]);
                    out.addVertex(at.x, at.y, at.z)
                            .setUv(
                                    (u + across * box.wide(face)) / width,
                                    (v + down * box.high(face)) / height)
                            .setColor(light.at(at, way, box.glows));
                }
            }
        }
    }

    /**
     * What a look meets first, in his own pixels: 0xRRGGBB, with 1 above it if it shines by itself,
     * or -1 for nothing.
     */
    int look(float x, float y, float z, float dx, float dy, float dz) {
        if (!passes(low, top, x, y, z, dx, dy, dz)) {
            return -1;
        }
        float best = Float.MAX_VALUE;
        int color = -1;
        for (Box box : boxes) {
            float[] t = box.turn;
            float ox = x - box.off[0];
            float oy = y - box.off[1];
            float oz = z - box.off[2];
            float near = 0;
            float far = best;
            int side = -1;
            boolean over = false;
            for (int axis = 0; axis < 3; axis++) {
                float at = t[axis] * ox + t[3 + axis] * oy + t[6 + axis] * oz - box.from[axis];
                float by = t[axis] * dx + t[3 + axis] * dy + t[6 + axis] * dz;
                if (Math.abs(by) < 1e-5F) {
                    by = 1e-5F;
                }
                float in = (by > 0 ? -at : box.size[axis] - at) / by;
                float leaves = (by > 0 ? box.size[axis] - at : -at) / by;
                if (in > near) {
                    near = in;
                    side = axis;
                    over = by < 0;
                }
                far = Math.min(far, leaves);
            }
            if (side < 0 || near >= far) {
                continue;
            }
            best = near;
            color = paint(box, side, over, x + dx * near, y + dy * near, z + dz * near);
        }
        return color;
    }

    private static boolean passes(
            float[] low, float[] top, float x, float y, float z, float dx, float dy, float dz) {
        float near = 0;
        float far = Float.MAX_VALUE;
        for (int axis = 0; axis < 3; axis++) {
            float at = axis == 0 ? x : axis == 1 ? y : z;
            float by = axis == 0 ? dx : axis == 1 ? dy : dz;
            by = Math.abs(by) < 1e-5F ? 1e-5F : by;
            float a = (low[axis] - at) / by;
            float b = (top[axis] - at) / by;
            near = Math.max(near, Math.min(a, b));
            far = Math.min(far, Math.max(a, b));
        }
        return near < far;
    }

    private int paint(Box box, int axis, boolean over, float x, float y, float z) {
        Face face =
                axis == 0
                        ? over ? Face.EAST : Face.WEST
                        : axis == 1 ? over ? Face.UP : Face.DOWN : over ? Face.SOUTH : Face.NORTH;
        float[] t = box.turn;
        float[] in = new float[3];
        for (int i = 0; i < 3; i++) {
            in[i] =
                    (t[i] * (x - box.off[0])
                                    + t[3 + i] * (y - box.off[1])
                                    + t[6 + i] * (z - box.off[2])
                                    - box.from[i])
                            / box.size[i];
        }
        float across = 0;
        float down = 0;
        for (int i = 0; i < 3; i++) {
            int begin = face.at(i, 0, 0);
            if (face.at(i, 1, 0) != begin) {
                across = Math.abs(in[i] - begin);
            }
            if (face.at(i, 0, 1) != begin) {
                down = Math.abs(in[i] - begin);
            }
        }
        int u = box.u(face) + Math.clamp((int) (across * box.wide(face)), 0, box.wide(face) - 1);
        int v = box.v(face) + Math.clamp((int) (down * box.high(face)), 0, box.high(face) - 1);
        int abgr = paint[v * width + u];
        return (box.glows ? 1 << 24 : 0) | (abgr & 255) << 16 | abgr & 0xFF00 | abgr >> 16 & 255;
    }
}
