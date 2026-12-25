package io.github.virtuouz.slop.armor.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.virtuouz.slop.armor.impl.trim.PiglinFriend;
import java.util.Optional;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.piglin.PiglinBruteAi;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Brutes attack every player they see. Whoever struck them is asked for before this. */
@Mixin(PiglinBruteAi.class)
public abstract class PiglinBruteAiMixin {
    @ModifyExpressionValue(
            method = "findNearestValidAttackTarget",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/entity/monster/piglin/PiglinBruteAi;getTargetIfWithinRange(Lnet/minecraft/world/entity/monster/piglin/AbstractPiglin;Lnet/minecraft/world/entity/ai/memory/MemoryModuleType;)Ljava/util/Optional;"))
    private static Optional<? extends LivingEntity> slopArmor$spare(
            Optional<? extends LivingEntity> player) {
        return player.filter(target -> !PiglinFriend.sparedByBrutes(target));
    }
}
