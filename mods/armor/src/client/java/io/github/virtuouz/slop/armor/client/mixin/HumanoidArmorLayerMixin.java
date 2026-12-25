package io.github.virtuouz.slop.armor.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.virtuouz.slop.armor.client.gem.GemLayer;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Draws the gems after all armor. Whoever shows armor shows its gems: players, mobs, armor stands
 * and the picture in the inventory, also where another mod draws the armor itself.
 */
@Mixin(HumanoidArmorLayer.class)
public abstract class HumanoidArmorLayerMixin<T extends LivingEntity, M extends HumanoidModel<T>>
        extends RenderLayer<T, M> {
    private HumanoidArmorLayerMixin(RenderLayerParent<T, M> parent) {
        super(parent);
    }

    @Inject(
            method =
                    "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V",
            at = @At("TAIL"))
    private void slopArmor$gems(
            PoseStack pose,
            MultiBufferSource buffers,
            int light,
            LivingEntity wearer,
            float walk,
            float walkSpeed,
            float delta,
            float age,
            float headYaw,
            float headPitch,
            CallbackInfo callback) {
        GemLayer.render(pose, buffers, light, wearer, getParentModel());
    }
}
