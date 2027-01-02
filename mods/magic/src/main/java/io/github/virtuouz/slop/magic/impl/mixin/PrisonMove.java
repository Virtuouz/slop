package io.github.virtuouz.slop.magic.impl.mixin;

import io.github.virtuouz.slop.magic.impl.cast.Prison;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
abstract class PrisonMove {
    @Inject(method = "move", at = @At("HEAD"), cancellable = true)
    private void slop_magic$freeze(CallbackInfo ci) {
        if (Prison.holds((Entity) (Object) this)) ci.cancel();
    }
}
