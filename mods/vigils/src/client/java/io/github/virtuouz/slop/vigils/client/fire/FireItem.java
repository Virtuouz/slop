package io.github.virtuouz.slop.vigils.client.fire;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.virtuouz.slop.vigils.fire.Stance;
import io.github.virtuouz.slop.vigils.fire.Vigil;
import net.fabricmc.fabric.api.client.rendering.v1.BuiltinItemRendererRegistry;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** The item is the campfire itself, so its flame moves there too. */
final class FireItem implements BuiltinItemRendererRegistry.DynamicItemRenderer {
    @Override
    public void render(
            ItemStack item,
            ItemDisplayContext where,
            PoseStack stack,
            MultiBufferSource buffers,
            int light,
            int overlay) {
        Stance stance = item.getOrDefault(Vigil.CLOSED, false) ? Stance.CLOSED : Stance.OPEN;
        stack.pushPose();
        stack.translate(0.5, 0, 0.5);
        // The viewer is far out along the screen, wherever the item is turned to.
        Vector3f eye =
                new Matrix4f(stack.last().pose())
                        .invert()
                        .transformDirection(new Vector3f(0, 0, 1))
                        .normalize(20);
        FireRenderer.draw(
                stack,
                buffers,
                light,
                stance,
                stance,
                1,
                true,
                eye,
                0,
                1,
                where != ItemDisplayContext.GUI);
        stack.popPose();
    }
}
