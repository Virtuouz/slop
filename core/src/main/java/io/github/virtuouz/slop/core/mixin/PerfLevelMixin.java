package io.github.virtuouz.slop.core.mixin;

import io.github.virtuouz.slop.core.api.perf.Perf;
import io.github.virtuouz.slop.core.impl.perf.Recorder;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Counts searches for entities. */
@Mixin(value = Level.class, priority = 1500)
abstract class PerfLevelMixin {
    @Inject(
            method =
                    "getEntities(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;",
            at = @At("RETURN"))
    private void slopCore$count(
            @Nullable Entity except,
            AABB area,
            Predicate<? super Entity> predicate,
            CallbackInfoReturnable<List<Entity>> info) {
        if (Recorder.on) {
            Recorder.count(Perf.Work.ENTITY_SEARCHES, 1);
            Recorder.count(Perf.Work.ENTITIES_FOUND, info.getReturnValue().size());
        }
    }

    @Inject(
            method =
                    "getEntities(Lnet/minecraft/world/level/entity/EntityTypeTest;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;Ljava/util/List;I)V",
            at = @At("TAIL"))
    private <T extends Entity> void slopCore$countOfType(
            EntityTypeTest<Entity, T> type,
            AABB area,
            Predicate<? super T> predicate,
            List<? super T> output,
            int most,
            CallbackInfo info) {
        if (Recorder.on) {
            Recorder.count(Perf.Work.ENTITY_SEARCHES, 1);
            Recorder.count(Perf.Work.ENTITIES_FOUND, output.size());
        }
    }
}
