package io.github.virtuouz.slop.testbed;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import io.github.virtuouz.slop.combat.client.pose.Bending;
import io.github.virtuouz.slop.combat.impl.pose.Bend;
import io.github.virtuouz.slop.combat.impl.pose.Limb;
import io.github.virtuouz.slop.combat.impl.pose.Skeleton;
import java.util.Random;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** The scythe arrival. Times are thirtieths of a second, distances in blocks. */
final class Arrival {
    // Orbit, elevation, height, depth to eyes, eye mark in a 320 by 240 finder.
    private static final double[][] LENS = {
        {0, -49, 24, .52, 6.4, 163, 130}, {2, -48, 24, .52, 6.2, 168, 130},
        {3, -46, 23, .5, 5.3, 194, 146}, {4, -42, 22, .46, 4.4, 237, 157},
        {5, -36, 20, .44, 3.9, 226, 154}, {6, -29, 19, .42, 3.6, 208, 146},
        {7, -22, 18, .42, 3.65, 201, 140}, {8, -14, 18, .4, 4.1, 192, 136},
        {10, 2, 18, .35, 4.5, 179, 124}, {12, 14, 20, .32, 4.7, 167, 119},
        {14, 19, 22, .33, 4.9, 167, 125}, {17, 18, 24, .35, 5.15, 162, 119},
        {21, 12, 28, .37, 5.55, 149, 114}, {25, 5, 29, .4, 5.65, 149, 122},
        {29, 0, 29, .4, 5.6, 151, 123}, {30, -1, 28, .4, 5.4, 151, 127},
        {31, -2, 25, .55, 4.9, 151, 144}, {32, -2, 20, .77, 4.4, 154, 166},
        {33, -1, 14, 1.07, 4, 155, 160}, {34, 0, 15, .95, 3.85, 157, 145},
        {36, 0, 15, .95, 3.8, 158, 136}, {42, 0, 15, .95, 3.78, 158, 130},
        {52, 0, 15, .95, 3.76, 158, 126}, {69, 0, 15, .95, 3.74, 158, 124},
        {76, 0, 15, .95, 3.72, 160, 124}, {80, 0, 15, .95, 3.71, 163, 124},
        {82, 0, 15, .95, 3.7, 172, 126}, {85, 0, 15, .95, 3.7, 159, 124},
        {88, 0, 16, .93, 3.72, 153, 117}, {91, 0, 19, .83, 3.76, 157, 115},
        {96, 0, 22, .72, 3.78, 158, 114}
    };

    // Grip from eye, angle to hook, tilt toward lens, edge roll.
    private static final double[][] HAFT = {
        {0, -.27, .05, -.3, 201, -50, 20}, {2, -.33, .02, -.25, 207, -32, 15},
        {3, -.55, -.05, -.2, 200, -12, 6}, {4, -.84, -.22, .05, 187, 0, -12},
        {5, -1, -.34, .27, 198, 26, -36}, {6, -.96, -.36, .31, 195, 51, -42},
        {7, -.8, -.39, .12, 175, 67, -30}, {8, -.51, -.52, .1, 134, 84, 22},
        {9, .04, -.46, .16, 22, 67, 43}, {10, .4, -.28, .18, 27, 51, 25},
        {11, .5, .02, .22, 36, 38, -12}, {12, .32, .08, .24, 57, 46, 4},
        {13, .08, .08, .29, 110, 50, 25}, {14, -.32, -.07, .31, 142, 39, 40},
        {15, -.48, -.31, .34, 166, 28, 46}, {16, -.53, -.53, .34, 179, 20, 43},
        {17, -.52, -.62, .32, 186, 16, 33}, {19, -.43, -.71, .32, 202, 13, 20},
        {22, -.34, -.74, .37, 211, 16, 4}, {26, -.31, -.72, .4, 219, 22, -12},
        {29, -.3, -.7, .42, 224, 24, -15}, {31, -.31, -.66, .42, 227, 31, -18},
        {33, -.08, -.52, .53, 230, 30, -19}, {35, -.04, -.58, .54, 230, 22, -13},
        {42, .01, -.68, .51, 230, 17, -35}, {54, .02, -.71, .52, 230, 16, -37},
        {69, .03, -.73, .52, 230, 16, -37}, {76, -.04, -.73, .5, 230, 17, -30},
        {79, -.29, -.75, .44, 237, 24, -5}, {80, -.25, -.68, .47, 273, 40, 0},
        {81, -.1, -.58, .45, 343, 12, 12}, {82, .12, -.49, .35, 378, 3, 30},
        {83, .21, -.45, .05, 380, -44, 48}, {84, .26, -.42, -.31, 382, -78, 60},
        {85, .18, -.31, -.47, 390, -53, 66}, {86, .01, -.25, -.44, 382, -15, 78},
        {87, -.21, -.24, -.28, 389, 18, 103}, {88, -.38, -.26, .1, 405, 26, 145},
        {89, -.42, -.25, .38, 413, 17, 193}, {90, -.39, -.21, .42, 411, 16, 190},
        {91, -.36, -.12, .42, 392, 21, 176}, {92, -.35, .01, .4, 357, 51, 178},
        {93, -.36, .11, .34, 301, 84, 182}, {94, -.32, .12, .32, 181, 34, 153},
        {95, -.32, .14, .31, 160, 11, 144}, {96, -.32, .19, .29, 134, -8, 122},
        {97, -.78, -.16, .18, 174, 11, 110}
    };

    // Chest yaw, lean, bank, gaze yaw, nod, then thigh and knee for each leg.
    private static final double[][] BODY = {
        {0, 55, 32, -12, 25, 22, -106, 64, -85, 37},
        {2, 65, 39, -15, 37, 16, -105, 65, -75, 35},
        {4, 81, 79, -13, 34, 9, 35, 42, 62, 25},
        {6, 70, 69, -15, 29, 1, 49, 45, 21, 69},
        {8, 118, 36, -16, 78, -5, -4, 72, -59, 104},
        {10, 190, -10, -8, 156, -20, -45, 66, -87, 116},
        {12, 239, -32, 9, 267, -24, -74, 98, -62, 103},
        {14, 300, -15, 21, 332, 7, -112, 130, -47, 80},
        {16, 339, 7, 22, 364, 13, -102, 132, 12, 64},
        {20, 381, 32, 9, 378, 20, -112, 126, 24, 72},
        {26, 390, 36, 3, 375, 23, -118, 123, 12, 80},
        {30, 383, 41, 4, 371, 29, -108, 125, 5, 78},
        {33, 378, 52, 11, 370, 43, -81, 120, -66, 83},
        {35, 381, 41, 13, 372, 29, -62, 102, -58, 68},
        {42, 385, 30, 12, 372, 15, -50, 82, -46, 51},
        {56, 387, 24, 11, 369, 9, -47, 74, -41, 46},
        {69, 383, 21, 9, 365, 6, -44, 72, -36, 43},
        {76, 377, 19, 6, 369, 4, -44, 71, -33, 39},
        {80, 385, 27, 4, 385, 8, -68, 94, -34, 69},
        {81, 407, 31, 1, 410, 12, -86, 104, -29, 68},
        {82, 440, 36, -4, 445, 16, -91, 108, -12, 64},
        {83, 476, 28, -9, 488, 13, -84, 104, -7, 56},
        {84, 511, 19, -12, 527, 8, -74, 99, -5, 47},
        {85, 546, 13, -8, 562, 4, -64, 95, -9, 42},
        {86, 587, 11, -4, 608, 0, -62, 97, -15, 41},
        {87, 626, 9, -2, 648, -4, -67, 93, -14, 37},
        {88, 655, 7, 0, 686, -7, -59, 80, -10, 27},
        {90, 694, 6, 3, 718, -9, -42, 59, -8, 21},
        {92, 717, 4, 4, 720, -3, -28, 43, -6, 15},
        {96, 748, 11, 9, 732, 7, -53, 81, -14, 22},
        {97, 694, 44, -16, 703, 17, -87, 103, 21, 52}
    };

    private static double[] sample(double[][] keys, double t) {
        // The incoming pose belongs to the reverse angle, even on the half-frame clock.
        if (t < 97) t = Math.min(t, 96);
        int i = 1;
        while (i < keys.length - 1 && keys[i][0] < t) i++;
        double[] a = keys[i - 1], b = keys[i], result = a.clone();
        double u = Math.clamp((t - a[0]) / (b[0] - a[0]), 0, 1);
        for (int j = 0; j < a.length; j++) result[j] += u * (b[j] - a[j]);
        return result;
    }

    private static float rad(double a) {
        return (float) Math.toRadians(a);
    }

    // S004 starts on a cut. Never interpolate the two lenses.
    private static double[] lens(double frame) {
        return frame < 97 ? sample(LENS, frame) : new double[] {97, 0, -13, 2.72, 8.7, 145, 70};
    }

    private static Vec3 travel(double frame) {
        double u = Math.clamp(1 - frame / 17, 0, 1);
        return new Vec3(-5 * u * u, 0, -2 * u);
    }

    static Film.View view(double t) {
        double[] c = lens(t);
        Vec3 eye = new Vec3(0, c[3] + 100, c[4]).yRot(rad(c[1])).add(travel(t));
        return new Film.View(eye, eye.add(new Vec3(0, 0, -1).xRot(rad(-c[2])).yRot(rad(c[1]))));
    }

    private final double t;
    private final PoseStack stack = new PoseStack();
    private final BufferBuilder out =
            Tesselator.getInstance()
                    .begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
    private final Random random = new Random(1018);

    private Arrival(double time) {
        t = time;
    }

    static void render(WorldRenderContext context) {
        double time = Film.arrivalFrame();
        if (time < 0) return;
        var view = RenderSystem.getModelViewStack();
        view.pushMatrix();
        view.identity().mul(context.positionMatrix());
        RenderSystem.applyModelViewMatrix();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableDepthTest();
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        new Arrival(time).draw();
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
        view.popMatrix();
        RenderSystem.applyModelViewMatrix();
    }

    private void draw() {
        double[] c = lens(t);
        Vec3 camera = view(t).eye();
        stack.translate(-camera.x, 100 - camera.y, -camera.z);
        arena();
        if (t >= 97) runner();
        Vec3 offset = travel(t);
        stack.translate(offset.x, 0, offset.z);
        stack.mulPose(new Quaternionf().rotationY(rad(c[1])));
        Vec3 mark =
                new Vec3((c[5] - 160) * c[4] / 208, (120 - c[6]) * c[4] / 208, -c[4])
                        .xRot(rad(-c[2]))
                        .add(0, c[3], c[4]);
        stack.pushPose();
        stack.translate(mark.x, mark.y, mark.z);
        player(mark);
        heads();
        stack.popPose();
        if (!Film.cleanArrival) effects();
        BufferUploader.drawWithShader(out.buildOrThrow());
    }

    private static final int INK = 0x0b071b, STEEL = 0x211937, BONE = 0xc1abc7;
    private static final float UNIT = .9375f / 16;

    private void player(Vec3 mark) {
        var model =
                new PlayerModel<Player>(
                        Minecraft.getInstance().getEntityModels().bakeLayer(ModelLayers.PLAYER),
                        false);
        double[] h = sample(HAFT, t), b = sample(BODY, t);
        Quaternionf chest = new Quaternionf().rotationZYX(rad(-b[3]), rad(-b[1]), rad(b[2]));
        Quaternionf gaze = new Quaternionf().rotationYXZ(rad(-b[4]), rad(b[5]), rad(-b[3] * .5));
        Vector3f neck = gaze.transform(new Vector3f(0, 3, 4));
        Vector3f hips = chest.transform(new Vector3f(0, 12, 0)).add(neck);
        Vector3f goal = new Vector3f((float) h[1], (float) -h[2], (float) -h[3]).div(UNIT);
        stack.pushPose();
        stack.scale(UNIT, -UNIT, -UNIT);
        part(model.body, new Limb(neck, chest, Bend.NONE), INK);
        part(model.head, new Limb(neck, gaze, Bend.NONE), STEEL);
        stack.pushPose();
        move(neck, gaze);
        for (int i = -2; i <= 2; i++) {
            stack.pushPose();
            stack.mulPose(new Quaternionf().rotationZ(rad(9 * i)));
            box(i, -10, -.5, 1.6, 7 - Math.abs(i), 2, 0x120d23);
            box(i, -13, -.5, .8, 4 - Math.abs(i), 1, 0x251936);
            stack.popPose();
        }
        box(0, -5, -4.1, 8.6, 6, .4, INK);
        box(0, -2, -4.4, 7, 2, .6, 0x392944);
        for (int s : new int[] {-1, 1}) {
            box(s * 2, -3, -4.8, 1.6, .9, .4, s < 0 ? 0xff3454 : 0xffffff);
            glow(s * 2, -3, -5, 3, s < 0 ? 0xff1844 : 0xeeeaff);
            for (int i = 0; i < 4; i++) {
                box(s * (3.9 - i), -7 - i * .65, i - 2, 1.25, 4 + i, .95, 0x17102d);
            }
        }
        stack.popPose();
        Vector3f fist = goal;
        for (int side : new int[] {-1, 1}) {
            Vector3f shoulder = chest.transform(new Vector3f(side * 5, 2, 0)).add(neck);
            double[] free = sample(FREE, t);
            Vector3f target =
                    side < 0
                            ? goal
                            : new Vector3f((float) free[1], (float) free[2], (float) free[3]);
            Limb arm = Skeleton.arm(shoulder, target, new Vector3f(side, 1, .4f), side);
            part(side < 0 ? model.rightArm : model.leftArm, arm, 0x151027);
            if (side < 0) fist = Skeleton.fist(arm, side);
            stack.pushPose();
            move(shoulder, arm.turn());
            box(side, 0, 0, 5, 4.5, 5, STEEL);
            box(side * 2, -2, 1, 5, 2, 6, INK);
            box(side * 3, -3, 2, 3, 2, 5, 0x18132c);
            box(side * 4, -4, 3, 1.4, 3, 3, INK);
            box(side, 2, 0, 5.1, .6, 5.1, 0x594163);
            stack.popPose();

            int i = side < 0 ? 6 : 8;
            Quaternionf thigh =
                    new Quaternionf().rotationYXZ(rad(-b[1]), rad(b[i]), rad(-side * 10));
            Limb leg =
                    new Limb(
                            chest.transform(new Vector3f(2 * side, 0, 0)).add(hips),
                            thigh,
                            new Bend(rad(b[i + 1]), 6, 0));
            part(side < 0 ? model.rightLeg : model.leftLeg, leg, INK);
            stack.pushPose();
            move(leg.at(), thigh);
            box(0, 4, -2, 3, 2, .6, BONE);
            stack.translate(0, 6, 0);
            stack.mulPose(new Quaternionf().rotationX(rad(b[i + 1])));
            for (int j = 0; j < 2; j++) box(0, 2 + j, 0, 4.2, .5, 4.2, 0x69577f);
            box(0, 5, -.5, 4.3, 2, 5.1, 0x130f27);
            stack.popPose();
            stack.pushPose();
            move(hips, chest);
            stack.mulPose(
                    new Quaternionf()
                            .rotationZ(rad(-side * 24))
                            .rotateX(rad(40 + 12 * Math.sin(t * .19))));
            box(side * 3, 3, 2, 3, 9, 1, 0x170f2c);
            box(side * 4, 7, 2, 1, 5, 1, STEEL);
            stack.popPose();
        }
        stack.pushPose();
        move(neck, chest);
        for (int i = 0; i < 4; i++) box(0, 4 + i * 1.5, -2.1, 6 - i, .65, .5, 0x806581);
        stack.popPose();
        stack.popPose();
        stack.pushPose();
        double slide = .66 * Math.clamp((t - 87) / 4, 0, 1);
        if (t >= 97) {
            // The released pole is closer to the lens than its owner.
            stack.translate(-2.68, -.10, 2.1);
            stack.scale(1.78f, 1.22f, 1.22f);
        } else {
            Vec3 grip = new Vec3(fist.x * UNIT, -fist.y * UNIT, -fist.z * UNIT);
            stack.translate(grip.x, grip.y, grip.z);
            // Slide the shaft through the solved hand as the chest rises off the plant.
            double brace = Math.clamp(Math.min((t - 31) / 2, (80 - t) / 3), 0, 1);
            if (brace > 0) {
                Vec3 toTile =
                        new Vec3(-.74, .11, .13)
                                .yRot(rad(-lens(t)[1]))
                                .subtract(mark)
                                .subtract(grip);
                double angle = 360 + Math.toDegrees(Math.atan2(toTile.y, toTile.x));
                double tilt = Math.toDegrees(Math.atan2(toTile.z, toTile.horizontalDistance()));
                h[4] += brace * (angle - h[4]);
                h[5] += brace * (tilt - h[5]);
                slide = brace * (toTile.length() - .99);
            }
        }
        stack.mulPose(
                new Quaternionf()
                        .rotationZYX(
                                rad(h[4]),
                                rad(-h[5]),
                                rad(h[6] + 142 * Math.clamp((t - 12) / 8, 0, 1))));
        if (t < 97) stack.translate(slide, 0, 0);
        scythe();
        stack.popPose();
    }

    // Off hand from eyes in model pixels.
    private static final double[][] FREE = {
        {0, 6, 8, -4},
        {5, -11, 7, 5},
        {9, 3, 10, 6},
        {13, 5, 2, -2},
        {18, 5, 10, -5},
        {29, 3, 9, -6},
        {33, 3, 6, -6},
        {46, 2, 5, -5},
        {69, 1, 4, -5},
        {75, 0, 0, -6},
        {79, 6, 2, -5},
        {82, 8, 9, 0},
        {85, -5, 6, 9},
        {89, -7, 8, 1},
        {96, 7, 12, 2},
        {97, 9, 8, 5}
    };

    private void move(Vector3f p, Quaternionf q) {
        stack.translate(p.x, p.y, p.z);
        stack.mulPose(q);
    }

    private void part(ModelPart part, Limb limb, int color) {
        stack.pushPose();
        move(limb.at(), limb.turn());
        stack.scale(16, 16, 16);
        part.setPos(0, 0, 0);
        Bending.set(part, limb.bend());
        part.render(stack, out, 0, 0, 0xff000000 | color);
        stack.popPose();
    }

    private void scythe() {
        box(-.27, 0, 0, 2.94, .065, .065, INK);
        for (int i = -7; i <= 4; i++) {
            double x = i * .21;
            box(x, 0, 0, i == -6 ? .36 : .124, .076, .077, 0xf4ffff);
            glow(x, 0, .03, i == -6 ? .5 : .26, 0xcaffff);
        }
        box(-1.72, 0, 0, .16, .12, .11, STEEL);
        stack.translate(.99, 0, 0);
        stack.scale(.85f, .78f, .85f);
        stack.translate(-.99, 0, 0);
        for (int i = -5; i <= 12; i++) {
            double a = i * .115;
            double x = .99 - .78 * (1 - Math.cos(a)), y = .85 * Math.sin(a);
            stack.pushPose();
            stack.translate(x, y, 0);
            stack.mulPose(new Quaternionf().rotationZ((float) a));
            box(.04, 0, 0, .087 - i * .005, .116, .074, STEEL);
            box(-.038, 0, 0, .095 - i * .004, .117, .08, 0xffffff);
            glow(-.04, 0, .02, .21, 0xf1feff);
            stack.popPose();
        }
    }

    // Each head crosses the lens at its own depth.
    private static final double[][] JAWS = {
        {0, -2.4, .4, -.4, 2.4, .5, 0},
        {4, -2.9, .28, -1, 2.2, .25, -.6},
        {6, -2.9, 0, 0, 1.9, 1.95, .35},
        {7, -3, 0, 0, -.4, 2.3, 1.9},
        {9, -1, -.6, -1, -1.62, -.05, 2.82},
        {10, -.5, -.9, -1, -1.62, -.02, 2.74},
        {11, .1, -1, -1, -1.46, .1, 2.26},
        {13, .4, -1.3, -1, -1.46, .72, 1.43},
        {17, 1, -1.2, 0, -1.65, .7, .9},
        {23, 1.1, -1.2, 0, -1.55, -.1, .45},
        {29, 1.3, -.6, .1, -1.4, .1, .4},
        {33, 1.35, -.2, 0, -1.2, .4, 0},
        {45, 1.25, -.3, 0, -1.15, 0, 0},
        {64, 1.25, -.24, 0, -1.15, .08, 0},
        {80, .79, -.15, .05, -.91, .06, 0},
        {86, .9, -.03, .15, -.79, .05, .2},
        {96, 1.17, -.79, .18, -1.06, -.42, 0},
        {97, .65, -.48, -.35, -2.68, .08, 2.1}
    };

    private void heads() {
        double[] j = sample(JAWS, t);
        for (int i : new int[] {1, 4}) {
            stack.pushPose();
            stack.translate(j[i], j[i + 1] + .09 * Math.sin(t * .21 + i), j[i + 2]);
            stack.mulPose(
                    new Quaternionf()
                            .rotationYXZ(
                                    rad(
                                            i == 1
                                                    ? -36
                                                    : 18
                                                            + 45
                                                                    * Math.max(
                                                                            0,
                                                                            1
                                                                                    - Math.abs(
                                                                                                    t
                                                                                                            - 10)
                                                                                            / 5)),
                                    rad(8 * Math.sin(t * .31 + i)),
                                    rad(12 * Math.cos(t * .15 + i))));
            box(0, .08, 0, .56, .37, .57, 0x11102b);
            box(0, .2, .02, .59, .13, .6, 0x242043);
            box(0, 0, .28, .52, .15, .1, INK);
            for (int side : new int[] {-1, 1}) {
                box(side * .17, .08, .295, .15, .07, .04, 0x372759);
                box(side * .26, -.12, .08, .1, .22, .27, STEEL);
            }
            box(0, -.21, 0, .49, .1, .54, INK);
            for (int k = -2; k <= 2; k++) {
                box(k * .09, -.097, .244, .05, .07, .06, k % 2 == 0 ? BONE : 0x665588);
                box(k * .09, -.153, .244, .05, .05, .06, 0x756286);
            }
            stack.popPose();
        }
    }

    // One rear-view handle for S02. The second fighter waits on the pad.
    private void runner() {
        var model =
                new PlayerModel<Player>(
                        Minecraft.getInstance().getEntityModels().bakeLayer(ModelLayers.PLAYER),
                        false);
        stack.pushPose();
        stack.translate(-.58, 1.54, 3.82);
        stack.scale(-UNIT, -UNIT, UNIT);
        stack.mulPose(new Quaternionf().rotationY(rad(9)));
        Vector3f neck = new Vector3f(0, 0, 0);
        part(model.head, new Limb(neck, new Quaternionf().rotationX(rad(-8)), Bend.NONE), 0x421755);
        part(model.body, new Limb(neck, new Quaternionf(), Bend.NONE), INK);
        box(0, 5, 2.2, 6, 6, .5, 0x73214b);
        box(1, 5, 2.6, 4, 4, .5, 0x58bbda);
        box(-1, 6, 3, 3, 3, .5, BONE);
        for (int side : new int[] {-1, 1}) {
            Limb leg =
                    new Limb(
                            new Vector3f(side * 2, 12, 0),
                            new Quaternionf().rotationZ(rad(-side * 8)).rotateX(rad(side * 14)),
                            Bend.NONE);
            part(side < 0 ? model.rightLeg : model.leftLeg, leg, 0xad84ab);
            stack.pushPose();
            move(leg.at(), leg.turn());
            box(0, 10, 0, 4.2, 4, 4.2, INK);
            stack.popPose();
            Limb arm =
                    new Limb(
                            new Vector3f(side * 5, 2, 0),
                            new Quaternionf().rotationX(rad(14)),
                            Bend.NONE);
            part(side < 0 ? model.rightArm : model.leftArm, arm, STEEL);
            stack.pushPose();
            move(Skeleton.fist(arm, side), new Quaternionf().rotationX(rad(61)));
            box(0, 8, 0, 1, 21, 1.2, INK);
            box(side * .6, 9, 0, .3, 19, 1, 0x709aea);
            stack.popPose();
        }
        stack.translate(-3, 10, 3);
        stack.mulPose(new Quaternionf().rotationX(rad(60)));
        box(0, 7, 0, .9, 16, .9, 0x573274);
        box(0, 15, 0, 1, 1, 1, 0xffedde);
        glow(0, 15, 1, 4, 0xffdf99);
        stack.popPose();
    }

    private void arena() {
        // A faceted dome with streamers of lighter cloud.
        for (int i = 0; i < 192; i++) {
            for (int j = -2; j < 35; j++) {
                sky(i, j);
                sky(i + 1, j);
                sky(i + 1, j + 1);
                sky(i, j + 1);
            }
        }
        for (int i = 0; i < 1900; i++) {
            double a = random.nextDouble() * 6.28, y = random.nextDouble() * 36;
            double size = .055 + random.nextDouble() * .095;
            box(30 * Math.sin(a), y, 30 * Math.cos(a), size, size, size, 0xffdeff);
        }
        for (int i = 0; i < 48; i++) {
            stack.pushPose();
            stack.mulPose(new Quaternionf().rotationY(rad(7.5 * i + 7)));
            double height = i % 2 == 0 ? 11 + random.nextDouble() * 3 : 4;
            double w = i % 2 == 0 ? 1.35 : .7;
            box(0, height / 2, -19, w, height, w, 0x50365f);
            box(0, height, -19, w * 1.25, .52, w * 1.25, 0x593e6c);
            box(0, 1, -19, 2.6, 2, 1, 0x533c64);
            box(0, 2.2, -19, w + .48, .38, w + .48, 0x50365f);
            box(0, height - .38, -19, w + .12, .18, w + .12, 0x50365f);
            stack.popPose();
        }
        box(0, -.36, 0, 41, .54, 41, 0x231832);
        for (int i = -14; i <= 14; i++) {
            for (int j = -14; j <= 14; j++) {
                double r = Math.hypot(i, j);
                int color =
                        r > 4 && r < 5 || Math.abs(i) == 2 || Math.abs(j) == 2
                                ? 0x947caa
                                : 0x49335c;
                double rise = random.nextDouble() * (r < 3 && t >= 30 ? .12 : .008);
                box(i, rise - .06, j, .985, .12, .985, color + random.nextInt(15) * 0x010101);
                if (r < 5 || t >= 97 && r < 11) {
                    for (int a = 0; a < 34; a++) {
                        box(
                                i + random.nextDouble() * .8 - .4,
                                rise + .005,
                                j + random.nextDouble() * .8 - .4,
                                .16,
                                .012,
                                .13,
                                a % 16 == 0 ? 0x87bfea : 0x201432 + random.nextInt(45) * 0x010101);
                    }
                }
            }
        }
    }

    private void sky(int i, int j) {
        double a = i * Math.PI / 96, b = j * .048;
        double wave =
                Math.sin(a * 10 + 3 * b)
                        + .5 * Math.sin(a * 18 - 8 * b)
                        + .25 * Math.sin(a * 30 + 21 * b);
        int l = (int) Math.clamp(20 + 61 * b + wave * 23 + random.nextDouble() * 4, 0, 111);
        vertex(
                48 * Math.cos(b) * Math.sin(a),
                48 * Math.sin(b),
                48 * Math.cos(a) * Math.cos(b),
                0xff552878 + l * 0x010101);
    }

    private void effects() {
        if (t < 21) {
            for (int i = 0; i < 38; i++) {
                double x = (i < 23 ? 1.9 : 4.4) + random.nextDouble() * .94 - t * .32;
                double y = (i < 23 ? 5 : 3.9) + random.nextDouble() * .45 + t * .045;
                double w = .1 * (1 - t / 21);
                box(x, y, -1, w, w, w, 0xeaffff);
                glow(x, y, -.93, w * 4, 0xaaffea);
            }
            for (int i = 0; i < 155; i++) {
                double a = random.nextDouble() * 6.28;
                double x = 2 + Math.sin(a) * 2.2 - t * .32 + random.nextDouble() * .4;
                double y = 3.65 + Math.cos(a) * 1.3 + t * .075 + random.nextDouble() * .55;
                double size = .13 * random.nextDouble() * (1 - t / 21);
                box(x, y, -1, size, size, size, i % 3 == 0 ? 0x86baff : STEEL);
                if (i % 8 == 0) glow(x, y, -.91, size * 4, 0xbbffee);
            }
        }
        if (t >= 12 && t < 21) {
            for (int i = 0; i < 55; i++) {
                double x = i * .1;
                box(
                        2.8 + x - (t - 12) * .39,
                        6.1 + .48 * x - .04 * x * x,
                        -1,
                        .13,
                        (21 - t) * .045 * Math.sin(i * .057),
                        .04,
                        0xffeddb);
            }
        }
        if (t >= 30 && t < 79) {
            double age = (t - 30) / 49;
            for (int i = 0; i < 80; i++) {
                double v = random.nextDouble(),
                        x = (random.nextDouble() - .5) * (1.5 + 4 * Math.sqrt(age));
                double y = .08 + v * (.75 + age * 1.6);
                double z = random.nextDouble() * 1.3;
                if (i % 3 == 0) {
                    double lift = age * 7;
                    if (lift < 2) box(x, v * lift * (2 - lift), z, .09, .09, .09, 0x322142);
                } else {
                    double w = (.12 + .32 * v) * (1 - age);
                    quad(x, y, z, w, w, ((int) (95 * (1 - age)) << 24) | 0xaa82ba);
                }
            }
        }
    }

    private void glow(double x, double y, double z, double r, int color) {
        if (Film.cleanArrival) return;
        for (int i = 6; i > 0; i--)
            quad(x, y, z - .0001 * i, r * i / 3, r * i / 3, ((111 - i * 16) << 24) | color);
    }

    private void quad(double x, double y, double z, double w, double h, int c) {
        vertex(x - w / 2, y - h / 2, z, c);
        vertex(x + w / 2, y - h / 2, z, c);
        vertex(x + w / 2, y + h / 2, z, c);
        vertex(x - w / 2, y + h / 2, z, c);
    }

    private void box(double x, double y, double z, double w, double h, double d, int color) {
        int c = 0xff000000 | color;
        int shade = 0xff000000 | ((color & 0xfefefe) >> 1);
        quad(x, y, z + d / 2, w, h, c);
        quad(x, y, z - d / 2, w, h, c);
        for (int side = -1; side <= 1; side += 2) {
            double u = x + side * w / 2, v = y + side * h / 2;
            vertex(u, y - h / 2, z - d / 2, shade);
            vertex(u, y + h / 2, z - d / 2, shade);
            vertex(u, y + h / 2, z + d / 2, shade);
            vertex(u, y - h / 2, z + d / 2, shade);
            int top = side > 0 ? c : shade;
            vertex(x - w / 2, v, z - d / 2, top);
            vertex(x + w / 2, v, z - d / 2, top);
            vertex(x + w / 2, v, z + d / 2, top);
            vertex(x - w / 2, v, z + d / 2, top);
        }
    }

    private void vertex(double x, double y, double z, int c) {
        out.addVertex(stack.last().pose(), (float) x, (float) y, (float) z).setColor(c);
    }
}
