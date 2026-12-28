package io.github.virtuouz.slop.combat.test.mixin;

import io.github.virtuouz.slop.combat.impl.Impacts;
import io.github.virtuouz.slop.combat.test.Shown;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Writes down what is sent, since tests' players have no game to receive it. */
@Mixin(Impacts.class)
abstract class ImpactsMixin {
    @Inject(
            method =
                    "send(Lnet/minecraft/server/level/ServerPlayer;IILnet/minecraft/world/entity/LivingEntity;FLio/github/virtuouz/slop/combat/impl/Impacts$Aim;)V",
            at = @At("HEAD"))
    private static void slopCombatTest$shown(
            ServerPlayer player,
            int number,
            int blow,
            LivingEntity target,
            float damage,
            Impacts.Aim aim,
            CallbackInfo info) {
        Shown.add(target, new Shown(number, blow, damage, aim));
    }
}
