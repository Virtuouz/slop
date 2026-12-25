package io.github.virtuouz.slop.core.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.virtuouz.slop.core.impl.perf.EntityParts;
import io.github.virtuouz.slop.core.impl.perf.Recorder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;

/** Entities of the Slop mods are their mod's cost, all others the game's. */
@Mixin(ServerLevel.class)
abstract class PerfEntityTickMixin {
    @WrapMethod(method = "tickNonPassenger")
    private void slopCore$measure(Entity entity, Operation<Void> original) {
        if (!Recorder.on) {
            original.call(entity);
            return;
        }
        var part = EntityParts.of(entity.getType());
        part.enter();
        try {
            original.call(entity);
        } finally {
            part.exit();
        }
    }
}
