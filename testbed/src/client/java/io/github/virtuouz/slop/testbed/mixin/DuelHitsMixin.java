package io.github.virtuouz.slop.testbed.mixin;

import io.github.virtuouz.slop.combat.impl.net.HitsMessage;
import io.github.virtuouz.slop.testbed.Duel;
import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = HitsMessage.class, remap = false)
abstract class DuelHitsMixin {
    @Inject(method = "<init>", at = @At("RETURN"))
    private void propose(int number, List<Integer> entities, CallbackInfo info) {
        if (entities.isEmpty()) Duel.event("whiff", number);
        for (int id : entities) Duel.event("proposed", number + "/" + id);
    }
}
