package io.github.virtuouz.slop.biomes.client.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.systems.RenderSystem;
import io.github.virtuouz.slop.biomes.atmosphere.Blend;
import io.github.virtuouz.slop.biomes.client.BiomesClient;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.FogType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FogRenderer.class)
abstract class FogRendererMixin {
    // Use the game's answer. Asking the camera again would read several blocks every frame.
    @Inject(method = "setupFog", at = @At("TAIL"))
    private static void slopBiomes$fog(
            Camera camera,
            FogRenderer.FogMode mode,
            float distance,
            boolean thick,
            float partial,
            CallbackInfo ci,
            @Local FogType fluid) {
        float strength = BiomesClient.BLEND.fog(partial);
        if (strength == 0
                || fluid != FogType.NONE
                || camera.getEntity() instanceof LivingEntity living
                        && (living.hasEffect(MobEffects.BLINDNESS)
                                || living.hasEffect(MobEffects.DARKNESS))) {
            return;
        }
        float end = RenderSystem.getShaderFogEnd();
        RenderSystem.setShaderFogStart(
                Blend.fogStart(strength, RenderSystem.getShaderFogStart(), end));
        RenderSystem.setShaderFogEnd(Blend.fogEnd(strength, end, distance));
    }
}
