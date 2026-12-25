package io.github.virtuouz.slop.armor.client.gem;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Ready corners around the middle of a gem, so that drawing is one matrix for all of them. Bones of
 * a model would cost a matrix each.
 */
final class GemMesh {
    // Position, normal, texture.
    private static final int NUMBERS = 8;

    private final float[] corners;
    // One for each four corners: how bright this side of the stone is.
    private final float[] shades;

    private GemMesh(float[] corners, float[] shades) {
        this.corners = corners;
        this.shades = shades;
    }

    /**
     * @param color without alpha
     * @param facing leave out the sides that face away from 0, 0, 0, which is the camera in the
     *     world. That is about half of them
     */
    void draw(PoseStack.Pose pose, VertexConsumer buffer, int light, int color, boolean facing) {
        Matrix4f place = pose.pose();
        Vector3f at = new Vector3f();
        Vector3f normal = new Vector3f();
        for (int quad = 0; quad < shades.length; quad++) {
            int from = quad * 4 * NUMBERS;
            pose.transformNormal(corners[from + 3], corners[from + 4], corners[from + 5], normal);
            if (facing) {
                place.transformPosition(corners[from], corners[from + 1], corners[from + 2], at);
                if (at.dot(normal) >= 0) {
                    continue;
                }
            }
            int shaded = shade(color, shades[quad]);
            for (int i = from; i < from + 4 * NUMBERS; i += NUMBERS) {
                place.transformPosition(corners[i], corners[i + 1], corners[i + 2], at);
                buffer.addVertex(
                        at.x,
                        at.y,
                        at.z,
                        shaded,
                        corners[i + 6],
                        corners[i + 7],
                        OverlayTexture.NO_OVERLAY,
                        light,
                        normal.x,
                        normal.y,
                        normal.z);
            }
        }
    }

    /** Darker below 1. Above, it nears white, as a cut stone does where it catches the light. */
    static int shade(int color, float by) {
        int shaded = 0xFF;
        for (int shift = 16; shift >= 0; shift -= 8) {
            float part = color >> shift & 0xFF;
            part = by <= 1 ? part * by : part + (255 - part) * (by - 1);
            shaded = shaded << 8 | Math.clamp(Math.round(part), 0, 255);
        }
        return shaded;
    }

    /**
     * Collects sides. It works on the surface of the armor: x to the wearer's left, y down, z out
     * of the armor, in pixels of the model.
     */
    static final class Builder {
        private static final float TEXTURE = 64;
        // Twice as fine as the armor's own.
        private static final float PIXELS = 2;

        private final List<float[]> sides = new ArrayList<>();
        private final List<Float> shades = new ArrayList<>();
        private int boxes;
        private boolean simple;

        /** Limbs get fewer bends. */
        Builder simple() {
            simple = true;
            return this;
        }

        /** A side with its corners around it, and the texture's corners in pixels. */
        Builder side(Vector3f[] at, float[] texture, float shade) {
            Vector3f normal =
                    new Vector3f(at[1])
                            .sub(at[0])
                            .cross(new Vector3f(at[2]).sub(at[0]))
                            .normalize();
            float[] side = new float[4 * NUMBERS];
            for (int i = 0; i < 4; i++) {
                int from = i * NUMBERS;
                side[from] = at[i].x / 16;
                side[from + 1] = at[i].y / 16;
                // The front of a body part is its negative z.
                side[from + 2] = -at[i].z / 16;
                side[from + 3] = normal.x;
                side[from + 4] = normal.y;
                side[from + 5] = -normal.z;
                side[from + 6] = texture[i * 2] / TEXTURE;
                side[from + 7] = texture[i * 2 + 1] / TEXTURE;
            }
            sides.add(side);
            shades.add(shade);
            return this;
        }

        /** A bar from one point to another, as wide as thick. */
        Builder bar(Stuff stuff, Vector3f from, Vector3f to, float width) {
            return bar(stuff, from, to, width, width);
        }

        /**
         * @param thick how far it reaches out of the armor
         */
        Builder bar(Stuff stuff, Vector3f from, Vector3f to, float width, float thick) {
            return bar(stuff, from, to, width, thick, true);
        }

        /**
         * @param closed whether it has ends; those inside a limb are never seen
         */
        private Builder bar(
                Stuff stuff, Vector3f from, Vector3f to, float width, float thick, boolean closed) {
            Vector3f along = new Vector3f(to).sub(from);
            float length = along.length();
            along.normalize();
            Vector3f across = new Vector3f(along).cross(0, 0, 1);
            if (across.lengthSquared() < 0.01F) {
                across.set(1, 0, 0);
            }
            across.normalize();
            Vector3f out = new Vector3f(across).cross(along).normalize();
            across.mul(width / 2);
            out.mul(thick / 2);
            Vector3f[] corners = new Vector3f[8];
            for (int i = 0; i < 8; i++) {
                corners[i] =
                        new Vector3f((i & 4) == 0 ? from : to)
                                .fma((i & 1) == 0 ? -1 : 1, across)
                                .fma((i & 2) == 0 ? -1 : 1, out);
            }
            int box = boxes++;
            face(stuff, box, corners, 2, 3, 7, 6, width, length);
            face(stuff, box, corners, 1, 0, 4, 5, width, length);
            face(stuff, box, corners, 3, 1, 5, 7, thick, length);
            face(stuff, box, corners, 0, 2, 6, 4, thick, length);
            if (closed) {
                face(stuff, box, corners, 0, 1, 3, 2, width, thick);
                face(stuff, box, corners, 6, 7, 5, 4, width, thick);
            }
            return this;
        }

        /** Bars through all points, each as thick as its number says: a claw, a horn, a rib. */
        Builder limb(Stuff stuff, float[] widths, Vector3f... points) {
            int last = points.length - 1;
            int step = simple ? 2 : 1;
            for (int i = 0; i < last; i += step) {
                int next = Math.min(i + step, last);
                // A little longer, or the bends would gape.
                Vector3f more = new Vector3f(points[next]).sub(points[i]).normalize();
                more.mul(widths[i] * 0.3F);
                boolean end = i == 0 || next == last;
                Vector3f to = new Vector3f(points[next]).add(more);
                bar(stuff, points[i], to, widths[i], widths[i], end && !simple);
            }
            return this;
        }

        private void face(
                Stuff stuff,
                int box,
                Vector3f[] all,
                int a,
                int b,
                int c,
                int d,
                float width,
                float height) {
            float w = Math.min(width * PIXELS, Stuff.SIZE);
            float h = Math.min(height * PIXELS, Stuff.SIZE);
            // Each bar gets its own cut of the texture.
            float u = stuff.u + Math.round(box * 5 % (Stuff.SIZE - w + 1));
            float v = stuff.v + Math.round(box * 3 % (Stuff.SIZE - h + 1));
            u = Math.min(u, stuff.u + Stuff.SIZE - w);
            v = Math.min(v, stuff.v + Stuff.SIZE - h);
            side(
                    new Vector3f[] {all[a], all[b], all[c], all[d]},
                    new float[] {u, v, u + w, v, u + w, v + h, u, v + h},
                    1);
        }

        GemMesh build() {
            float[] corners = new float[sides.size() * 4 * NUMBERS];
            float[] bright = new float[sides.size()];
            for (int i = 0; i < bright.length; i++) {
                System.arraycopy(sides.get(i), 0, corners, i * 4 * NUMBERS, 4 * NUMBERS);
                bright[i] = shades.get(i);
            }
            return new GemMesh(corners, bright);
        }
    }

    /** What a part of the setting is made of: a square of the texture. */
    enum Stuff {
        METAL(0, 0),
        BONE(16, 0);

        static final float SIZE = 16;

        private final float u;
        private final float v;

        Stuff(float u, float v) {
            this.u = u;
            this.v = v;
        }
    }
}
