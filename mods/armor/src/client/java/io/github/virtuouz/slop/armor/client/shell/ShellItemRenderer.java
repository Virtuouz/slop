package io.github.virtuouz.slop.armor.client.shell;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.virtuouz.slop.armor.impl.shell.ShellArmor;
import net.fabricmc.fabric.api.client.rendering.v1.BuiltinItemRendererRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** The item of a piece is the piece itself, small. */
final class ShellItemRenderer implements BuiltinItemRendererRegistry.DynamicItemRenderer {
    // Straight limbs, for armor that nobody wears.
    private HumanoidModel<?> stand;

    /**
     * How a piece fills its slot.
     *
     * @param middle the height of its middle, in pixels down from the shoulders
     * @param size how much smaller than worn
     */
    private record Fit(float middle, float size) {}

    private static Fit fit(ShellArmor piece) {
        return switch (piece.getType()) {
            case HELMET -> new Fit(-6.5F, 0.95F);
            case CHESTPLATE -> new Fit(4.5F, 0.72F);
            case LEGGINGS -> new Fit(16, 0.95F);
            default -> new Fit(20.5F, 1.25F);
        };
    }

    @Override
    public void render(
            ItemStack stack,
            ItemDisplayContext context,
            PoseStack pose,
            MultiBufferSource buffers,
            int light,
            int overlay) {
        if (!(stack.getItem() instanceof ShellArmor piece)) {
            return;
        }
        if (stand == null) {
            stand =
                    new HumanoidModel<>(
                            Minecraft.getInstance()
                                    .getEntityModels()
                                    .bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR));
            // Else it counts as a child, which is drawn smaller and lower.
            stand.young = false;
        }
        Fit fit = fit(piece);
        pose.pushPose();
        pose.translate(0.5F, 0.5F, 0.5F);
        // The game's models hang head down and look the other way.
        pose.mulPose(Axis.ZP.rotationDegrees(180));
        pose.scale(fit.size, fit.size, fit.size);
        pose.translate(0, -fit.middle / 16, 0);
        ShellRenderer.item(pose, buffers, stack, piece, light, stand);
        pose.popPose();
    }
}
