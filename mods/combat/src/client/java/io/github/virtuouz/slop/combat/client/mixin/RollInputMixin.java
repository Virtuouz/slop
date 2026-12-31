package io.github.virtuouz.slop.combat.client.mixin;

import io.github.virtuouz.slop.combat.client.ClientRolls;
import io.github.virtuouz.slop.combat.client.ClientSteps;
import io.github.virtuouz.slop.combat.client.move.OwnMove;
import io.github.virtuouz.slop.combat.impl.move.engine.Rules;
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
        var player = Minecraft.getInstance().player;
        if (ClientRolls.moves(player)) {
            forwardImpulse = 0;
            leftImpulse = 0;
            jumping = false;
            shiftKeyDown = false;
        } else if (ClientSteps.moves(player)) {
            jumping = false;
        } else if (jumping && player != null && OwnMove.carries(player)) {
            var run = OwnMove.predicted(player);
            jumping =
                    run != null
                            && Rules.trial(run)
                            && run.part().flight().isEmpty()
                            && !run.lifts();
        }
    }
}
