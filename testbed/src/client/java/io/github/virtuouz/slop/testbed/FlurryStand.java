package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.combat.impl.pose.Limb;
import java.util.Map;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.renderer.LightTexture;

final class FlurryStand {
    private static final Map<String, Integer> RUNNER =
            Map.of(
                    "head", 0x562069, "chest", 0x211834, "arm_r", 0x352350, "arm_l", 0x271944,
                    "leg_r", 0xc58fb2, "leg_l", 0xc58fb2, "foot_r", 0x311646, "foot_l", 0x311646);
    private static final Map<String, Integer> KNIGHT =
            Map.of(
                    "head", 0x141126, "chest", 0x221935, "arm_r", 0x302847, "arm_l", 0x302847,
                    "leg_r", 0x221e30, "leg_l", 0x221e30, "foot_r", 0x171323, "foot_l", 0x171323);
    private static final PropMesh COAT = new PropMesh();
    private static final PropMesh HAIR = new PropMesh();

    static {
        for (int i = -3; i <= 3; i++) {
            HAIR.box(i % 2 == 0 ? 0x411356 : 0x681c77, i, -4, 4.2, 1, 8 - Math.abs(i), .8);
        }
        HAIR.box(0x31103e, 0, -1.7, 4.4, 8.3, 1.4, .7);
        COAT.box(0x160f2e, 0, 5, 2.4, 8.4, 10, 1);
        COAT.box(0x72153f, 0, 9, 0, 8.5, 2, 5);
        COAT.box(0x932050, 0, 4, 3, 2, 6, .5);
        COAT.box(0xe5c9ff, 0, 4, 3.1, 4, 1, .5);
    }

    static void draw(WorldRenderContext context, FigureStand stand, float frame) {
        var eye = context.camera().getPosition();
        var stack = context.matrixStack();
        stack.pushPose();
        stack.translate(-eye.x, -60 - eye.y, -eye.z);
        stack.scale(.9375f, -.9375f, -.9375f);
        var knight = SecondFlurry.pose(frame, true);
        stand.body(context, knight, KNIGHT);
        mount(context, knight.get("head"), PropModels.MASK, 1);
        mount(context, knight.get("chest"), PropModels.MAIL, 1);
        mount(context, knight.get("blade_r"), PropModels.SCYTHE, .88f);
        mount(context, knight.get("jaw_r"), PropModels.JAWS, 1.32f);
        mount(context, knight.get("jaw_l"), PropModels.JAWS, 1.32f);
        var runner = SecondFlurry.pose(frame, false);
        stand.body(context, runner, RUNNER);
        mount(context, runner.get("head"), HAIR, 1);
        mount(context, runner.get("chest"), COAT, 1);
        mount(context, runner.get("blade_r"), PropModels.ARC, 1);
        mount(context, runner.get("blade_l"), PropModels.ARC, 1);
        mount(context, runner.get("warm"), PropModels.WAND, 1);
        stack.popPose();
    }

    private static void mount(WorldRenderContext context, Limb joint, PropMesh mesh, float scale) {
        var stack = context.matrixStack();
        FigureStand.pivot(stack, joint);
        stack.scale(scale, scale, scale);
        mesh.draw(stack, context.consumers(), LightTexture.FULL_BRIGHT);
        stack.popPose();
    }
}
