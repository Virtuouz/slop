package io.github.virtuouz.slop.magic.impl.mixin;

import io.github.virtuouz.slop.magic.impl.cast.Prison;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Mob.class)
abstract class PrisonMind {
    @Inject(method = "serverAiStep", at = @At("HEAD"), cancellable = true)
    private void slop_magic$freeze(CallbackInfo ci) {
        if (Prison.holds((Mob) (Object) this)) ci.cancel();
    }
}
