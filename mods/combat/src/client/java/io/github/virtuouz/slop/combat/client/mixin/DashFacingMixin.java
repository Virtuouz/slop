package io.github.virtuouz.slop.combat.client.mixin;

import io.github.virtuouz.slop.combat.client.pose.PlayerPoses;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** The game turns a body to where it goes. Whoever dashes aside keeps facing the enemy. */
@Mixin(LivingEntity.class)
abstract class DashFacingMixin {
    @ModifyVariable(method = "tickHeadTurn", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private float slop_combat$facing(float bodyYaw) {
        return (Object) this instanceof Player player && PlayerPoses.walks(player, 0) < 1
                ? player.getYRot()
                : bodyYaw;
    }
}
