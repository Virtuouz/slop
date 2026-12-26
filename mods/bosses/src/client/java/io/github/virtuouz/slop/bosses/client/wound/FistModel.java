package io.github.virtuouz.slop.bosses.client.wound;

import com.google.gson.Gson;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.client.attack.Paint;
import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Celophane's fist with its long forearm, which is cut off where the Wound begins. It is made by
 * {@code art/scripts/celophane_fist.mjs}: the wrist is the middle, the hand hangs down, its palm to
 * the north, and the arm goes up.
 */
public final class FistModel {
    private static final ResourceLocation FILE = SlopBosses.id("mesh/celophane_fist.json");

    // How large her hand is beside her arm.
    private static final double HAND = 1.15;
    private static final double PIXELS = 16;
    private static final int CORNERS = 4;
    private static final int NUMBERS = 5;

    @Nullable private static FistModel loaded;

    /** The file. Of each face the direction, and four corners with their places in the picture. */
    private static final class Mesh {
        int[] texture;
        double length;
        Bone[] bones;
    }

    private static final class Bone {
        String name;
        String parent;
        double[] pivot;
        double[][] poses;
        double[][] faces;
    }

    private final Mesh mesh;
    private final int[] parents;
    // Of each finger's joint: which finger, counted from the first; -1 for what isn't one.
    private final int[] fingers;
    // From the wrist to the knuckles of a fist.
    private final double knuckles;
    // Four corners of x, y, z, u, v for each face that is to be seen, and its color.
    private final double[] corners;
    private final int[] shades;

    private FistModel(Mesh mesh) {
        this.mesh = mesh;
        parents = new int[mesh.bones.length];
        fingers = new int[mesh.bones.length];
        int faces = 0;
        for (int i = 0; i < mesh.bones.length; i++) {
            parents[i] = -1;
            for (int j = 0; j < i; j++) {
                if (mesh.bones[j].name.equals(mesh.bones[i].parent)) {
                    parents[i] = j;
                }
            }
            String name = mesh.bones[i].name;
            fingers[i] = name.startsWith("finger") ? name.charAt(6) - '0' : -1;
            faces += mesh.bones[i].faces.length;
        }
        corners = new double[faces * CORNERS * NUMBERS];
        shades = new int[faces];
        double lowest = 0;
        double[][] shut = matrices(2, WoundPose.STUCK, 0, null);
        for (int i = 0; i < mesh.bones.length; i++) {
            for (double[] face : mesh.bones[i].faces) {
                for (int c = 0; c < CORNERS; c++) {
                    double[] at = new double[3];
                    apply(shut[i], face, 3 + c * NUMBERS, 1, at);
                    lowest = Math.min(lowest, at[1]);
                }
            }
        }
        knuckles = -lowest / PIXELS;
    }

    public static FistModel get() {
        if (loaded == null) {
            try (Reader in = Minecraft.getInstance().getResourceManager().openAsReader(FILE)) {
                loaded = read(in);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
        return loaded;
    }

    public static FistModel read(Reader in) {
        return new FistModel(new Gson().fromJson(in, Mesh.class));
    }

    /** From the wrist to the knuckles, in blocks at its own size. */
    public double knuckles() {
        return knuckles;
    }

    /** How long the arm is, in blocks at its own size. */
    public double arm() {
        return mesh.length / PIXELS;
    }

    /**
     * @param left whether it is the other hand, which is the same in a mirror
     * @param from where it comes out of the Wound
     * @param way of the arm, as long as one block
     * @param palm where the palm looks; across the arm
     * @param reach from there to the knuckles, in blocks
     * @param bend of the wrist, in degrees
     * @param light how bright it is around, from 0 to 1
     * @param warm the color of the light that falls on it out of the Wound
     */
    void paint(
            Paint paint,
            String skin,
            boolean left,
            Vec3 from,
            Vec3 way,
            Vec3 palm,
            double size,
            double reach,
            WoundPose pose,
            double bend,
            @Nullable HandClips.Pose casting,
            @Nullable Vec3 focus,
            Paint.Brush lightThread,
            double age,
            double light,
            int warm) {
        double scale = size / PIXELS;
        double wrist = reach - knuckles * size;
        // What is higher than this is still on the other side.
        double top = wrist / scale;
        Vec3 side = left ? palm.cross(way) : way.cross(palm);
        double[][] bones = matrices(pose.curl(), bend, age, casting);
        Vec3 middle = from.add(way.scale(wrist));
        Vec3 camera = paint.camera();
        double[] at = new double[3];
        double[] normal = new double[3];
        int faces = 0;
        for (int i = 0; i < bones.length; i++) {
            if (bones[i] == null) {
                continue;
            }
            double[] tip = focus == null ? null : HandClips.get().tip(mesh.bones[i].name);
            if (focus != null && tip != null) {
                apply(bones[i], tip, 0, 1, at);
                Vec3 start =
                        middle.add(side.scale(at[0] * scale))
                                .subtract(way.scale(at[1] * scale))
                                .subtract(palm.scale(at[2] * scale));
                thread(lightThread, start, focus, fingers[i], age);
            }
            for (double[] face : mesh.bones[i].faces) {
                apply(bones[i], face, 0, 0, normal);
                double nx = side.x * normal[0] - way.x * normal[1] - palm.x * normal[2];
                double ny = side.y * normal[0] - way.y * normal[1] - palm.y * normal[2];
                double nz = side.z * normal[0] - way.z * normal[1] - palm.z * normal[2];
                int start = faces * CORNERS * NUMBERS;
                boolean beyond = true;
                double lowest = top;
                for (int c = 0; c < CORNERS; c++) {
                    apply(bones[i], face, 3 + c * NUMBERS, 1, at);
                    beyond &= at[1] >= top;
                    double y = Math.min(at[1], top);
                    lowest = Math.min(lowest, y);
                    int to = start + c * NUMBERS;
                    corners[to] = middle.x + (side.x * at[0] - way.x * y - palm.x * at[2]) * scale;
                    corners[to + 1] =
                            middle.y + (side.y * at[0] - way.y * y - palm.y * at[2]) * scale;
                    corners[to + 2] =
                            middle.z + (side.z * at[0] - way.z * y - palm.z * at[2]) * scale;
                    corners[to + 3] = face[3 + c * NUMBERS + 3] / mesh.texture[0];
                    corners[to + 4] = face[3 + c * NUMBERS + 4] / mesh.texture[1];
                }
                // Its back is not to be seen.
                if (beyond
                        || (camera.x - corners[start]) * nx
                                        + (camera.y - corners[start + 1]) * ny
                                        + (camera.z - corners[start + 2]) * nz
                                <= 0) {
                    continue;
                }
                // Lit from above, and by the Wound it comes out of.
                double shine = 1 / (1 + (top - lowest) * scale * 0.35);
                double toward = Math.max(0, -(nx * way.x + ny * way.y + nz * way.z));
                double bright = light * (0.84 + 0.16 * ny) * (0.92 + 0.08 * Math.abs(nx));
                shades[faces++] = lit(bright, (0.25 + 0.75 * toward) * shine * 0.8, warm);
            }
        }
        draw(paint.solid("celophane_fist_" + skin), faces, true);
        draw(paint.solid("celophane_fist_" + skin + "_glow"), faces, false);
    }

    /** A violet thread drawn taut, with a bead of gold running up it. */
    private static void thread(Paint.Brush brush, Vec3 tip, Vec3 focus, int finger, double age) {
        double lit = Paint.ease(age, 0, 10);
        double beat = (age / 24 + finger * 0.21) % 1;
        Vec3 across = focus.subtract(tip).cross(new Vec3(0, 1, 0)).normalize();
        Vec3 from = tip;
        for (int i = 1; i <= 16; i++) {
            double t = i / 16.0;
            double bow = Math.sin(t * Math.PI) * (finger - 2 + 0.4 * Math.sin(age * 0.12 - t * 5));
            Vec3 to = tip.lerp(focus, t).add(across.scale(bow));
            int violet = Paint.light(0x9644FF, lit * 0.24);
            double pulse = Math.max(0, 1 - Math.abs(t - beat) * 6);
            int gold = Paint.light(0xFFCE72, lit * (0.46 + 0.54 * pulse));
            brush.band(from, to, 0.32, 0.32, violet, violet);
            brush.band(from, to, 0.065, 0.065, gold, gold);
            from = to;
        }
        brush.sprite(tip, 0.15, Paint.light(0xFFF5CA, lit));
    }

    private static int lit(double bright, double shine, int warm) {
        return FastColor.ARGB32.color(
                255,
                part(bright, shine, FastColor.ARGB32.red(warm)),
                part(bright, shine, FastColor.ARGB32.green(warm)),
                part(bright, shine, FastColor.ARGB32.blue(warm)));
    }

    private static int part(double bright, double shine, int warm) {
        return (int) Math.clamp(255 * bright + warm * shine, 0, 255);
    }

    private void draw(Paint.Brush brush, int faces, boolean shaded) {
        for (int f = 0; f < faces; f++) {
            int color = shaded ? shades[f] : -1;
            for (int c = 0; c < CORNERS; c++) {
                int at = (f * CORNERS + c) * NUMBERS;
                brush.corner(
                        corners[at],
                        corners[at + 1],
                        corners[at + 2],
                        corners[at + 3],
                        corners[at + 4],
                        color);
            }
        }
    }

    /** Where each bone has gone: three rows of four numbers, or null for one that is hidden. */
    private double[][] matrices(
            double curl, double bend, double age, @Nullable HandClips.Pose casting) {
        double[][] all = new double[mesh.bones.length][];
        for (int i = 0; i < all.length; i++) {
            Bone bone = mesh.bones[i];
            double[] turn = {0, 0, 0};
            double scale = 1;
            if (bone.name.equals("hand")) {
                turn[0] = bend;
                scale = HAND;
            } else if (bone.name.equals("back")) {
                // The tendons stand out as it becomes a fist.
                scale = Paint.ease(casting == null ? curl : casting.curl(0), 1.2, 1.9);
                if (scale == 0) {
                    continue;
                }
            } else if (fingers[i] >= 0) {
                double own = casting == null ? curl : casting.curl(fingers[i]);
                if (casting == null && curl > 0 && curl < 2) {
                    double late = fingers[i] == 4 ? 0.1 : (3 - fingers[i]) * 0.12;
                    double play =
                            curl < 1
                                    ? 0.14 * Math.sin(age * 0.09 + fingers[i] * 0.8) * (1 - curl)
                                    : 0;
                    own = curl - late * Math.sin(Math.PI * curl / 2) + play;
                }
                turn = pose(bone.poses, Math.clamp(own, 0, 2));
            }
            double[] own = matrix(bone.pivot, turn, scale);
            all[i] = parents[i] < 0 ? own : times(all[parents[i]], own);
        }
        return all;
    }

    private static double[] pose(double[][] poses, double curl) {
        double[] from = poses[curl < 1 ? 0 : 1];
        double[] to = poses[curl < 1 ? 1 : 2];
        double share = curl < 1 ? curl : curl - 1;
        return new double[] {
            Mth.lerp(share, from[0], to[0]),
            Mth.lerp(share, from[1], to[1]),
            Mth.lerp(share, from[2], to[2])
        };
    }

    /** Turned about its pivot: first around x, then y, then z, as Blockbench does. */
    private static double[] matrix(double[] pivot, double[] degrees, double scale) {
        double a = Math.cos(Math.toRadians(degrees[0]));
        double b = Math.sin(Math.toRadians(degrees[0]));
        double c = Math.cos(Math.toRadians(degrees[1]));
        double d = Math.sin(Math.toRadians(degrees[1]));
        double e = Math.cos(Math.toRadians(degrees[2]));
        double f = Math.sin(Math.toRadians(degrees[2]));
        double[] m = {
            e * c,
            e * d * b - f * a,
            e * d * a + f * b,
            0,
            f * c,
            f * d * b + e * a,
            f * d * a - e * b,
            0,
            -d,
            c * b,
            c * a,
            0
        };
        for (int row = 0; row < 3; row++) {
            double moved = 0;
            for (int column = 0; column < 3; column++) {
                m[row * 4 + column] *= scale;
                moved += m[row * 4 + column] * pivot[column];
            }
            m[row * 4 + 3] = pivot[row] - moved;
        }
        return m;
    }

    private static double[] times(double[] a, double[] b) {
        double[] m = new double[12];
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 4; column++) {
                m[row * 4 + column] =
                        a[row * 4] * b[column]
                                + a[row * 4 + 1] * b[4 + column]
                                + a[row * 4 + 2] * b[8 + column]
                                + (column == 3 ? a[row * 4 + 3] : 0);
            }
        }
        return m;
    }

    private static void apply(double[] m, double[] from, int at, int moved, double[] to) {
        for (int row = 0; row < 3; row++) {
            to[row] =
                    m[row * 4] * from[at]
                            + m[row * 4 + 1] * from[at + 1]
                            + m[row * 4 + 2] * from[at + 2]
                            + m[row * 4 + 3] * moved;
        }
    }
}
