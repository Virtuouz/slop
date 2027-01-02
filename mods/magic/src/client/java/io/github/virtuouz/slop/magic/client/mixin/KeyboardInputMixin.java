package io.github.virtuouz.slop.magic.client.mixin;

import io.github.virtuouz.slop.magic.client.Tracer;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.KeyboardInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Tracing slows the steps and allows no jump. Not by the speed attribute, which would also zoom the
 * view.
 */
@Mixin(KeyboardInput.class)
abstract class KeyboardInputMixin extends Input {
    @Inject(method = "tick", at = @At("TAIL"))
    private void slop_magic$walkSlowly(boolean slow, float factor, CallbackInfo info) {
        if (io.github.virtuouz.slop.magic.client.TrialView.brace()) {
            // Plant on the first slice, even when the attribute packet is still in flight.
            forwardImpulse = leftImpulse = 0;
            var p = net.minecraft.client.Minecraft.getInstance().player;
            var v = p.getDeltaMovement();
            if (p.onGround() && v.horizontalDistance() < .03) p.setDeltaMovement(0, v.y, 0);
        }
        if (Tracer.traces()) {
            forwardImpulse *= (float) Tracer.walkShare();
            leftImpulse *= (float) Tracer.walkShare();
            jumping = false;
        }
    }
}
