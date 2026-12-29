package io.github.virtuouz.slop.occupations.mixin;

import io.github.virtuouz.slop.occupations.skill.Rockets;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Projectile.class)
abstract class ProjectileMixin {
    /** Even a direct hit must leave decorated pots and chorus flowers intact. */
    @Inject(method = "mayBreak", at = @At("HEAD"), cancellable = true)
    private void slop_occupations$leaveBlocks(Level level, CallbackInfoReturnable<Boolean> result) {
        if (((Projectile) (Object) this).hasAttached(Rockets.SHOT)) {
            result.setReturnValue(false);
        }
    }
}
