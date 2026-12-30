package io.github.virtuouz.slop.combat.test.mixin;

import io.github.virtuouz.slop.combat.impl.move.Contact;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.hit.PlayerStrikes;
import io.github.virtuouz.slop.combat.test.Caught;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Tests of the keys only want to know which blow met somebody, not what it does. */
@Mixin(PlayerStrikes.class)
abstract class PlayerStrikesMixin {
    @Inject(method = "resolve", at = @At("HEAD"), cancellable = true)
    private static void slopCombatTest$caught(
            ServerPlayer player,
            Run run,
            Graph.Blow blow,
            Contact contact,
            Entity victim,
            CallbackInfoReturnable<PlayerStrikes.Result> result) {
        Caught.by(player)
                .ifPresent(caught ->
                        result.setReturnValue(
                                caught.strike(run, blow)
                                        ? new PlayerStrikes.Result(victim, 1, null)
                                        : null));
    }
}
