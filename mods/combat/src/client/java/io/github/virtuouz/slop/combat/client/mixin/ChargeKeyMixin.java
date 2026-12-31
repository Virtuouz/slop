package io.github.virtuouz.slop.combat.client.mixin;

import io.github.virtuouz.slop.combat.client.MoveKeys;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyMapping.class)
abstract class ChargeKeyMixin {
    @Inject(method = "setDown", at = @At("HEAD"))
    private void slop_combat$edge(boolean down, CallbackInfo info) {
        Minecraft game = Minecraft.getInstance();
        if (game != null
                && game.options != null
                && game.options.keyAttack == (Object) this
                && down != game.options.keyAttack.isDown())
            MoveKeys.edge(down, game.getTimer().getGameTimeDeltaPartialTick(false));
    }
}
