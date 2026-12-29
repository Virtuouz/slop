package io.github.virtuouz.slop.testbed.mixin;

import io.github.virtuouz.slop.testbed.Film;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.PlayerSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractClientPlayer.class)
abstract class FilmSkinMixin {
    @Inject(method = "getSkin", at = @At("HEAD"), cancellable = true)
    private void slop_testbed$skin(CallbackInfoReturnable<PlayerSkin> info) {
        if ((Object) this instanceof LocalPlayer && Film.skin() != null) {
            info.setReturnValue(Film.skin());
        }
    }
}
