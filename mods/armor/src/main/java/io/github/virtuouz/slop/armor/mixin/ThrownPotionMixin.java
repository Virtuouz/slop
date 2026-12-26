package io.github.virtuouz.slop.armor.mixin;

import io.github.virtuouz.slop.armor.impl.trim.LeftCloud;
import net.minecraft.world.entity.projectile.ThrownPotion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Splash potions that also leave a cloud. */
@Mixin(ThrownPotion.class)
public abstract class ThrownPotionMixin {
    @Inject(method = "applySplash", at = @At("TAIL"))
    private void slopArmor$splashed(CallbackInfo info) {
        LeftCloud.splashed((ThrownPotion) (Object) this);
    }
}
