package io.github.virtuouz.slop.biomes.mixin;

import io.github.virtuouz.slop.biomes.layer.Terrain;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.LakeFeature;
import net.minecraft.world.level.levelgen.feature.SpringFeature;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** No springs in the slopes of a landform and no lava lakes, or they would run down into it. */
@SuppressWarnings("deprecation")
@Mixin({SpringFeature.class, LakeFeature.class})
abstract class SpringMixin {
    @Inject(method = "place", at = @At("HEAD"), cancellable = true)
    private void slopBiomes$notHere(
            FeaturePlaceContext<?> context, CallbackInfoReturnable<Boolean> placed) {
        Terrain terrain =
                Terrain.of(context.level().getLevel().getChunkSource().randomState());
        BlockPos pos = context.origin();
        if (terrain != null
                && terrain.landforms().runsInto(pos.getX(), pos.getY(), pos.getZ())) {
            placed.setReturnValue(false);
        }
    }
}
