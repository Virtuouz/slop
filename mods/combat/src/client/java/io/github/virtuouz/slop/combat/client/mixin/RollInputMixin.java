package io.github.virtuouz.slop.combat.client.mixin;

import io.github.virtuouz.slop.combat.client.ClientRolls;
import io.github.virtuouz.slop.combat.client.ClientSteps;
import io.github.virtuouz.slop.combat.client.move.OwnMove;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.KeyboardInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * No steering, jumping or sneaking during a roll. Without the sneaking, a roll goes over an edge
 * and falls.
 */
@Mixin(KeyboardInput.class)
abstract class RollInputMixin extends Input {
    @Inject(method = "tick", at = @At("TAIL"))
    private void slop_combat$noSteering(boolean slow, float factor, CallbackInfo info) {
        if (ClientRolls.moves(Minecraft.getInstance().player)) {
            forwardImpulse = 0;
            leftImpulse = 0;
            jumping = false;
            shiftKeyDown = false;
        } else if (ClientSteps.moves(Minecraft.getInstance().player)
                || OwnMove.carries(Minecraft.getInstance().player)) {
            // An attack's step is no run-up for a leap.
            jumping = false;
        }
    }
}
