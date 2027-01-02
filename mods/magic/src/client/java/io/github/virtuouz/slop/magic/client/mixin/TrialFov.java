package io.github.virtuouz.slop.magic.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.virtuouz.slop.magic.SlopMagic;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Keep the palm in the same place throughout a cast. */
@Mixin(AbstractClientPlayer.class)
abstract class TrialFov {
    @ModifyExpressionValue(
            method = "getFieldOfViewModifier",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/player/AbstractClientPlayer;getAttributeValue(Lnet/minecraft/core/Holder;)D"))
    private double slop_magic$steady(double speed) {
        AttributeInstance attribute =
                ((AbstractClientPlayer) (Object) this).getAttribute(Attributes.MOVEMENT_SPEED);
        AttributeModifier slow =
                attribute == null ? null : attribute.getModifier(SlopMagic.id("trial_blast"));
        if (slow == null) {
            return speed;
        }
        return speed / (1 + slow.amount());
    }
}
