package io.github.virtuouz.slop.combat.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.virtuouz.slop.combat.client.pose.PlayerPoses;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * A swing of ours also swings the game's own arm, for the server and other mods. It isn't drawn, or
 * it would show wherever our pose fades in or out.
 */
@Mixin(LivingEntity.class)
abstract class ArmSwingMixin {
    @ModifyReturnValue(method = "getAttackAnim", at = @At("RETURN"))
    private float slop_combat$ourSwing(float swing) {
        return swing > 0
                        && (Object) this instanceof Player player
                        && player.level().isClientSide
                        && PlayerPoses.hidesArm(player)
                ? 0
                : swing;
    }
}
