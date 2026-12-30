package io.github.virtuouz.slop.weapons.client.mixin;

import io.github.virtuouz.slop.core.api.combat.CombatOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Keep the ordinary arm swing without starting cracks or sending dig packets, even without Combat.
 */
@Mixin(MultiPlayerGameMode.class)
public abstract class MultiPlayerGameModeMixin {
    @Shadow @Final private Minecraft minecraft;

    @Invoker("ensureHasSentCarriedItem")
    protected abstract void slopWeapons$sendCarriedItem();

    @Inject(
            method = {"startDestroyBlock", "continueDestroyBlock"},
            at = @At("HEAD"),
            cancellable = true)
    private void slopWeapons$noMining(CallbackInfoReturnable<Boolean> result) {
        // A hotbar key and a click can arrive together. Send the slot before the first dig.
        slopWeapons$sendCarriedItem();
        if (minecraft.player.getMainHandItem().getItem() instanceof CombatOnly) {
            result.setReturnValue(false);
        }
    }
}
