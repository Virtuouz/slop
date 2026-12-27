package io.github.virtuouz.slop.bosses.mixin;

import io.github.virtuouz.slop.bosses.celophane.CelophaneBattle;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EndPortalBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Nobody leaves the End through its exit portal while Celophane's fight goes on. */
@Mixin(EndPortalBlock.class)
abstract class EndPortalBlockMixin {
    // After the game has made sure that the entity really is in the portal.
    @Inject(
            method = "entityInside",
            at =
                    @At(
                            value = "FIELD",
                            target = "Lnet/minecraft/world/level/Level;isClientSide:Z",
                            ordinal = 0),
            cancellable = true)
    private void slopBosses$shut(
            BlockState state, Level level, BlockPos pos, Entity entity, CallbackInfo info) {
        if (level instanceof ServerLevel server
                && level.dimension() == Level.END
                && CelophaneBattle.blocksExit(server, entity)) {
            info.cancel();
        }
    }
}
