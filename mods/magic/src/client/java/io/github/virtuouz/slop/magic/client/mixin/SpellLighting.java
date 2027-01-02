package io.github.virtuouz.slop.magic.client.mixin;

import io.github.virtuouz.slop.magic.client.SpellPainters;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityRenderer.class)
abstract class SpellLighting {
    @Inject(method = "getBlockLightLevel", at = @At("RETURN"), cancellable = true)
    private void slop_magic$light(Entity actor, BlockPos pos, CallbackInfoReturnable<Integer> ci) {
        if (ci.getReturnValueI() < 15 && SpellPainters.lit(actor)) ci.setReturnValue(15);
    }
}
