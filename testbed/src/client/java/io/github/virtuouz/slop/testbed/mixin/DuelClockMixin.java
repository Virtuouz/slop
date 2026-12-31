package io.github.virtuouz.slop.testbed.mixin;

import io.github.virtuouz.slop.combat.impl.clip.Playing;
import io.github.virtuouz.slop.testbed.Duel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = Playing.class, remap = false)
abstract class DuelClockMixin {
    @Inject(method = "at", at = @At("RETURN"))
    private void sample(double time, CallbackInfoReturnable<Playing.Now> info) {
        if (!Boolean.getBoolean("slop.duel.clock")) return;
        var now = info.getReturnValue();
        if (now == null || now.kind() != Playing.Kind.RUNS) return;
        var run = now.run();
        Duel.event(
                "phase",
                run.action()
                        + "/"
                        + run.node()
                        + "/"
                        + time
                        + "/"
                        + (run.part().from() + run.tick(time))
                        + "/"
                        + now.tick());
    }
}
