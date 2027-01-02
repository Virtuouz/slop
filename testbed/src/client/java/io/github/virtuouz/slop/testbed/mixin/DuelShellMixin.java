package io.github.virtuouz.slop.testbed.mixin;

import io.github.virtuouz.slop.core.client.look.Facets;
import io.github.virtuouz.slop.magic.client.SpellPainters.Frame;
import io.github.virtuouz.slop.magic.client.paint.TrialLight;
import io.github.virtuouz.slop.testbed.Duel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = TrialLight.class, remap = false)
abstract class DuelShellMixin {
    @Inject(method = "counter", at = @At("HEAD"))
    private static void draw(Facets brush, Frame frame, CallbackInfo ci) {
        if (frame.age() < 3)
            Duel.event(
                    "shell",
                    frame.age()
                            + "/"
                            + frame.shape()
                                    .at()
                                    .add(frame.shape().way().scale(frame.shape().width())));
    }
}
