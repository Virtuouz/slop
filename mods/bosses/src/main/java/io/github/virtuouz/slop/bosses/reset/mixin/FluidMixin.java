package io.github.virtuouz.slop.bosses.reset.mixin;

import io.github.virtuouz.slop.bosses.reset.ArenaReset;
import io.github.virtuouz.slop.bosses.shatter.IslandBreaks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Or water would flow back into what was just cleared. */
@Mixin(FlowingFluid.class)
abstract class FluidMixin {
    @Inject(method = "spread", at = @At("HEAD"), cancellable = true)
    private void slopBosses$hold(Level level, BlockPos pos, FluidState fluid, CallbackInfo info) {
        if (level instanceof ServerLevel server
                && (ArenaReset.holdsFluids(server, pos) || IslandBreaks.holdsFluids(server, pos))) {
            info.cancel();
        }
    }
}
