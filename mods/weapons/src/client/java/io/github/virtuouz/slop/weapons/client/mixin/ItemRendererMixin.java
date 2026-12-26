package io.github.virtuouz.slop.weapons.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.virtuouz.slop.weapons.client.WeaponModel;
import io.github.virtuouz.slop.weapons.client.WeaponModels;
import io.github.virtuouz.slop.weapons.impl.WeaponItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Every place that draws a weapon asks here for its model: hands, slots, the ground, frames. */
@Mixin(ItemRenderer.class)
abstract class ItemRendererMixin {
    @ModifyReturnValue(method = "getModel", at = @At("RETURN"))
    private BakedModel slop_weapons$look(BakedModel model, ItemStack stack) {
        return stack.getItem() instanceof WeaponItem ? WeaponModels.of(stack, model) : model;
    }

    /** A slot of 16 pixels gets the icon drawn for it, or the big picture turns to mud. */
    @ModifyVariable(method = "render", at = @At("HEAD"), argsOnly = true)
    private BakedModel slop_weapons$icon(
            BakedModel model, ItemStack stack, ItemDisplayContext context) {
        return model instanceof WeaponModel weapon
                        && context == ItemDisplayContext.GUI
                        && Minecraft.getInstance().getWindow().getGuiScale() < 1.5
                ? weapon.icon()
                : model;
    }

    /** The light in a weapon is as bright at night as by day. */
    @WrapOperation(
            method = "renderQuadList",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lcom/mojang/blaze3d/vertex/VertexConsumer;putBulkData(Lcom/mojang/blaze3d/vertex/PoseStack$Pose;Lnet/minecraft/client/renderer/block/model/BakedQuad;FFFFII)V"))
    private void slop_weapons$glow(
            VertexConsumer buffer,
            PoseStack.Pose pose,
            BakedQuad quad,
            float red,
            float green,
            float blue,
            float alpha,
            int light,
            int overlay,
            Operation<Void> draw) {
        if (!(quad instanceof WeaponModel.GlowingQuad)) {
            draw.call(buffer, pose, quad, red, green, blue, alpha, light, overlay);
            return;
        }
        // Items are darker on the sides that face away from the light. This one faces it always.
        PoseStack.Pose lit = pose.copy();
        lit.normal()
                .rotation(
                        new Quaternionf()
                                .rotationTo(
                                        quad.getDirection().step(),
                                        RenderSystemAccessor.slop_weapons$lights()[0]));
        draw.call(buffer, lit, quad, red, green, blue, alpha, LightTexture.FULL_BRIGHT, overlay);
    }
}
