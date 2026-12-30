// A SKETCH for #873, see docs/weapon-models-3d.md. Not in a source set, never compiled, not wired
// in.
package io.github.virtuouz.slop.weapons.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.virtuouz.slop.weapons.impl.look.WeaponGeometry;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * Draws a weapon's real model where the game would draw its item model.
 *
 * <p>THE HOOK. ItemRendererMixin already swaps the model in {@code getModel}. Beside it, at the
 * head of {@code ItemRenderer.render(ItemStack, ItemDisplayContext, boolean leftHand, PoseStack,
 * MultiBufferSource, int light, int overlay, BakedModel)}:
 *
 * <pre>
 * if (model instanceof WeaponModel weapon && weapon.whole().isPresent() && context != GUI) {
 *     poseStack.pushPose();
 *     weapon.getTransforms().getTransform(context).apply(leftHand, poseStack);
 *     WeaponBoxes.draw(weapon.whole().get(), stack, poseStack, buffers, light);
 *     poseStack.popPose();
 *     ci.cancel();
 * }
 * </pre>
 *
 * So hands in both views, the ground, frames and heads take the model, and a slot keeps the flat
 * picture (the model's file of that name, baked by the art script). WeaponModel.held already moves
 * the grip into the hand and applies size; with a model the grip is the origin, so only the
 * rotation and scale of the transform remain and the 45 degrees of a corner-to-corner picture are
 * taken out once, here.
 */
final class WeaponBoxes {
    private WeaponBoxes() {}

    static void draw(
            WeaponGeometry.Whole whole,
            ItemStack stack,
            PoseStack pose,
            MultiBufferSource buffers,
            int light) {
        // A texture per part, cut out, lit like an entity: no sorting, no translucency.
        for (WeaponGeometry.Layer layer : whole.layers()) {
            RenderType type = RenderType.entityCutout(layer.texture());
            VertexConsumer out =
                    ItemRenderer.getFoilBufferDirect(buffers, type, true, stack.hasFoil());
            put(out, pose.last(), layer.quads(), light);
            // Light, flame: full bright, as GlowingQuad is today.
            put(out, pose.last(), layer.glowing(), LightTexture.FULL_BRIGHT);
        }
    }

    /** Eight floats a corner: place, normal, texture. Four corners a quad. */
    private static void put(VertexConsumer out, PoseStack.Pose pose, float[] quads, int light) {
        for (int i = 0; i < quads.length; i += 8) {
            out.addVertex(pose, quads[i], quads[i + 1], quads[i + 2])
                    .setColor(-1)
                    .setUv(quads[i + 6], quads[i + 7])
                    .setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(light)
                    .setNormal(pose, quads[i + 3], quads[i + 4], quads[i + 5]);
        }
    }

    // BladeModel, for Slop Combat's poses: outline() and edge() come from the sockets and the
    // boxes' reach instead of from the picture's pixels. Outline.length is |tip - grip|, its back
    // the largest x of the boxes at each y. The server never reads a model: the art script writes
    // the same numbers to data/<pack>/slop_combat/calibration/<id>.json.
}
