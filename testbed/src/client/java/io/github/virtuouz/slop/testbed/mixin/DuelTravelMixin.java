package io.github.virtuouz.slop.testbed.mixin;

import io.github.virtuouz.slop.combat.impl.move.travel.Prediction;
import io.github.virtuouz.slop.testbed.Duel;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = Prediction.class, remap = false)
abstract class DuelTravelMixin {
    @Shadow private Vec3 mended;
    @Unique private Vec3 beforeMend;

    @Inject(method = "mend", at = @At("HEAD"))
    private void before(CallbackInfo info) {
        beforeMend = mended;
    }

    @Inject(method = "mend", at = @At("RETURN"))
    private void after(CallbackInfo info) {
        if (beforeMend != mended) Duel.event("correction", beforeMend.distanceTo(mended));
    }
}
