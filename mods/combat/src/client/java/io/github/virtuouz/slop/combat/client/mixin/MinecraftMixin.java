package io.github.virtuouz.slop.combat.client.mixin;

import io.github.virtuouz.slop.combat.client.ClientBlocks;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class MinecraftMixin {
    /** While a weapon blocks, the held use key does nothing else, as with a raised shield. */
    @Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
    private void slop_combat$blocking(CallbackInfo info) {
        if (ClientBlocks.isUp()) {
            info.cancel();
        }
    }

    // Only reached when nothing took the click: the doors, trades and items all return early.
    @Inject(method = "startUseItem", at = @At("TAIL"))
    private void slop_combat$block(CallbackInfo info) {
        ClientBlocks.raise((Minecraft) (Object) this);
    }
}
