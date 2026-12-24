package io.github.virtuouz.slop.combat.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.virtuouz.slop.combat.impl.Swings;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The slowing while swinging would otherwise zoom the view in and out with every swing. */
@Mixin(AbstractClientPlayer.class)
abstract class AbstractClientPlayerMixin {
    @ModifyExpressionValue(
            method = "getFieldOfViewModifier",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/player/AbstractClientPlayer;getAttributeValue(Lnet/minecraft/core/Holder;)D"))
    private double slop_combat$viewIgnoresSwinging(double speed) {
        AttributeInstance attribute =
                ((AbstractClientPlayer) (Object) this).getAttribute(Attributes.MOVEMENT_SPEED);
        AttributeModifier slow = attribute == null ? null : attribute.getModifier(Swings.SLOW);
        if (slow == null) {
            return speed;
        }
        double part = 1 + slow.amount();
        // Standing still can't be undone, so it counts as walking.
        return part > 0.01
                ? speed / part
                : ((AbstractClientPlayer) (Object) this).getAbilities().getWalkingSpeed();
    }
}
