package io.github.virtuouz.slop.bosses.possession.mixin;

import io.github.virtuouz.slop.bosses.possession.Puppet;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.TurtleEggBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A held body breaks no eggs. */
@Mixin(TurtleEggBlock.class)
abstract class PossessedTurtleEggMixin {
    @Inject(method = "destroyEgg", at = @At("HEAD"), cancellable = true)
    private void slop_bosses$spare(
            Level level,
            BlockState state,
            BlockPos pos,
            Entity entity,
            int chance,
            CallbackInfo info) {
        if (entity instanceof Puppet) {
            info.cancel();
        }
    }
}
