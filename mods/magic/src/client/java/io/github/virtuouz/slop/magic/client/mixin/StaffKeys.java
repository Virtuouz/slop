package io.github.virtuouz.slop.magic.client.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.virtuouz.slop.core.api.combat.Stagger;
import io.github.virtuouz.slop.magic.impl.Messages;
import io.github.virtuouz.slop.magic.impl.cast.ForceStaff;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = KeyMapping.class, priority = 1100)
abstract class StaffKeys {
    @Inject(method = "click", at = @At("HEAD"), cancellable = true)
    private static void slop_magic$forceStaff(InputConstants.Key key, CallbackInfo ci) {
        var game = Minecraft.getInstance();
        if (game == null
                || game.player == null
                || game.screen != null
                || game.getOverlay() != null
                || game.player.isSpectator()
                || Stagger.recovery(game.player) != null
                || !ForceStaff.isForceStaff(game.player.getMainHandItem())
                || key.equals(InputConstants.UNKNOWN)
                || !ClientPlayNetworking.canSend(Messages.StaffKey.TYPE)) return;
        var options = game.options;
        if (game.player.isCreative()
                && (options.keySaveHotbarActivator.isDown()
                        || options.keyLoadHotbarActivator.isDown())) return;
        for (var binding : options.keyMappings) {
            if (!key.equals(KeyBindingHelper.getBoundKeyOf(binding))) continue;
            int value;
            switch (binding.getName()) {
                case "key.slop_combat.roll", "key.slop_magic.blink" -> {
                    int forward = Boolean.compare(options.keyUp.isDown(), options.keyDown.isDown());
                    int left = Boolean.compare(options.keyLeft.isDown(), options.keyRight.isDown());
                    value = 4 + 3 * forward + left;
                }
                case "key.slop_combat.ability.1" -> value = 9;
                case "key.slop_combat.ability.2" -> value = 10;
                case "key.slop_combat.ability.3" -> value = 11;
                default -> {
                    continue;
                }
            }
            ClientPlayNetworking.send(new Messages.StaffKey(value));
            ci.cancel();
            return;
        }
    }
}
