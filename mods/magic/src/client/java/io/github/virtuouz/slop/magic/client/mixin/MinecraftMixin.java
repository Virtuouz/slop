package io.github.virtuouz.slop.magic.client.mixin;

import io.github.virtuouz.slop.magic.client.Tracer;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class MinecraftMixin {
    /** The key that is still held after a sigil doesn't open the next door in view. */
    @Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
    private void slop_magic$stillHeld(CallbackInfo info) {
        if (Tracer.holdsUseKey()) {
            info.cancel();
        }
    }

    // Only reached when nothing took the click: doors, trades and items all return early.
    @Inject(method = "startUseItem", at = @At("TAIL"))
    private void slop_magic$trace(CallbackInfo info) {
        Tracer.use((Minecraft) (Object) this);
    }
}
