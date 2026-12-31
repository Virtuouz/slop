package io.github.virtuouz.slop.testbed.mixin;

import io.github.virtuouz.slop.testbed.FilmSet;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Level.class)
abstract class FilmWeatherMixin {
    @Inject(method = "getDayTime", at = @At("HEAD"), cancellable = true)
    private void slop_testbed$time(CallbackInfoReturnable<Long> info) {
        if ((Object) this instanceof ClientLevel && FilmSet.current() != FilmSet.OFF) {
            info.setReturnValue(FilmSet.current().time);
        }
    }

    @Inject(method = "getRainLevel", at = @At("HEAD"), cancellable = true)
    private void slop_testbed$weather(CallbackInfoReturnable<Float> info) {
        if ((Object) this instanceof ClientLevel && FilmSet.current() != FilmSet.OFF) {
            info.setReturnValue(FilmSet.current() == FilmSet.PLAIN ? 0.12F : 0F);
        }
    }
}
