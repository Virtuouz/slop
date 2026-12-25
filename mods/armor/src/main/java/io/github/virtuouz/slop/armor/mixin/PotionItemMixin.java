package io.github.virtuouz.slop.armor.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.virtuouz.slop.armor.impl.trim.Host;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PotionItem;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;

/** Knows the effects that come from a drunk potion. */
@Mixin(PotionItem.class)
public abstract class PotionItemMixin {
    @WrapMethod(method = "finishUsingItem")
    private ItemStack slopArmor$drink(
            ItemStack potion, Level level, LivingEntity drinker, Operation<ItemStack> original) {
        return Host.drink(drinker, potion, () -> original.call(potion, level, drinker));
    }
}
