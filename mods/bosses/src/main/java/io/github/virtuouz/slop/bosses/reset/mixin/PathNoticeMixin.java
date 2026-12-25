package io.github.virtuouz.slop.bosses.reset.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.virtuouz.slop.bosses.reset.PathNotices;
import java.util.Collections;
import java.util.Iterator;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Leaves out asking the mobs about a single block while {@link PathNotices} holds it back. Only the
 * walk over the mobs: players still see the block, and remembered path types are still forgotten.
 * Wrapping goes together with Lithium, which puts its own set of mobs here.
 */
@Mixin(ServerLevel.class)
abstract class PathNoticeMixin {
    @WrapOperation(
            method = "sendBlockUpdated",
            at = @At(value = "INVOKE", target = "Ljava/util/Set;iterator()Ljava/util/Iterator;"))
    private Iterator<?> slopBosses$later(
            Set<?> mobs,
            Operation<Iterator<?>> original,
            BlockPos pos,
            BlockState before,
            BlockState after,
            int flags) {
        return PathNotices.hold((ServerLevel) (Object) this, pos)
                ? Collections.emptyIterator()
                : original.call(mobs);
    }
}
