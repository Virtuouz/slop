package io.github.virtuouz.slop.bosses.mixin;

import io.github.virtuouz.slop.bosses.entity.Barricade;
import java.lang.ref.WeakReference;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Only the encounter keeps a placement alive. Chunk unload also revokes it. */
@Mixin(LevelChunk.class)
abstract class ChangedBlockMixin implements Barricade.Watched {
    @Unique private WeakHashMap<BlockPos, WeakReference<Barricade.Placement>> slop_bosses$placed;

    @Override
    public void slop_bosses$watch(Barricade.Placement placement) {
        if (slop_bosses$placed == null) slop_bosses$placed = new WeakHashMap<>();
        slop_bosses$placed.remove(placement.pos());
        slop_bosses$placed.put(placement.pos(), new WeakReference<>(placement));
    }

    @Override
    public boolean slop_bosses$current(Barricade.Placement placement) {
        if (slop_bosses$placed == null) return false;
        var ref = slop_bosses$placed.get(placement.pos());
        return ref != null && ref.get() == placement;
    }

    @Inject(method = "setBlockState", at = @At("RETURN"))
    private void slop_bosses$changed(
            BlockPos pos,
            BlockState state,
            boolean moving,
            CallbackInfoReturnable<BlockState> result) {
        if (slop_bosses$placed != null && result.getReturnValue() != null)
            slop_bosses$placed.remove(pos);
    }
}
