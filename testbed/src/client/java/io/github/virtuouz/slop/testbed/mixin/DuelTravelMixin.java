package io.github.virtuouz.slop.testbed.mixin;

import io.github.virtuouz.slop.combat.impl.move.Stand;
import io.github.virtuouz.slop.combat.impl.move.net.CommandReply;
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
    @Shadow private Vec3 fix;
    @Shadow private long now;

    @Inject(
            method = "place(Lio/github/virtuouz/slop/combat/impl/move/Stand;DZ)V",
            at = @At("RETURN"))
    private void target(Stand at, double then, boolean anew, CallbackInfo info) {
        Duel.event("target", now + "/" + then + "/" + anew + "/" + at.feet() + "/" + fix);
    }

    @Inject(
            method = "told(Lio/github/virtuouz/slop/combat/impl/move/net/CommandReply;)V",
            at = @At("HEAD"))
    private void decision(CommandReply reply, CallbackInfo info) {
        Duel.event(
                "reply",
                reply.number()
                        + "/"
                        + reply.command()
                        + "/"
                        + reply.received()
                        + "/"
                        + reply.dispatched()
                        + "/"
                        + reply.result()
                        + "/"
                        + reply.reason());
    }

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
