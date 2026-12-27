package io.github.virtuouz.slop.bosses.shatter.mixin;

import io.github.virtuouz.slop.bosses.shatter.IslandBreaks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** What is mined from a part that is written down must not come back with it. */
@Mixin(ServerLevel.class)
abstract class ServerLevelMixin {
    @Inject(method = "onBlockStateChange", at = @At("HEAD"))
    private void slopBosses$blockChanged(
            BlockPos pos, BlockState old, BlockState now, CallbackInfo info) {
        IslandBreaks.blockChanged((ServerLevel) (Object) this, pos, now);
    }
}
