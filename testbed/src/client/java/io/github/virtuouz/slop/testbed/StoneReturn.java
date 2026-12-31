package io.github.virtuouz.slop.testbed;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.virtuouz.slop.combat.impl.pose.Limb;
import io.github.virtuouz.slop.combat.impl.pose.Stance;
import java.util.Random;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** W018–019. Refit the terrace trial on the stage clock. Distances in blocks. */
final class StoneReturn {
    // Frame, right, forward, facing, step amplitude.
    private static final float[][] ROUTE = {
        {741, 0, 1, 9, 3},
        {742, 0, 1.01f, 9, 2},
        {743, .03f, 1.08f, 10, 1},
        {748, 0, 1.26f, 0, 5},
        {752, 0, 1.94f, 0, 3},
        {756, 0, 2.37f, 0, 0},
        {767, 0, 2.37f, 0, 0},
        {772, 0, 2.1f, 3, 4},
        {778, -.12f, 1.34f, 10, 5},
        {785, -.32f, .48f, 19, 4},
        {792, -.5f, -.18f, 24, 3},
        {805, -.62f, -.45f, 25, 1},
        {816, -.74f, -.78f, 22, 2},
        {823, -.92f, -1.16f, 21, 3},
        {834, -1.21f, -1.89f, 20, 3},
        {844, -1.48f, -2.4f, 18, 2},
        {854, -1.7f, -2.76f, 18, 1},
        {864, -1.8f, -3, 18, 0},
        {872, -1.8f, -3, 18, 0}
    };
    // Grip in model pixels (right, down, back), projected cut angle and depth,
    // chest turn, sink and support weight. Insert the far-side passage between guards.
    private static final float[][] SWORD = {
        {741, 4, 10, 2, 392, .65f, 58, 2, 0}, {745, 6, 9, 4, 479, 1, 68, 2, 1},
        {750, 9, 4, 5, 512, .38f, 61, 3, 1}, {754, 8, 0, 4, 515, .5f, 51, 4, 1},
        {755, 6, 2, -6, 390, -.2f, 23, 4, 1}, {756, 3, 2, -10, 360, -2, 5, 4, 1},
        {757, -3, 4, -10, 200, -2, -21, 4, 1}, {759, -6, 7, 4, 161, .1f, -61, 4, 1},
        {767, -6, 8, 4, 160, .2f, -61, 4, 1}, {770, -1, 9, -6, 90, 3, 39, 3, 1},
        {772, 6, 10, -4, 26, .7f, 18, 1, 0}, {778, 6, 10, -1, 112, 2.1f, 36, 1, 0},
        {784, 5, 9, 1, 138, 1.22f, 0, 1, 0}, {791, 5, 9, 1, 132, 1.37f, 0, 1, 0},
        {794, 8, 6, -6, -21, .2f, 12, 1, 0}, {797, 6, 3, -6, 45, -2, 8, 1, 1},
        {801, -2, -6, -4, 87, -.19f, 5, 1, 1}, {811, -2, -6, -4, 87, -.19f, 5, 1, 1},
        {819, -3, -4, -4, 92, -.3f, 23, 2, 1}, {827, -2, -6, -4, 87, -.19f, 3, 1, 1},
        {834, 0, -4, -4, 89, -.3f, -17, 2, 1}, {842, -2, -6, -4, 87, -.19f, -10, 1, 1},
        {856, -2, -6, -4, 87, -.19f, -7, 1, 1}, {872, -2, -6, -4, 87, -.19f, 5, 1, 1}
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

    private static float rad(float angle) {
        return (float) Math.toRadians(angle);
    }

    private final Matrix4f matrix;
    private final VertexConsumer vertices;
    private final float f;

    private StoneReturn(WorldRenderContext context, float frame) {
        f = frame;
        Vec3 eye = context.camera().getPosition();
        matrix =
                new Matrix4f(context.matrixStack().last().pose())
                        .translate((float) -eye.x, (float) -eye.y, (float) -eye.z);
        vertices = context.consumers().getBuffer(RenderType.debugQuads());
    }

    static void draw(WorldRenderContext context) {
        int frame = Stage.frameOf("w09");
        if (frame >= 0) new StoneReturn(context, frame + 741).scene(context);
        // Both full handles survive the edit.
        int incoming = Stage.frameOf("w09_entry");
        if (incoming >= 0) new StoneReturn(context, incoming + 859).entry(context);
    }

    // Grass-side overlap on the bank marks, shifted two west and three north.
    private static final float[][] ENTRY = {
        {859, 7, 5, -5, 65, 1, 5, 1, 0},
        {865, 7, 9, -3, 60, 1, 12, 2, 0},
        {870, 7, 7, -6, -54, -.1f, 32, 2, 1},
        {875, 6, 8, -6, -7, -1.4f, 66, 3, 1}
    };

    private static final float[][] BANK = {
        {859, 0, 3, 12, 3}, {868, .12f, 3.25f, 10, 5}, {875, .22f, 3.55f, 8, 1}
    };

    private void entry(WorldRenderContext context) {
        fighter(context, sample(f, BANK), ENTRY);
    }

    private static final int[][] FACES = {
        {0, 1, 3, 2}, {4, 5, 7, 6}, {0, 2, 6, 4}, {1, 3, 7, 5}, {0, 1, 5, 4}, {2, 3, 7, 6}
    };
    private static final int[] SHADE = {82, 96, 76, 86, 100, 66};

    // Model space for the stand-ins. One unit is a skin pixel.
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
                .translate((float) x - 2, (float) y + 81.5f, (float) -forward)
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
                new Vector3f(
                        side * (2 + split * 1.6f), 24 - raised, side * (stride + split * 1.6f)),
                new Vector3f(side * .4f, 0, -1));
    }

    // The same rig and sockets carry through both sides of the cut.
    private void fighter(WorldRenderContext context, float[] r, float[][] drawing) {
        float[] k = sample(f, drawing);
        shadow(r, 10);
        Matrix4f m = stage(r[1], 0, r[2]).rotateY(rad(r[3]));
        float phase = f * .37f,
                stride = r[4] * (float) Math.sin(phase),
                step = r[4] * (float) Math.cos(phase);
        float split = k[7] - 1;
        float lift =
                drawing == ENTRY
                        ? 4 * Math.clamp(f < 868 ? (f - 859) / 9 : (875 - f) / 7, 0, 1)
                        : 0;
        Vector3f grip = new Vector3f(-k[1], k[2], k[3]);
        Vector3f blade =
                new Vector3f(-(float) Math.cos(rad(k[4])), (float) Math.sin(rad(k[4])), k[5])
                        .normalize();
        Quaternionf weapon = Stance.turned(blade, new Vector3f(blade.y, -blade.x, 0));
        Vector3f free =
                new Vector3f(6, 10, 1 - stride * .6f).lerp(new Vector3f(grip).fma(-4, blade), k[8]);
        // Let go with the trailing hand as the pommel rolls above the crown.
        if (k[2] < 2) free.lerp(new Vector3f(1, 3, -6), Math.clamp((2 - k[2]) / 3, 0, 1));
        float lean = rad(5 + split * 4 + r[4]);
        Stance pose =
                new Stance(
                        new Vector3f(stride * .28f, 12 + k[7] + Math.abs(step) * .18f, 0),
                        new Quaternionf().rotationY(rad(sample(f + 2, drawing)[6] * .55f)),
                        new Quaternionf().rotationYXZ(rad(k[6]), lean, 0),
                        new Quaternionf().rotationYXZ(rad(k[6] * .25f), lean * .45f, 0),
                        new Stance.Hand(grip, new Vector3f(-1, 1, 1), weapon),
                        new Stance.Hand(free, new Vector3f(1, 1, 1), weapon),
                        foot(-1, stride, lift + Math.max(0, step), split),
                        foot(1, stride, Math.max(0, -step), split));
        var body = pose.solve(1, false, k[8] > .5f);
        limb(m, body.mainLeg(), 0, 0x11141a, 0x101627);
        limb(m, body.otherLeg(), 0, 0x10141b, 0x101627);
        limb(m, body.main(), -1, 0x0f1219, 0xe9d4cd);
        limb(m, body.other(), 1, 0x161925, 0xe9d4cd);
        Matrix4f coat = new Matrix4f(m).translate(body.neck()).rotate(body.chest());
        box(coat, 0, 6, 0, 8, 12, 4, 0x111721);
        box(coat, 0, 10, 0, 8.2f, 1, 4.2f, 0x218aa3);
        Matrix4f caseAt = new Matrix4f(coat).translate(0, 6, 4).rotateZ(-.86f).scale(.96f);
        Matrix4f hair =
                new Matrix4f(m)
                        .translate(body.neck())
                        .rotate(body.head())
                        .rotateY(rad(-14))
                        .rotateX(rad(.8f * r[4]));
        box(hair, 0, -4, 0, 8.5f, 8, 8.5f, 0x7389b3);
        box(hair, 0, -3, -4, 6, 5, 1, 0xe0c7bc);
        for (int i = -3; i <= 3; i += 2) {
            box(hair, i, -5, 3, 2, 8 + (i & 2), 3.7f, 0x89a1cd);
            box(hair, i, -4, -4.5f, 1, 1, .3f, 0x293150);
        }
        box(hair, -3, 0, 5, 2, 4, 2, 0xb2c1df);
        Matrix4f sword =
                new Matrix4f(m).translate(body.main().point(new Vector3f(-1, 9, 0))).rotate(weapon);

        prop(context, caseAt, PropModels.QUIVER);
        prop(
                context,
                new Matrix4f(coat).translate(3, 10, 3).rotateZ(-.42f).rotateY(.53f).scale(.56f),
                PropModels.GOLD);
        prop(
                context,
                new Matrix4f(coat).translate(5, 10, 4.5f).rotateZ(-.47f).rotateY(.53f).scale(.56f),
                PropModels.SEA);
        prop(context, sword.rotateX(rad(90)).rotateY(rad(43)), PropModels.GREAT);
    }

    private static void prop(WorldRenderContext context, Matrix4f transform, PropMesh mesh) {
        var stack = new PoseStack();
        stack.mulPose(new Matrix4f(transform).scale(16));
        mesh.draw(stack, context.consumers(), LightTexture.FULL_BRIGHT);
    }

    // Right, forward, height, bow, arm lift, spread, turn.
    private static final float[][] LEAD = {
        {741, .807f, 4.207f, 0, 8, 78, 5, -18},
        {743, .77f, 4.07f, 0, 9, 79, 5, -19},
        {755, .33f, 3.68f, 0, 4, 90, 6, 0},
        {756, .33f, 3.63f, 0, 4, 91, 6, 0},
        {761, .24f, 3.85f, 0, -19, 43, 60, 24},
        {768, .02f, 4, -.38f, -55, 22, 74, 50},
        {776, -.19f, 4, -.71f, -81, 15, 61, 65},
        {784, -.19f, 4, -.78f, -86, 10, 54, 65}
    };

    private void burst(float start, float[] at, float angle, boolean cloud) {
        float t = f - start;
        if (t < 0 || t > (cloud ? 75 : 22)) return;
        Random random = new Random((long) start);
        Matrix4f m =
                stage(at[1], cloud ? -.17f : at[3], at[2])
                        .translate(0, cloud ? 15 : -3, cloud ? 0 : 6);
        if (!cloud && t < 5) {
            Matrix4f flash = new Matrix4f(m).rotateZ(-rad(angle));
            float length = 10 * arc(t, 0, 5);
            box(flash, 0, 0, 0, length, 1, 1, 0xff5337);
            box(flash, 0, 0, 0, length * 1.2f, .7f, 3, 0xfff4cd);
        }
        for (int i = 0; i < (cloud ? 62 : 13); i++) {
            float x = random.nextFloat() - .5f,
                    z = random.nextFloat() - .5f,
                    v = random.nextFloat();
            if (cloud) {
                if (t > 10 + 64 * v * v * v) continue;
                float d = 4.3f * (1 - t / 91);
                float h = -t * (.11f + .29f * v) - v * 18;
                box(m, x * 24, h, z * 16, d, d * .4f, 1, 0xffffff);
                box(m, x * 24, h, z * 16, d * .4f, d, 1, 0xffffff);
            } else box(m, x * t * 1.6f, t * (.065f * t - v), z * t, 1, 1, 1, 0xab202a);
        }
    }

    private void shadow(float[] route, float radius) {
        // Keep the soft contact inside the lip when the last foot plants.
        Matrix4f ground = stage(route[1], 0, route[2]).translate(0, 23.94f, 0);
        for (int ring = 1; ring <= 3; ring++) {
            float r = radius * ring / 3;
            for (int i = 0; i < 16; i++) {
                double a = i * Math.PI / 8, b = (i + 1) * Math.PI / 8;
                vertices.addVertex(ground, 0, 0, 0).setColor(0x22010512);
                for (double angle : new double[] {a, b}) {
                    float z = Math.min(3 + route[2], .78f * r * (float) Math.sin(angle) / 16);
                    vertices.addVertex(ground, r * (float) Math.cos(angle), 0, z * 16)
                            .setColor(0x22010512);
                }
                vertices.addVertex(ground, 0, 0, 0).setColor(0x22010512);
            }
        }
    }

    private void chicken(float x, float z) {
        Matrix4f bird = stage(x, 1, z).translate(0, 19, 0);
        box(bird, 0, 0, 0, 6, 5, 7, 0xb8c4d8);
        box(bird, 0, -4, 3, 4, 5, 4, 0xc7d3e4);
        box(bird, 0, -4, 5, 3, 1, 2, 0xd8ad59);
        box(bird, 0, -2, 5, 2, 2, 1, 0xa34243);
        for (int side : new int[] {-1, 1}) box(bird, side, 4, 0, 1, 3, 1, 0xbd923d);
    }

    private void pins() {
        if (f < 829 || f > 840) return;
        float[] r = sample(f, ROUTE);
        Matrix4f at = stage(r[1] + .36, 0, r[2] + .42);
        for (int i = 0; i < 9; i++) {
            float age = (f - 829 - i % 5) / 8;
            if (age < 0 || age > 1) continue;
            float width = .85f * (1 - age);
            box(
                    at,
                    age * 7 * (float) Math.cos(i * 4),
                    age * (i - 5),
                    i % 3,
                    width,
                    width,
                    width,
                    0xf1fbff);
        }
    }

    private void scene(WorldRenderContext context) {
        chicken(-1.95f, 6.6f);
        chicken(-.43f, 6.6f);

        if (!Stage.takeNamed("w09_clean")) {
            pins();
            burst(756, sample(756, LEAD), 45, false);
            burst(784, sample(784, LEAD), 0, true);
        }
        fighter(context, sample(f, ROUTE), SWORD);
    }
}
