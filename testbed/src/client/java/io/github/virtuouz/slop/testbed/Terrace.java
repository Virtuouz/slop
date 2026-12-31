package io.github.virtuouz.slop.testbed;

import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.virtuouz.slop.combat.impl.pose.Limb;
import io.github.virtuouz.slop.combat.impl.pose.Stance;
import java.util.Random;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** The weapons reference, first terrace. One continuous trial, 1.5 exposures per game tick. */
final class Terrace {
    // Frame, right, forward, height, camera pitch and yaw, stride amplitude.
    private static final float[][] ROUTE = {
        {0, 0, 0, 0, 17, 0, 6},
        {18, -.6f, 3, 0, 16, 3, 5},
        {21, -.6f, 3.4f, 0, 16, 4, 5},
        {32, -.4f, 5, 1, 18, 6, 6},
        {43, 0, 6.4f, 1, 22, 9, 0},
        {53, 0, 6.4f, 1, 29, 4, 0},
        {73, 0, 6.4f, 1, 25, -3, 0},
        {76, 0, 6.4f, 1, 26, -3, 0},
        {88, .2f, 2.8f, 0, 31, -4, 1},
        {109, 1.6f, 2.6f, 0, 17, -13, 3},
        {129, 1, 1.9f, 0, 15, -7, 2},
        {142, .6f, 3.7f, 0, 19, -4, 0},
        {148, .6f, 3.7f, 0, 27, -3, 0},
        {183, .6f, 3.7f, 0, 23, -4, 0},
        {196, .2f, 3.9f, 0, 24, 1, 2},
        {215, -.8f, 3.7f, 0, 22, 9, 0},
        {251, -.8f, 3.7f, 0, 20, 9, 0},
        {258, -.8f, 3.7f, 0, 20, 9, 0},
        {262, -.8f, 3.6f, 0, 23, -30, 2},
        {281, -.5f, 2, 0, 25, -34, 3},
        {305, -2.4f, 2, 0, 21, -9, 3},
        {321, -2.6f, 3.7f, 0, 19, 1, 0},
        {339, -2.6f, 3.7f, 0, 10, 1, 0},
        {350, -2.6f, 3.7f, 0, 21, 1, 0},
        {364, -2.6f, 3.7f, 0, 20, 1, 0},
        {376, -2.6f, .3f, -1, 19, 0, 1},
        {394, -2.6f, .3f, -1, 14, 0, 0},
        {413, -4.3f, .4f, -1, 17, 11, 3},
        {425, -4.1f, .9f, -1, 17, 8, 6},
        {437, -3.9f, 1.8f, -1, 20, 5, 0},
        {447, -3.9f, 1.8f, -1, 29, 3, 0},
        {461, -3.9f, 1.8f, -1, 17, 3, 0},
        {483, -3, 1.8f, -1, 19, 8, 4},
        {494, -2.8f, 3, 0, 20, 9, 5},
        {506, -2.2f, 4, 0, 18, 9, 5}
    };

    // Grip in model pixels (right, down, back), projected cut angle and depth,
    // chest turn, sink and support weight. Insert the far-side passage between guards.
    private static final float[][] SWORD = {
        {0, 7, 10, -3, 12, .4f, 18, 2, 0}, {16, 7, 10, -3, -5, .7f, 24, 2, 0},
        {32, 7, 10, -4, 14, .2f, 18, 2, 0}, {36, 6, 10, -5, 0, .4f, 34, 2, 0},
        {44, 2, 9, -6, 28, .9f, 72, 3, 1}, {49, -3, 4, -7, 58, .7f, 62, 3, 1},
        {51, -5, 3, -7, 95, 0, 42, 3, 1}, {53, -5, 3, -8, 170, -.6f, 28, 3, 1},
        {55, 0, 3, -10, 210, -2, 0, 3, 1}, {56, 4, 4, -9, 315, -.8f, -22, 3, 1},
        {57, 7, 6, -7, 360, 0, -35, 4, 1}, {59, 7, 9, -6, 388, .2f, -40, 4, 1},
        {69, 6, 9, -6, 402, .4f, -29, 3, 1}, {74, 7, 8, -5, 365, .4f, -10, 3, 0},
        {78, 5, 2, -4, 284, -1, 10, 2, 0}, {80, 6, 1, -4, 285, 0, 14, 2, 0},
        {84, 7, 4, -4, 330, .1f, 16, 2, 0}, {86, 8, 7, -4, 360, .2f, 15, 2, 0},
        {89, 7, 10, -3, 392, .7f, 7, 3, 0}, {93, 6, 10, -3, 427, 2, 4, 1, 0},
        {99, 7, 10, -3, 372, .5f, 24, 1, 0}, {110, 7, 10, -3, 380, .6f, 16, 1, 0},
        {121, 5, 10, 0, 495, 1, 0, 1, 0}, {130, 6, 10, -2, 429, 1, 9, 2, 0},
        {138, 6, 3, -6, 510, 1, 45, 3, 1}, {142, 5, 2, -6, 515, .6f, 48, 4, 1},
        {143, 6, 2, -6, 390, -.2f, 23, 4, 1}, {144, 3, 2, -10, 360, -2, 5, 4, 1},
        {145, -3, 4, -10, 200, -2, 24, 4, 1}, {147, -5, 8, -7, 166, 0, 45, 4, 1},
        {156, -5, 9, -7, 160, .2f, 45, 4, 1}, {158, -1, 9, -6, 90, 3, 39, 3, 1},
        {163, 3, 8, -6, 26, .7f, 58, 3, 1}, {169, -4, 2, -6, 87, .5f, 55, 3, 1},
        {170, -5, 3, -7, 175, 0, 37, 3, 1}, {171, -2, 3, -10, 180, -2, 12, 3, 1},
        {172, 4, 5, -10, 0, -1, -21, 4, 1}, {174, 7, 8, -6, 18, .1f, -40, 4, 1},
        {183, 7, 9, -6, 19, .2f, -35, 4, 1}, {195, 6, 10, -3, 66, 1, 0, 1, 0},
        {203, 5, 10, 0, 130, 1, 0, 1, 0}, {215, 7, 10, -4, 12, .3f, 16, 1, 0},
        {218, 6, 0, -6, 38, -.4f, 10, 1, 1}, {222, 7, -1, -5, 87, -.4f, 5, 1, 1},
        {257, 7, -1, -5, 86, -.4f, 5, 1, 1}, {262, 4, 6, -6, 138, .4f, 0, 1, 0},
        {278, 6, 10, -2, 84, 2, 9, 1, 0}, {291, 7, 10, -3, 15, .5f, 23, 1, 0},
        {305, 5, 10, 0, 132, 1, 0, 1, 0}, {314, 6, 10, -2, 56, 1, 15, 1, 0},
        {321, 6, 10, -2, 85, 2, 8, 1, 0}, {324, 8, 6, -6, 0, .2f, 12, 1, 0},
        {326, 6, 3, -6, 45, 2, 8, 1, 0}, {329, 7, -1, -5, 86, -.4f, 5, 1, 1},
        {344, 7, -1, -5, 86, -.4f, 5, 1, 1}, {347, 7, 1, -5, 89, -.3f, 12, 2, 1},
        {361, 7, -1, -5, 86, -.4f, 5, 1, 1}, {365, 4, 1, -5, 238, -1, 5, 2, 0},
        {369, 6, 3, -4, 300, -1, 10, 2, 0}, {372, 8, 7, -4, 360, 0, 14, 2, 0},
        {376, 7, 10, -3, 390, .7f, 14, 3, 0}, {380, 7, 7, -4, 360, .3f, 10, 1, 0},
        {384, 7, -1, -5, 446, -.4f, 5, 1, 1}, {391, 7, -1, -5, 446, -.4f, 5, 1, 1},
        {395, 7, 9, -4, 380, .5f, 18, 1, 0}, {401, 5, 10, 0, 495, 1, 0, 1, 0},
        {406, 7, 10, -3, 376, .5f, 20, 1, 0}, {415, 7, 10, -3, 386, .6f, 16, 1, 0},
        {418, 6, 10, -2, 447, 2, 8, 1, 0}, {425, 7, 10, -3, 369, .4f, 16, 2, 0},
        {427, 7, 7, -4, 340, .4f, 23, 2, 0}, {435, 2, 9, -6, 392, .8f, 72, 3, 1},
        {441, -4, 3, -7, 451, .4f, 55, 3, 1}, {443, -5, 3, -7, 540, 0, 31, 3, 1},
        {444, -3, 2, -10, 540, -2, 14, 4, 1}, {445, 3, 3, -10, 360, -2, -9, 4, 1},
        {447, 7, 8, -6, 378, 0, -40, 4, 1}, {454, 7, 9, -6, 382, .4f, -32, 4, 1},
        {462, 6, 10, -2, 433, 1, 0, 2, 0}, {469, 5, 10, 0, 493, 1, 0, 1, 0},
        {480, 7, 10, -3, 384, .4f, 19, 1, 0}, {506, 7, 10, -3, 380, .6f, 17, 2, 0}
    };

    private static float[] sample(float f, float[][] keys) {
        int i = 1;
        while (i < keys.length - 1 && f > keys[i][0]) i++;
        float[] a = keys[i - 1], b = keys[i], out = a.clone();
        float t = Math.clamp((f - a[0]) / (b[0] - a[0]), 0, 1);
        for (int j = 1; j < a.length; j++) out[j] += t * (b[j] - a[j]);
        return out;
    }

    private static float arc(float f, float start, float end) {
        float t = Math.clamp((f - start) / (end - start), 0, 1);
        return 4 * t * (1 - t);
    }

    private static float lift(float f) {
        return .68f * (arc(f, 21, 32) + arc(f, 483, 494))
                + .43f * (arc(f, 76, 88) + arc(f, 364, 376));
    }

    private static float rad(float angle) {
        return (float) Math.toRadians(angle);
    }

    private static Vec3 root(float f) {
        float[] r = sample(f, ROUTE);
        return new Vec3(r[1], -60 + r[3] + lift(f), -r[2]);
    }

    static Film.View camera(float f) {
        float[] r = sample(f, ROUTE);
        Vec3 aim = root(f).add(.12, 1.53, 0);
        double pitch = rad(r[4]), yaw = rad(r[5]), distance = 4.14 + .055 * r[6];
        double back = distance * Math.cos(pitch);
        return new Film.View(
                aim.add(-back * Math.sin(yaw), distance * Math.sin(pitch), back * Math.cos(yaw)),
                aim);
    }

    private final Matrix4f matrix;
    private final VertexConsumer vertices;
    private final float f;

    private Terrace(WorldRenderContext context, float frame) {
        f = frame;
        Vec3 eye = context.camera().getPosition();
        matrix =
                new Matrix4f(context.matrixStack().last().pose())
                        .translate((float) -eye.x, (float) -eye.y, (float) -eye.z);
        vertices = context.consumers().getBuffer(RenderType.debugQuads());
    }

    static void draw(WorldRenderContext context) {
        float frame = Film.terraceFrame();
        if (frame >= 0) new Terrace(context, frame).scene();
    }

    private static final int[][] FACES = {
        {0, 1, 3, 2}, {4, 5, 7, 6}, {0, 2, 6, 4}, {1, 3, 7, 5}, {0, 1, 5, 4}, {2, 3, 7, 6}
    };
    private static final int[] SHADE = {82, 96, 76, 86, 100, 66};

    // Model space for all three stand-ins. One unit is a skin pixel.
    private void box(Matrix4f at, float x, float y, float z, float w, float h, float d, int rgb) {
        Matrix4f m = new Matrix4f(at).translate(x - w / 2, y - h / 2, z - d / 2).scale(w, h, d);
        for (int i = 0; i < FACES.length; i++) {
            int s = SHADE[i];
            for (int v : FACES[i])
                vertices.addVertex(m, v & 1, (v >> 1) & 1, (v >> 2) & 1)
                        .setColor(
                                (rgb >> 16) * s / 100,
                                ((rgb >> 8) & 255) * s / 100,
                                (rgb & 255) * s / 100,
                                255);
        }
    }

    private Matrix4f stage(double x, double y, double forward) {
        return new Matrix4f(matrix)
                .translate((float) x, (float) y - 58.5f, (float) -forward)
                .scale(-.0625f, -.0625f, .0625f);
    }

    private void limb(Matrix4f m, Limb part, float aside, int color, int end) {
        Matrix4f upper = new Matrix4f(m).translate(part.at()).rotate(part.turn());
        float joint = part.bend().joint();
        box(upper, aside, joint / 2 - 1, 0, 4, joint + 2, 4, color);
        Matrix4f lower =
                new Matrix4f(m)
                        .translate(part.point(new Vector3f(0, joint, 0)))
                        .rotate(part.bend().end(new Quaternionf(part.turn())));
        box(lower, aside, 2, 0, 4, 6, 4, color);
        box(lower, aside, 5, 0, 4.05f, 2, 4.05f, end);
    }

    private Stance.Foot foot(int side, float stride, float raised, float split) {
        return new Stance.Foot(
                new Vector3f(side * (2 + split * 1.6f), 24 - raised, side * (stride - split)),
                new Vector3f(side * .4f, 0, -1));
    }

    private void fighter() {
        float[] r = sample(f, ROUTE), k = sample(f, SWORD);
        Matrix4f m = stage(r[1], r[3] + lift(f), r[2]).rotateY(rad(r[5]));
        float phase = f * .37f,
                stride = r[6] * (float) Math.sin(phase),
                step = r[6] * (float) Math.cos(phase);
        float tuck = lift(f) * 7, split = k[7] - 1;
        Vector3f grip = new Vector3f(-k[1], k[2], k[3]);
        Vector3f blade =
                new Vector3f(-(float) Math.cos(rad(k[4])), (float) Math.sin(rad(k[4])), k[5])
                        .normalize();
        Quaternionf weapon = Stance.turned(blade, new Vector3f(blade.y, -blade.x, 0));
        Vector3f free =
                new Vector3f(6 + 1.3f * tuck, 10 - tuck, 1 - stride * .6f)
                        .lerp(new Vector3f(grip).fma(-4, blade), k[8]);
        // Let go with the trailing hand as the pommel rolls above the crown.
        if (k[2] < 2) free.lerp(new Vector3f(1, 3, -6), Math.clamp((2 - k[2]) / 3, 0, 1));
        float lean = rad(5 + split * 4 + r[6] - tuck * 4);
        Stance pose =
                new Stance(
                        new Vector3f(0, 12 + k[7], 0),
                        new Quaternionf().rotationY(rad(sample(f + 2, SWORD)[6] * .55f)),
                        new Quaternionf().rotationYXZ(rad(k[6]), lean, 0),
                        new Quaternionf().rotationYXZ(rad(k[6] * .25f), lean * .45f, 0),
                        new Stance.Hand(grip, new Vector3f(-1, 1, 1), weapon),
                        new Stance.Hand(free, new Vector3f(1, 1, 1), weapon),
                        foot(-1, stride, tuck + Math.max(0, step), split),
                        foot(1, stride, tuck * .6f + Math.max(0, -step), split));
        var body = pose.solve(1, false, k[8] > .5f);
        limb(m, body.mainLeg(), 0, 0x202331, 0x101627);
        limb(m, body.otherLeg(), 0, 0x191e29, 0x101627);
        limb(m, body.main(), -1, 0x171a28, 0xe9d4cd);
        limb(m, body.other(), 1, 0x161925, 0xe9d4cd);
        Matrix4f coat = new Matrix4f(m).translate(body.neck()).rotate(body.chest());
        box(coat, 0, 6, 0, 8, 12, 4, 0x111721);
        box(coat, 0, 10, 0, 8.2f, 1, 4.2f, 0x218aa3);
        Matrix4f caseAt = new Matrix4f(coat).translate(0, 6, 4).rotateZ(-.77f);
        box(caseAt, 0, 0, 0, 4, 15, 3, 0x933d30);
        box(caseAt, 0, -7, 0, 4.4f, 2, 3.5f, 0xb8c6dc);
        box(caseAt, 0, 10, 0, 1.6f, 6, 1.6f, 0x5e392e);
        box(caseAt, 0, 13, 0, 2, 1, 2, 0xdfb765);
        box(coat, 5, 13, 2, 2, 7, 2, 0x2bacc1);
        box(coat, 5, 10, 2, 3, 1, 3, 0xffcb62);
        Matrix4f hair = new Matrix4f(m).translate(body.neck()).rotate(body.head());
        box(hair, 0, -4, 0, 8.8f, 8, 8.8f, 0x96accc);
        box(hair, 0, -3, -4, 6, 5, 1, 0xe0c7bc);
        for (int i = -3; i <= 3; i += 2) {
            box(hair, i, -5, 3, 2, 8 + (i & 2), 3, 0xb3c5df);
            box(hair, i, -4, -4.5f, 1, 1, .3f, 0x293150);
        }
        box(hair, -3, 1, 5, 2, 6, 2, 0xd6def1);
        Matrix4f sword =
                new Matrix4f(m).translate(body.main().point(new Vector3f(-1, 9, 0))).rotate(weapon);
        box(sword, 0, 0, -2, 1.6f, 1.6f, 10, 0x334368);
        box(sword, 0, 0, 2, 2, 8, 1.5f, 0x547daa);
        box(sword, 0, 0, 4, 2, 4, 4, 0x42769d);
        box(sword, 0, 0, 16, 1, 4, 22, 0xe4ecff);
        box(sword, 0, 0, 16, 1.2f, 2.5f, 22, 0x9cadd1);
        box(sword, 0, 0, 28, 1, 2, 2, 0xe5efff);
    }

    // Frame, right, forward, elevation, bow, sword lift.
    private static final float[][] BONES = {
        {0, -1, 9, 1, 0, 12},
        {46, .3f, 7.6f, 1, 0, 20},
        {52, .2f, 7.3f, 1, 25, 120},
        {60, .4f, 7.5f, 1, 10, 40},
        {68, .5f, 7.4f, 1, 18, 125},
        {84, .4f, 7, 1, 0, 18},
        {120, 1, 4.75f, 0, 0, 15},
        {143, 1.5f, 4.75f, 0, 0, 24},
        {149, 1.6f, 4.75f, 0, 47, 0},
        {173, 1.7f, 4.75f, 0, 35, 0},
        {190, 1.6f, 4.75f, 0, 4, 15},
        {211, .4f, 4.75f, 0, 0, 75},
        {221, -.2f, 4.7f, 0, 25, 130},
        {226, 0, 4.75f, 0, 54, 10},
        {235, .6f, 4.75f, 0, 0, 90},
        {252, -3.6f, 4.75f, 0, 25, 23},
        {280, -3, 4.75f, 0, 0, 12},
        {317, -2.2f, 4.75f, 0, 0, 20},
        {329, -2.1f, 4.75f, 0, 32, 30},
        {336, -2.3f, 4.75f, .9f, 4, 150},
        {345, -2.4f, 4.6f, 0, 40, 96},
        {354, -2.2f, 4.6f, 0, 17, 75},
        {370, -2.5f, 3.7f, 0, 0, 22},
        {400, -3, 3, 0, 0, 15},
        {443, -3.6f, 3, 0, 0, 20},
        {449, -3.6f, 3.2f, 0, 48, 0},
        {455, -3.7f, 3.3f, 0, 0, 136},
        {465, -3.8f, 3.4f, 0, -90, 90}
    };
    private static final float[][] GREEN = {
        {0, 2, 14, 1, 0, 90}, {50, 1, 11, 1, 0, 90}, {74, -.8f, 9, 1, 0, 90},
        {110, .4f, 4.75f, 0, 0, 90}, {143, .2f, 4.75f, 0, 0, 90}, {148, .1f, 4.75f, 0, 40, 64},
        {171, 0, 4.75f, 0, 38, 50}, {184, -1, 4.75f, 0, -90, 0}
    };

    private void mob(float[] a, boolean green) {
        float spin = green || a[2] > 15 ? 0 : Math.clamp((f - 330) / 13, 0, 1) * 6.283185f;
        Matrix4f m =
                stage(a[1], a[3], a[2])
                        .translate(0, 24, 0)
                        .rotateY(spin)
                        .rotateX(rad(-Math.min(0, a[4])))
                        .translate(0, -24, 0);
        int bone = green ? 0x42743e : 0x8894aa, shirt = green ? 0x237887 : 0x79869a;
        float walk = (float) Math.sin(f * .39) * .45f;
        for (int side : new int[] {-1, 1}) {
            Matrix4f leg =
                    new Matrix4f(m)
                            .translate(side * 2, 12, 0)
                            .rotateX(a[4] == 0 ? side * walk : side * arc(f, 330, 345));
            box(leg, 0, 6, 0, green ? 4 : 2, 12, green ? 4 : 2, green ? 0x393878 : bone);
        }
        m.translate(0, 12, 0).rotateX(-rad(Math.max(0, a[4]))).translate(0, -12, 0);
        box(m, 0, 6, 0, 8, 12, 4, shirt);
        box(m, 0, -4, 0, 8, 8, 8, bone);
        box(m, 0, -1, 4, 4, 1, .2f, 0x303342);
        for (int side : new int[] {-1, 1}) {
            box(m, side * 2, -4, 4, 2, 1.5f, .2f, 0x202636);
            Matrix4f arm =
                    new Matrix4f(m)
                            .translate(6 * side, 1, 0)
                            .rotateZ(-side * (green ? .05f : .42f))
                            .rotateX(rad(a[5]) + side * walk * .4f);
            box(arm, 0, 5, 0, green ? 4 : 2, 12, green ? 4 : 2, bone);
            if (!green) {
                box(arm, 0, 9, 2, 1, 5, 1, 0x303442);
                box(arm, 0, 9, 7, 1, 2, 10, 0xe3e7fb);
            }
        }
    }

    private void burst(float start, float[] at, float angle, boolean cloud) {
        float t = f - start;
        if (t < 0 || t > (cloud ? 75 : 22)) return;
        Random random = new Random((long) start);
        Matrix4f m = stage(at[1], at[3], at[2]).translate(0, cloud ? 17 : -3, cloud ? 0 : 6);
        if (!cloud && t < 7) {
            Matrix4f flash = new Matrix4f(m).rotateZ(-rad(angle));
            float length = 29 * arc(t, 0, 7);
            box(flash, 0, 0, 0, length, 2, 2, 0xff5337);
            box(flash, 0, 0, 0, length * 1.2f, .7f, 3, 0xfff4cd);
        }
        for (int i = 0; i < (cloud ? 42 : 13); i++) {
            float x = random.nextFloat() - .5f,
                    z = random.nextFloat() - .5f,
                    v = random.nextFloat();
            if (cloud) {
                if (t > 10 + 66 * v * v * v) continue;
                float d = 3.4f * (1 - t / 76);
                float h = -t * (.35f + v) - v * 9;
                box(m, x * 24, h, z * 16, d, d * .4f, 1, 0xffffff);
                box(m, x * 24, h, z * 16, d * .4f, d, 1, 0xffffff);
            } else box(m, x * t * 1.6f, t * (.065f * t - v), z * t, 1, 1, 1, 0xab202a);
        }
    }

    private void scene() {
        fighter();
        for (int run : new int[] {0, 419, 493}) {
            for (int i = 0; i < 10; i++) {
                float age = f - run - 2 * i;
                if (age < 0 || age > 10) continue;
                Vec3 heel = root(f - age);
                box(
                        stage(heel.x, heel.y + 60, -heel.z),
                        i % 2 == 0 ? 3 : -3,
                        23 - age * (10 - age) * .18f,
                        age,
                        1.6f,
                        1.6f,
                        1.6f,
                        0x664831);
            }
        }
        if (f >= 197)
            box(
                    stage(-1, 0, 4.6)
                            .translate(0, 19 + (float) Math.sin(f * .16), 0)
                            .rotateY(f * .1f),
                    0,
                    0,
                    0,
                    4,
                    3,
                    1,
                    0x82472d);
        if (f >= 445 && f < 447) box(stage(-3.5, 0, 2.6), 0, 9, 0, 2, 2, 2, 0xffd848);
        if (f < 472) mob(sample(f, BONES), false);
        if (f < 197) mob(sample(f, GREEN), true);
        mob(new float[] {0, 2 - f * .012f, 17, 3, 0, 10}, false);
        for (int hit : new int[] {50, 61, 65, 143, 170, 443})
            burst(
                    hit,
                    sample(hit, BONES),
                    hit == 65 ? -10 : hit < 65 || hit > 400 ? 25 : -7,
                    false);
        for (int hit : new int[] {143, 172}) burst(hit, sample(hit, GREEN), -29, false);
        burst(197, sample(197, GREEN), 0, true);
        burst(472, sample(472, BONES), 0, true);
        for (int spark : new int[] {219, 345, 358}) {
            float t = f - spark;
            if (t >= 0 && t < 6) {
                Vec3 p = root(f);
                Matrix4f m = stage(p.x, p.y + 60, -p.z + .6);
                for (int i = -1; i <= 1; i++) box(m, -6 + i * t, 2 - t, 0, .5f, 1, 1, 0xffffdf);
            }
        }
    }
}
