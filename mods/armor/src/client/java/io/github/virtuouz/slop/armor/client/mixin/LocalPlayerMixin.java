package io.github.virtuouz.slop.armor.client.mixin;

import io.github.virtuouz.slop.armor.client.gem.GemControls;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LocalPlayer.class)
abstract class LocalPlayerMixin {
    @Inject(
            method = "aiStep",
            at =
                    @At(
                            value = "INVOKE",
                            target = "Lnet/minecraft/client/player/Input;tick(ZF)V",
                            shift = At.Shift.AFTER))
    private void slopArmor$gemKeys(CallbackInfo info) {
        GemControls.read((LocalPlayer) (Object) this);
    }
}
