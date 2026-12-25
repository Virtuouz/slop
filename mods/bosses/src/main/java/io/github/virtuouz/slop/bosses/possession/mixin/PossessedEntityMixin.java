package io.github.virtuouz.slop.bosses.possession.mixin;

import io.github.virtuouz.slop.bosses.possession.Possessed;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A held player's own self presses no plate and trips no wire; the body does. */
@Mixin(Entity.class)
abstract class PossessedEntityMixin {
    @Inject(method = "isIgnoringBlockTriggers", at = @At("HEAD"), cancellable = true)
    private void slop_bosses$triggers(CallbackInfoReturnable<Boolean> info) {
        if (Possessed.is(this)) {
            info.setReturnValue(true);
        }
    }
}
