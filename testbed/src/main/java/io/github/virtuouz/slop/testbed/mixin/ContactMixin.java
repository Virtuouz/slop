package io.github.virtuouz.slop.testbed.mixin;

import io.github.virtuouz.slop.combat.impl.move.Contact;
import io.github.virtuouz.slop.combat.impl.move.Fighter;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.travel.Sync;
import io.github.virtuouz.slop.testbed.Duel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = Sync.class, remap = false)
abstract class ContactMixin {
    @Inject(method = "met", at = @At("HEAD"))
    private static void contact(
            Fighter fighter, Run run, Contact contact, boolean hurt, CallbackInfo info) {
        Duel.hit("truth", contact, hurt);
    }
}
