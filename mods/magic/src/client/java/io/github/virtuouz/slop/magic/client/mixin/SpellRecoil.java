package io.github.virtuouz.slop.magic.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.virtuouz.slop.magic.client.SpellPainters;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntityRenderer.class)
abstract class SpellRecoil {
    @Inject(method = "setupRotations", at = @At("TAIL"))
    private void slop_magic$twist(
            LivingEntity actor,
            PoseStack pose,
            float age,
            float yaw,
            float partial,
            float scale,
            CallbackInfo ci) {
        if (actor.hurtTime > 0 && actor.distanceToSqr(actor.xo, actor.yo, actor.zo) > .00001) {
            float twist = SpellPainters.twist(actor, partial);
            if (twist != 0) pose.mulPose(Axis.YP.rotationDegrees(twist));
        }
    }
}
