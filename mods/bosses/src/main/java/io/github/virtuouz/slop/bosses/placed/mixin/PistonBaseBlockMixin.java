package io.github.virtuouz.slop.bosses.placed.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import io.github.virtuouz.slop.bosses.placed.PlacedBlocks;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Moved blocks keep their mark, and a player's piston has a player's head. */
@Mixin(PistonBaseBlock.class)
abstract class PistonBaseBlockMixin {
    /** Read before anything moves. */
    @ModifyExpressionValue(
            method = "moveBlocks",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/level/block/piston/PistonStructureResolver;getToPush()Ljava/util/List;"))
    private List<BlockPos> slopBosses$remember(
            List<BlockPos> pushed,
            @Local(argsOnly = true) Level level,
            @Share("marks") LocalRef<List<Boolean>> marks,
            @Share("pushed") LocalRef<List<BlockPos>> moved) {
        if (level instanceof ServerLevel server) {
            List<Boolean> found = new ArrayList<>(pushed.size());
            pushed.forEach(pos -> found.add(PlacedBlocks.isPlaced(server, pos)));
            marks.set(found);
            moved.set(List.copyOf(pushed));
        }
        return pushed;
    }

    @Inject(method = "moveBlocks", at = @At("RETURN"))
    private void slopBosses$move(
            Level level,
            BlockPos pos,
            Direction direction,
            boolean extending,
            CallbackInfoReturnable<Boolean> result,
            @Share("marks") LocalRef<List<Boolean>> marks,
            @Share("pushed") LocalRef<List<BlockPos>> moved) {
        if (!(level instanceof ServerLevel server) || !result.getReturnValue()) {
            return;
        }
        Direction way = extending ? direction : direction.getOpposite();
        List<BlockPos> pushed = moved.get();
        for (int i = 0; i < pushed.size(); i++) {
            PlacedBlocks.set(server, pushed.get(i).relative(way), marks.get().get(i));
        }
        if (extending) {
            PlacedBlocks.set(server, pos.relative(direction), PlacedBlocks.isPlaced(server, pos));
        }
    }
}
