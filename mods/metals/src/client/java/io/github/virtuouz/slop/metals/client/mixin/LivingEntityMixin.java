package io.github.virtuouz.slop.metals.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.virtuouz.slop.metals.client.HammerInHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LivingEntity.class)
abstract class LivingEntityMixin {
    @ModifyReturnValue(method = "getMainHandItem", at = @At("RETURN"))
    private ItemStack slop_metals$hammer(ItemStack held) {
        return HammerInHand.shown((LivingEntity) (Object) this, held);
    }
}
