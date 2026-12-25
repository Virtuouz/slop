package io.github.virtuouz.slop.bosses.client.possession.mixin;

import io.github.virtuouz.slop.bosses.client.possession.ClientPossession;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.KeyboardInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The legs don't answer. */
@Mixin(KeyboardInput.class)
abstract class HeldKeyboardMixin extends Input {
    @Inject(method = "tick", at = @At("TAIL"))
    private void slop_bosses$still(boolean slow, float factor, CallbackInfo info) {
        if (ClientPossession.body() != null) {
            leftImpulse = 0;
            forwardImpulse = 0;
            up = false;
            down = false;
            left = false;
            right = false;
            jumping = false;
            shiftKeyDown = false;
        }
    }
}
