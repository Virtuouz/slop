package io.github.virtuouz.slop.combat.client.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.virtuouz.slop.combat.client.MoveKeys;
import io.github.virtuouz.slop.combat.impl.ShieldRules;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyMapping.class)
abstract class ChargeKeyMixin {
    // A press between ticks can otherwise reach the server after a simultaneous strike.
    // Use the normal interaction path, including block/entity priority and knockdown.
    @Inject(method = "click", at = @At("RETURN"))
    private static void slop_combat$raise(InputConstants.Key key, CallbackInfo info) {
        var game = Minecraft.getInstance();
        if (game == null
                || game.options == null
                || game.screen != null
                || game.isPaused()
                || game.getOverlay() != null
                || !game.isSameThread()
                || !key.equals(KeyBindingHelper.getBoundKeyOf(game.options.keyUse))) return;
        var player = game.player;
        if (player == null
                || game.gameMode == null
                || game.hitResult == null
                || player.isUsingItem()
                || player.isHandsBusy()
                || player.isSpectator()
                || !player.isAlive()
                || !ShieldRules.equipped(player)) return;
        if (game.options.keyUse.consumeClick()) ((KnightUse) game).slop_combat$use();
    }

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
