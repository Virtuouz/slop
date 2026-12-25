package io.github.virtuouz.slop.core.mixin;

import io.github.virtuouz.slop.core.api.perf.Perf;
import io.github.virtuouz.slop.core.impl.perf.Recorder;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.PathNavigationRegion;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathFinder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Counts computed paths. */
@Mixin(PathFinder.class)
abstract class PerfPathFinderMixin {
    @Inject(
            method =
                    "findPath(Lnet/minecraft/world/level/PathNavigationRegion;Lnet/minecraft/world/entity/Mob;Ljava/util/Set;FIF)Lnet/minecraft/world/level/pathfinder/Path;",
            at = @At("HEAD"))
    private void slopCore$count(
            PathNavigationRegion region,
            Mob mob,
            Set<BlockPos> targets,
            float range,
            int accuracy,
            float depth,
            CallbackInfoReturnable<Path> info) {
        if (Recorder.on) {
            Recorder.count(Perf.Work.PATHS, 1);
        }
    }
}
