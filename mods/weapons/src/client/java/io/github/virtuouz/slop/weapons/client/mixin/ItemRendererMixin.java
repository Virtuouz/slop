package io.github.virtuouz.slop.weapons.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mojang.blaze3d.vertex.PoseStack;
import io.github.virtuouz.slop.weapons.client.WeaponModel;
import io.github.virtuouz.slop.weapons.client.WeaponModels;
import io.github.virtuouz.slop.weapons.impl.LooseBlade;
import io.github.virtuouz.slop.weapons.impl.WeaponItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Every place that draws a weapon asks here for its model: hands, slots, the ground, frames. */
@Mixin(ItemRenderer.class)
abstract class ItemRendererMixin {
    @ModifyReturnValue(method = "getModel", at = @At("RETURN"))
    private BakedModel slop_weapons$look(
            BakedModel model, ItemStack stack, Level level, LivingEntity user, int seed) {
        return stack.getItem() instanceof WeaponItem || stack.getItem() instanceof LooseBlade
                ? WeaponModels.of(stack, model, user)
                : model;
    }

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void slop_weapons$boxes(
            ItemStack stack,
            ItemDisplayContext context,
            boolean left,
            PoseStack pose,
            MultiBufferSource buffers,
            int light,
            int overlay,
            BakedModel model,
            CallbackInfo ci) {
        if (model instanceof WeaponModel weapon
                && weapon.drawBoxes(stack, context, left, pose, buffers, light, overlay))
            ci.cancel();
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
}
