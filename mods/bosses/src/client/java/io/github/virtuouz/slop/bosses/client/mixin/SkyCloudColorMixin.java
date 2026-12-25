package io.github.virtuouz.slop.bosses.client.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import io.github.virtuouz.slop.bosses.client.sky.SkyClouds;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Makes the clouds see through while they fade, also where their drawer sets a colour itself. */
@Mixin(value = RenderSystem.class, remap = false)
abstract class SkyCloudColorMixin {
    @ModifyVariable(method = "setShaderColor", at = @At("HEAD"), ordinal = 3, argsOnly = true)
    private static float slop_bosses$opacity(float alpha) {
        return SkyClouds.opacity(alpha);
    }
}
