package io.github.virtuouz.slop.combat.client.mixin;

import io.github.virtuouz.slop.combat.client.ClientSteps;
import io.github.virtuouz.slop.combat.client.move.OwnMove;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** While an attack's step carries the player, the movement keys add nothing of their own. */
@Mixin(Player.class)
abstract class StepMovementMixin {
    @Inject(method = "travel", at = @At("HEAD"), cancellable = true)
    private void slop_combat$move(Vec3 input, CallbackInfo info) {
        if (io.github.virtuouz.slop.combat.client.ClientTether.travel(this)
                || OwnMove.travel(this)) {
            info.cancel();
        }
    }

    @ModifyVariable(method = "travel", at = @At("HEAD"), argsOnly = true)
    private Vec3 slop_combat$step(Vec3 input) {
        return ClientSteps.move(this, input);
    }
}
