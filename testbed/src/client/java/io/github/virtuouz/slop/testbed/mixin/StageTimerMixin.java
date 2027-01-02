package io.github.virtuouz.slop.testbed.mixin;

import io.github.virtuouz.slop.testbed.Film;
import io.github.virtuouz.slop.testbed.Stage;
import net.minecraft.client.DeltaTracker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(DeltaTracker.Timer.class)
abstract class StageTimerMixin {
    @Shadow private float deltaTickResidual;
    @Shadow private float deltaTicks;

    // Use one exposure time for the camera, actor and effects. Leave simulation time alone.
    @Inject(method = "getGameTimeDeltaPartialTick", at = @At("RETURN"), cancellable = true)
    private void exposureTime(boolean paused, CallbackInfoReturnable<Float> info) {
        if ((Film.sampleKnight() || Film.sampleDart() || Film.recording()) && !Stage.busy()) {
            int samples = Film.exposuresPerTick();
            info.setReturnValue((float) Math.floor(info.getReturnValue() * samples) / samples);
        }
    }

    // Keep the wall clock current so leaving the stage doesn't cause a catch-up.
    @Inject(method = "advanceGameTime", at = @At("RETURN"), cancellable = true)
    private void stageTime(long now, CallbackInfoReturnable<Integer> info) {
        if (!Stage.busy()) return;
        info.setReturnValue(Stage.advance());
        deltaTickResidual = Stage.partial();
        deltaTicks = Stage.delta();
    }
}
