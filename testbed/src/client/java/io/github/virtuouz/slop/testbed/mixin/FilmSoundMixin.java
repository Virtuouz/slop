package io.github.virtuouz.slop.testbed.mixin;

import io.github.virtuouz.slop.testbed.Film;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The computers that film have no speakers, so the film notes what they would have played. */
@Mixin(SoundManager.class)
abstract class FilmSoundMixin {
    @Inject(
            method = "play(Lnet/minecraft/client/resources/sounds/SoundInstance;)V",
            at = @At("HEAD"))
    private void slopTestbed$note(SoundInstance sound, CallbackInfo info) {
        Film.heard((SoundManager) (Object) this, sound);
    }
}
