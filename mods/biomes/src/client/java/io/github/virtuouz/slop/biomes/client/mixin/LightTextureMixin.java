package io.github.virtuouz.slop.biomes.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.virtuouz.slop.biomes.client.BiomesClient;
import net.minecraft.client.renderer.LightTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LightTexture.class)
abstract class LightTextureMixin {
    @ModifyExpressionValue(
            method = "updateLightTexture",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/multiplayer/ClientLevel;getSkyDarken(F)F"))
    private float slopBiomes$daylight(float light) {
        return light * BiomesClient.BLEND.daylight();
    }
}
