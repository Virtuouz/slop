package io.github.virtuouz.slop.graves.client.mixin;

import io.github.virtuouz.slop.graves.client.Opening;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class MinecraftMixin {
    // After the game's own reasons not to use anything.
    @Inject(
            method = "startUseItem",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/InteractionHand;values()[Lnet/minecraft/world/InteractionHand;"),
            cancellable = true)
    private void slop_graves$open(CallbackInfo info) {
        if (Opening.use((Minecraft) (Object) this)) {
            info.cancel();
        }
    }
}
