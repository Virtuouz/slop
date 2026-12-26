package io.github.virtuouz.slop.biomes.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.virtuouz.slop.biomes.client.BiomesClient;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ClientLevel.class)
abstract class ClientLevelMixin {
    @ModifyReturnValue(method = "getSkyColor", at = @At("RETURN"))
    private Vec3 slopBiomes$sky(Vec3 color, Vec3 position, float partial) {
        float factor = BiomesClient.BLEND.sky(partial);
        return factor == 1 ? color : color.scale(factor);
    }
}
