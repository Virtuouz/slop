package io.github.virtuouz.slop.testbed.mixin;

import io.github.virtuouz.slop.testbed.Film;
import io.github.virtuouz.slop.testbed.Props;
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
        var costume = Props.costume((AbstractClientPlayer) (Object) this);
        if (costume != null) {
            info.setReturnValue(costume);
        } else if ((Object) this instanceof LocalPlayer && Film.skin() != null) {
            info.setReturnValue(Film.skin());
        }
    }
}
