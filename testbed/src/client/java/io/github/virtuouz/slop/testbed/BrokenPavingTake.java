package io.github.virtuouz.slop.testbed;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.virtuouz.slop.combat.client.pose.Bending;
import io.github.virtuouz.slop.combat.impl.pose.Bend;
import io.github.virtuouz.slop.combat.impl.pose.Limb;
import io.github.virtuouz.slop.combat.impl.pose.Skeleton;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.level.block.Blocks;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Two wide players on the stage clock. No entities or changes to the court. */
final class BrokenPavingTake {
    private static final ModelPart MODEL =
            PlayerModel.createMesh(CubeDeformation.NONE, false).getRoot().bake(64, 64);
    private static final int LIGHT = LightTexture.FULL_BRIGHT;
    private final PoseStack stack;
    private final MultiBufferSource buffers;

    private BrokenPavingTake(WorldRenderContext context) {
        stack = context.matrixStack();
        buffers = context.consumers();
    }

    static void draw(WorldRenderContext context) {
        int index = Stage.frameFor("s13");
        if (index < 0) return;
        int f = 1177 + index;
        var stand = new BrokenPavingTake(context);
        var eye = context.camera().getPosition();
        var stack = stand.stack;
        stack.pushPose();
        stack.translate(-eye.x, 80 - eye.y, -eye.z);
        stand.player(true, f, -1);
        boolean clean = Stage.takeName().endsWith("-clean");
        boolean hidden = false;
        for (var slip : BrokenPaving.SLIPS) {
            hidden |= slip.hidden(f);
            if (!clean && slip.visible(f)) stand.player(false, slip.leave(), f - slip.echo());
        }
        if (!hidden) stand.player(false, f, -1);
        if (!clean) stand.effects(f);
        stack.popPose();
    }

    private static float radians(double degrees) {
        return (float) Math.toRadians(degrees);
    }

    private static Vector3f v(double x, double y, double z) {
        return new Vector3f((float) x, (float) y, (float) z);
    }

    private void pivot(Vector3f at, Quaternionf turn) {
        stack.pushPose();
        stack.translate(at.x / 16, at.y / 16, at.z / 16);
        stack.mulPose(turn);
    }

    private void part(String name, Limb joint, String skin, int tint) {
        pivot(joint.at(), joint.turn());
        var model = MODEL.getChild(name);
        model.setPos(0, 0, 0);
        Bending.set(model, joint.bend());
        var type =
                skin.equals("grain")
                        ? RenderType.entityTranslucentEmissive(PropMesh.texture(skin))
                        : RenderType.entityTranslucent(PropMesh.texture(skin));
        if (name.equals("cloak")) stack.scale(.78f, .74f, 1);
        model.render(stack, buffers.getBuffer(type), LIGHT, OverlayTexture.NO_OVERLAY, tint);
        stack.popPose();
    }

    private void prop(PropMesh mesh, Vector3f point, Quaternionf turn) {
        pivot(point, turn);
        mesh.draw(stack, buffers, LIGHT);
        stack.popPose();
    }

    private void player(boolean knight, int frame, int age) {
        double[] k = BrokenPaving.sample(knight, frame);
        boolean echo = age >= 0;
        String skin = knight ? "knight" : "runner";
        int tint = knight ? 0xffaaa0d5 : 0xff9682cc;
        if (echo) {
            skin = "grain";
            int grey = Math.clamp((age - 2) * 44, 12, 255);
            int alpha = Math.clamp(235 - age * 4, 0, 255);
            tint = (alpha << 24) | (grey * 7 / 10 << 16) | (grey * 7 / 10 << 8) | grey;
        }
        stack.pushPose();
        stack.translate(k[1], knight ? k[2] : 0, knight ? k[3] : k[2]);
        float size = .9375f;
        stack.scale(knight ? size : -size, -size, knight ? -size : size);
        stack.mulPose(new Quaternionf().rotateY(radians(knight ? -k[4] : k[3])));
        double lean = knight ? k[5] : k[6], bank = knight ? -k[6] : -.53 * k[5];
        double height = knight ? k[7] : k[4];
        double trail = knight ? 0 : k[9];
        int direction = frame > 1243 ? -1 : 1;
        var hips = v(0, -height, 0);
        var chest =
                new Quaternionf()
                        .rotateZ(radians(bank))
                        .rotateX(radians(knight ? lean : lean * .72));
        var neck = chest.transform(v(0, -12, 0)).add(hips);
        var gaze = new Quaternionf().rotateZ(radians(bank * .36)).rotateX(radians(lean * .34));
        part("body", new Limb(neck, chest, Bend.NONE), skin, tint);
        part("head", new Limb(neck, gaze, Bend.NONE), skin, tint);
        if (knight) {
            prop(PropModels.MASK, neck, gaze);
            prop(PropModels.MAIL, neck, chest);
        } else if (!echo) {
            var cape = new Quaternionf().rotateZ(radians(bank * .6)).rotateX(radians(k[10]));
            part(
                    "cloak",
                    new Limb(chest.transform(v(0, 0, 3)).add(neck), cape, Bend.NONE),
                    "mantle",
                    tint);
        }
        for (int side : new int[] {-1, 1}) {
            String prefix = side < 0 ? "right_" : "left_";
            double tuck = knight ? k[12] : 0;
            double stride = knight ? side * 3 : k[side < 0 ? 7 : 8];
            double spread = knight ? 5 : 3 + trail * (side == direction ? 6 : 3);
            double lift =
                    knight
                            ? tuck * (side < 0 ? .95 : .53)
                            : Math.max(0, 3 - Math.abs(stride)) * trail;
            var boot = v(side * spread, -lift, -stride + tuck * .8);
            var leg =
                    Limb.reach(
                            v(side * 1.9, -height, 0), boot, 12, 6, false, v(side * .35, 0, -1), 0);
            part(prefix + "leg", leg, skin, tint);
            var shoulder = chest.transform(v(side * 5, 2, 0)).add(neck);
            var reach =
                    knight
                            ? (side < 0 ? v(k[9], k[10], k[11]) : v(5, 3, 5))
                            : v(side * 1.3 + direction * trail * 3, 8 - 5 * trail, -1 + 7 * trail);
            var arm =
                    Limb.reach(
                            shoulder,
                            new Vector3f(shoulder).add(reach),
                            Skeleton.ARM,
                            4,
                            true,
                            v(side, .4, 1),
                            side);
            part(prefix + "arm", arm, skin, tint);
            if (echo) continue;
            var fist = Skeleton.fist(arm, side);
            if (knight) {
                double orbit = (frame - 1193) * .12 + side;
                prop(
                        PropModels.JAWS,
                        v(
                                side * (19 + 4 * Math.sin(orbit)),
                                -height - 8 + 7 * Math.cos(orbit),
                                6 * Math.sin(orbit)),
                        new Quaternionf().rotateY(radians(side * 22)));
                if (side > 0) continue;
                var shaft = new Quaternionf().rotateZ(radians(180 + k[8]));
                // Let the hand slide up the planted pole as the chest unfolds.
                double plant =
                        Math.clamp((frame - 1216) / 2., 0, 1)
                                * Math.clamp((1265 - frame) / 7., 0, 1);
                double slide = plant == 0 ? 0 : plant * (fist.y / Math.cos(radians(k[8])) - 24);
                prop(PropModels.SCYTHE, shaft.transform(v(0, slide, 0)).add(fist), shaft);
                for (int pulse = -1; pulse <= 1; pulse++) {
                    prop(GLINT, shaft.transform(v(0, slide + pulse * 13, 0)).add(fist), shaft);
                }
            } else {
                var edge =
                        new Quaternionf()
                                .rotationTo(
                                        v(0, 1, 0),
                                        v(
                                                        side * .12 + direction * trail * .68,
                                                        .56 - .38 * trail,
                                                        .95 - .45 * trail)
                                                .normalize());
                prop(PropModels.ARC, fist, edge);
                if (side > 0) prop(SPARK, edge.transform(v(4, 24, 0)).add(fist), edge);
            }
        }
        stack.popPose();
    }

    // World marks for X07. Keep the wake off the moving hand.
    private static final PropMesh GLINT = new PropMesh();
    private static final PropMesh BRUSH = new PropMesh();
    private static final PropMesh SPARK = new PropMesh();
    private static final PropMesh CHIP = new PropMesh();

    static {
        GLINT.glow(0xffdcefff, 0, 0, 0, 9);
        GLINT.glow(0x88bddbff, 0, 0, 0, 16);
        SPARK.box(0xfffff5cc, 0, 0, 0, 1, 1, 1);
        SPARK.glow(0xffffefcb, 0, 0, 0, 6);
        SPARK.glow(0x99ffeedd, 0, 0, 0, 11);
        BRUSH.box(0xfffff2dd, 0, 0, 0, 2, 6, 1);
        BRUSH.glow(0xecfff3ff, 0, 0, 0, 11);
        CHIP.box(0x443057, 0, 0, 0, 2, 2, 2);
    }

    private void wake(int frame) {
        if (frame >= 1193 && frame <= 1202) {
            for (int i = 0; i < 36; i++) {
                if (i > (frame - 1192) * 12 || i % 11 < (frame - 1199) * 3) continue;
                double angle = (i - 13) * .05;
                for (int j = 0; j < 3; j++) {
                    if (j == 2 && i % 9 < 3) continue;
                    double r = 4.2 + j * .21 + .03 * Math.sin(i * 7 + j);
                    stack.pushPose();
                    stack.translate(.67 - r * Math.cos(angle), 2.7 + r * Math.sin(angle), 8.3);
                    stack.mulPose(new Quaternionf().rotateZ((float) -angle));
                    float width = j == 0 ? 2.6f : 1.1f;
                    stack.scale(width, 1, width);
                    BRUSH.draw(stack, buffers, LIGHT);
                    stack.popPose();
                }
            }
        }
        if (frame < 1218 || frame >= 1258) return;
        for (int i = 0; i < 54; i++) {
            double u = (frame - 1218 - i % 6) / (16. + i % 20);
            if (u < 0 || u >= 1) continue;
            double r = .4 + i % 9 * .2 + u;
            stack.pushPose();
            stack.translate(
                    r * Math.cos(i * 2.4),
                    4 * u * (1 - u) * (.7 + i % 7 * .24),
                    4 + r * Math.sin(i * 2.4));
            stack.mulPose(new Quaternionf().rotateX((float) (u * 7)).rotateZ(i));
            float size = (float) ((1 - u) * 1.35);
            stack.scale(size, size, size);
            CHIP.draw(stack, buffers, LIGHT);
            stack.popPose();
        }
    }

    private void effects(int frame) {
        wake(frame);
        int[][] stones = {
            {-1, 3}, {0, 3}, {2, 4}, {-2, 5}, {1, 5}, {-2, 6}, {-2, 3}, {1, 3}, {-1, 5}
        };
        for (int i = 0; i < stones.length; i++) {
            double rise = BrokenPaving.heave(frame, i);
            if (rise <= 0) continue;
            stack.pushPose();
            stack.translate(stones[i][0] + .5, rise - .5, stones[i][1] + .5);
            stack.mulPose(
                    new Quaternionf()
                            .rotateX(radians(rise * (i % 2 == 0 ? 21 : -18)))
                            .rotateZ(radians(rise * (i % 3 - 1) * 16)));
            stack.translate(-.5, -.5, -.5);
            var block = i % 3 == 0 ? Blocks.STONE_BRICKS : Blocks.COBBLED_DEEPSLATE;
            Minecraft.getInstance()
                    .getBlockRenderer()
                    .renderSingleBlock(
                            block.defaultBlockState(),
                            stack,
                            buffers,
                            LIGHT,
                            OverlayTexture.NO_OVERLAY);
            stack.popPose();
        }
    }
}
