package io.github.virtuouz.slop.testbed.mixin;

import net.minecraft.world.entity.monster.Zombie;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Zombie.class)
abstract class DaylightMixin {
    @Inject(method = "isSunSensitive", at = @At("HEAD"), cancellable = true)
    private void filmActor(CallbackInfoReturnable<Boolean> result) {
        if (((Zombie) (Object) this).getTags().contains("daylight_actor"))
            result.setReturnValue(false);
    }
}
