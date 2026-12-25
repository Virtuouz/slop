package io.github.virtuouz.slop.weapons.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.virtuouz.slop.weapons.impl.Enchanting;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Damage enchantments on our weapons. Every attack of vanilla, the combat engine and other mods
 * asks here, whatever enchantments there are.
 */
@Mixin(EnchantmentHelper.class)
public abstract class EnchantmentHelperMixin {
    @WrapMethod(method = "modifyDamage")
    private static float slopWeapons$scale(
            ServerLevel level,
            ItemStack stack,
            Entity target,
            DamageSource source,
            float damage,
            Operation<Float> original) {
        return Enchanting.damage(
                level.registryAccess(),
                stack,
                damage,
                base -> original.call(level, stack, target, source, base));
    }
}
