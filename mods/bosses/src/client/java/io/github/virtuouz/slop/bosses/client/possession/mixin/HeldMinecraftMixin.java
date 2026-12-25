package io.github.virtuouz.slop.bosses.client.possession.mixin;

import io.github.virtuouz.slop.bosses.client.possession.ClientPossession;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The buttons do nothing. */
@Mixin(Minecraft.class)
abstract class HeldMinecraftMixin {
    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    private void slop_bosses$attack(CallbackInfoReturnable<Boolean> info) {
        if (ClientPossession.body() != null) {
            info.setReturnValue(false);
        }
    }

    @Inject(
            method = {"continueAttack", "startUseItem", "pickBlock"},
            at = @At("HEAD"),
            cancellable = true)
    private void slop_bosses$use(CallbackInfo info) {
        if (ClientPossession.body() != null) {
            info.cancel();
        }
    }
}
