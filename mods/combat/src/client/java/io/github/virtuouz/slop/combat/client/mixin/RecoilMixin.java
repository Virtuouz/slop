package io.github.virtuouz.slop.combat.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.virtuouz.slop.combat.client.RecoilParts;
import io.github.virtuouz.slop.core.client.MobRecoil;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = LivingEntityRenderer.class, priority = 1100)
abstract class RecoilMixin {
    @Inject(
            method =
                    "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At("HEAD"),
            cancellable = true)
    private void slop_combat$knight(
            LivingEntity entity,
            float yaw,
            float partial,
            PoseStack pose,
            MultiBufferSource buffers,
            int light,
            CallbackInfo info) {
        if (io.github.virtuouz.slop.combat.client.knight.KnightBody.render(
                entity, partial, pose, buffers, light)) info.cancel();
    }

    @Unique private final RecoilParts slop_combat$parts = new RecoilParts();

    @Inject(
            method =
                    "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/model/EntityModel;setupAnim(Lnet/minecraft/world/entity/Entity;FFFFF)V",
                            shift = At.Shift.AFTER,
                            ordinal = 0))
    private void slop_combat$recoil(
            LivingEntity entity,
            float yaw,
            float partial,
            PoseStack pose,
            MultiBufferSource buffers,
            int light,
            CallbackInfo info) {
        if (io.github.virtuouz.slop.combat.impl.Knockdown.active(entity)) return;
        float opening =
                io.github.virtuouz.slop.combat.client.OpenSign.draw(entity, partial, pose, buffers);
        if (opening > 0) {
            slop_combat$parts.dropped(
                    opening,
                    ((LivingEntityRenderer<?, ?>) (Object) this).getModel(),
                    entity.hurtTime > 0);
            return;
        }
        var recoil = MobRecoil.of(entity, partial);
        if (recoil != null)
            slop_combat$parts.add(
                    recoil, ((LivingEntityRenderer<?, ?>) (Object) this).getModel(), pose);
    }

    @Inject(
            method =
                    "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;popPose()V"))
    private void slop_combat$restore(CallbackInfo info) {
        slop_combat$parts.restore();
    }
}
