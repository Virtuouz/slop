package io.github.virtuouz.slop.testbed;

import static io.github.virtuouz.slop.testbed.TerraceMotion.arc;
import static io.github.virtuouz.slop.testbed.TerraceMotion.root;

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
final class TerraceEntry {
    private static float rad(float angle) {
        return (float) Math.toRadians(angle);
    }

    private final WorldRenderContext context;
    private final Matrix4f matrix;

    private final float f;

    private TerraceEntry(WorldRenderContext context, float frame) {
        this.context = context;
        f = frame;
        Vec3 eye = context.camera().getPosition();
        matrix =
                new Matrix4f(context.matrixStack().last().pose())
                        .translate((float) -eye.x, (float) -eye.y, (float) -eye.z);
    }

    static void draw(WorldRenderContext context) {
        float frame = Stage.frameOf("w01");
        if (frame >= 0) new TerraceEntry(context, frame).scene();
    }

    private static final int[][] FACES = {
        {0, 1, 3, 2}, {4, 5, 7, 6}, {0, 2, 6, 4}, {1, 3, 7, 5}, {0, 1, 5, 4}, {2, 3, 7, 6}
    };
    private static final int[] SHADE = {82, 96, 76, 86, 100, 66};

    // Model space for all three stand-ins. One unit is a skin pixel.
    private void box(Matrix4f at, float x, float y, float z, float w, float h, float d, int rgb) {
        Matrix4f m = new Matrix4f(at).translate(x - w / 2, y - h / 2, z - d / 2).scale(w, h, d);
        VertexConsumer vertices = context.consumers().getBuffer(RenderType.debugQuads());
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

    private void fighter() {
        Vec3 p = root(f);
        Matrix4f m = stage(p.x, p.y + 60, -p.z).rotateY(rad(TerraceMotion.facing(f)));
        Stance pose = TerraceMotion.pose(f);
        Quaternionf weapon = pose.main().weapon();
        var body = pose.solve(1, false, TerraceMotion.braced(f));
        limb(m, body.mainLeg(), 0, 0x202331, 0x101627);
        limb(m, body.otherLeg(), 0, 0x191e29, 0x101627);
        limb(m, body.main(), -1, 0x171a28, 0xe9d4cd);
        limb(m, body.other(), 1, 0x161925, 0xe9d4cd);
        Matrix4f coat = new Matrix4f(m).translate(body.neck()).rotate(body.chest());
        box(coat, 0, 6, 0, 8, 12, 4, 0x111721);
        box(coat, 0, 10, 0, 8.2f, 1, 4.2f, 0x218aa3);
        Matrix4f caseAt = new Matrix4f(coat).translate(0, 6, 4).rotateZ(-.77f);
        box(caseAt, 0, 0, 0, 4, 15, 3, 0x87352a);
        box(caseAt, 0, -7, 0, 4.4f, 2, 3.5f, 0xb8c6dc);
        box(caseAt, 0, 10, 0, 1.6f, 6, 1.6f, 0x5e392e);
        box(caseAt, 0, 13, 0, 2, 1, 2, 0xdfb765);
        box(coat, 5, 13, 2, 2, 9, 2, 0x70cbdc);
        box(coat, 5, 10, 2, 3, 2, 3, 0xffcb62);
        Matrix4f hair =
                new Matrix4f(m)
                        .translate(body.neck())
                        .rotate(body.head())
                        .rotateZ(rad(8 * arc(f, 16, 36)));
        box(hair, 0, -4, 0, 8.8f, 8, 8.8f, 0x768dab);
        box(hair, 0, -3, -4, 6, 5, 1, 0xe0c7bc);
        for (int i = -3; i <= 3; i += 2) {
            box(hair, i, -5, 3, 2, 8 + (i & 2), 3, 0x859bbb);
            if (i == -1 || i == 3) box(hair, i - 1, -3.5f, -4.5f, 1, 1, .3f, 0x293150);
            box(hair, i, -6, -4.4f, 2, 3 + (i & 2), .8f, 0x7285a9);
        }
        for (int i = -3; i <= 3; i += 2) {
            box(hair, i, -5 + (i & 2), 4.55f, 1.15f, 4, .4f, 0x788bb2);
            box(hair, i, -8, 1, 1.8f, 1.1f, 4, 0x8c9fc5);
        }
        box(hair, -3, 1, 5, 2, 7, 2, 0x9bafca);
        Matrix4f sword =
                new Matrix4f(m)
                        .translate(body.main().point(new Vector3f(-1, 9, 0)))
                        .rotate(weapon)
                        .rotateZ(rad(52 * Math.clamp((f - 63) / 11, 0, 1) - 9 * arc(f, -5, 23)));

        var poseStack = new com.mojang.blaze3d.vertex.PoseStack();
        poseStack.mulPose(sword.rotateX(rad(90)).rotateY(rad(90)).scale(15));
        PropModels.GREAT.draw(poseStack, context.consumers(), 0x00e000e0);
    }

    private void pulse(int frame, float x, float y, float angle, int duration) {
        float age = f - frame;
        if (age < 0 || age > 22) return;
        Matrix4f m = stage(x, 1, 6.05).translate(0, y, 0);
        if (age < duration) {
            Matrix4f flash = new Matrix4f(m).rotateZ(-rad(angle));
            float length = (frame == 52 ? 26 : frame == 50 ? 9 : 20) * arc(age + .55f, 0, duration);
            for (int i = 0; i < 5; i++) {
                float width = 1 - i * .18f;
                box(flash, 0, 0, 0, length * width, .35f + i * .5f, .5f + i * .05f, 0xff7036);
                box(
                        flash,
                        0,
                        0,
                        .46f,
                        length * width * .84f,
                        .19f + i * .29f,
                        .3f + i * .05f,
                        0xffffff);
            }
            for (int side : new int[] {-1, 1}) {
                Matrix4f spark = new Matrix4f(m).rotateZ(rad(32 + side * 7));
                box(spark, side * (3 + age * 1.6f), 0, 0, 3, .17f, .2f, 0xffb57d);
            }
        }
        Random random = new Random(frame);
        for (int i = 0; i < 10; i++) {
            float dx = random.nextFloat() - .5f,
                    dz = random.nextFloat() - .5f,
                    v = random.nextFloat();
            box(
                    m,
                    dx * age * 1.25f,
                    age * (.065f * age - v * 1.8f),
                    dz * age,
                    .72f,
                    .72f,
                    .72f,
                    0x941426);
        }
    }

    private void scene() {
        fighter();
        if (Stage.takeNamed("w01_clean")) return;
        for (int i = 0; i < 10; i++) {
            float age = f - 2 * i;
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
        pulse(50, -.15f, -5, 25, 5);
        pulse(52, -.09f, -4, 25, 4);
        pulse(61, .46f, 2, 35, 4);
        pulse(65, .59f, -4, -10, 7);
    }
}
