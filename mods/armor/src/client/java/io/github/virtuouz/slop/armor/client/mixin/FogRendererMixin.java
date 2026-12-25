package io.github.virtuouz.slop.armor.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.virtuouz.slop.armor.impl.trim.NightEyes;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The dark in the distance is brighter with some trims, as with Night Vision. */
@Mixin(FogRenderer.class)
public abstract class FogRendererMixin {
    // The first question is the one for Night Vision.
    @WrapOperation(
            method = "setupColor",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/entity/LivingEntity;hasEffect(Lnet/minecraft/core/Holder;)Z",
                            ordinal = 0))
    private static boolean slopArmor$eyes(
            LivingEntity player, Holder<MobEffect> effect, Operation<Boolean> original) {
        return original.call(player, effect) || NightEyes.sight(player) > 0;
    }
}
