package io.github.virtuouz.slop.combat.client.mixin;

import io.github.virtuouz.slop.combat.client.ClientRolls;
import io.github.virtuouz.slop.combat.client.ClientSteps;
import io.github.virtuouz.slop.combat.client.move.OwnMove;
import io.github.virtuouz.slop.combat.impl.Knockdown;
import io.github.virtuouz.slop.combat.impl.ShieldRules;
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
        // Vanilla multiplies both axes by .2 after KeyboardInput.tick.
        if (player != null && !player.isPassenger() && ShieldRules.braced(player)) {
            if (shiftKeyDown && player.onGround()) {
                jumping = false;
                forwardImpulse = leftImpulse = 0;
                player.setDeltaMovement(ShieldRules.plant(player.getDeltaMovement()));
            }
            float scale =
                    ShieldRules.pace(forwardImpulse, leftImpulse)
                            / .2F
                            / Math.max(1F, (float) Math.hypot(forwardImpulse, leftImpulse));
            forwardImpulse *= scale;
            leftImpulse *= scale;
        }
        if (ClientRolls.moves(player) || player != null && Knockdown.active(player)) {
            forwardImpulse = 0;
            leftImpulse = 0;
            // Let vanilla handle the airborne elytra input. The server still blocks jumps.
            if (player == null
                    || player.onGround()
                    || !Knockdown.flying(player)
                    || Knockdown.motion(player).phase() != Knockdown.Phase.DROP) jumping = false;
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
