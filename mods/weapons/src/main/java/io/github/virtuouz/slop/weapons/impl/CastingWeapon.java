package io.github.virtuouz.slop.weapons.impl;

import io.github.virtuouz.slop.weapons.api.score.WeaponStats;
import java.util.List;
import net.fabricmc.fabric.api.item.v1.EnchantingContext;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.Level;

public class CastingWeapon extends MagicWeaponItem implements WeaponItem {
    protected CastingWeapon(Properties properties) {
        super(properties.durability(DURABILITY));
    }

    public static WeaponStats stats(ItemStack stack, Level level) {
        return Weapons.shot(
                stack,
                level.registryAccess(),
                level.isClientSide() ? Network.shown() : Network.Settings.own());
    }

    @Override
    public int getEnchantmentValue() {
        return ENCHANTABILITY;
    }

    @Override
    public void inventoryTick(
            ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        WeaponItem.tick(stack, level, entity, selected);
    }

    @Override
    public boolean canBeEnchantedWith(
            ItemStack stack, Holder<Enchantment> enchantment, EnchantingContext context) {
        return WeaponItem.fits(this, enchantment)
                && super.canBeEnchantedWith(stack, enchantment, context);
    }

    @Override
    public void appendHoverText(
            ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        WeaponItem.describe(stack, context, lines);
    }
}
