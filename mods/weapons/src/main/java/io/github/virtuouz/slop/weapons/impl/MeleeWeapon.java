package io.github.virtuouz.slop.weapons.impl;

import io.github.virtuouz.slop.core.api.combat.CombatOnly;
import java.util.List;
import net.fabricmc.fabric.api.item.v1.EnchantingContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

final class MeleeWeapon extends Item implements WeaponItem, CombatOnly {
    MeleeWeapon(WeaponEntries.Parts row) {
        super(
                new Item.Properties()
                        .durability(DURABILITY)
                        .attributes(
                                ItemAttributeModifiers.builder()
                                        .add(
                                                Attributes.ATTACK_DAMAGE,
                                                new AttributeModifier(
                                                        Item.BASE_ATTACK_DAMAGE_ID,
                                                        row.damage() - 1,
                                                        AttributeModifier.Operation.ADD_VALUE),
                                                EquipmentSlotGroup.MAINHAND)
                                        .add(
                                                Attributes.ATTACK_SPEED,
                                                new AttributeModifier(
                                                        Item.BASE_ATTACK_SPEED_ID,
                                                        row.speed() - 4,
                                                        AttributeModifier.Operation.ADD_VALUE),
                                                EquipmentSlotGroup.MAINHAND)
                                        .build()));
    }

    MeleeWeapon() {
        super(new Item.Properties().durability(DURABILITY));
    }

    @Override
    public boolean canAttackBlock(BlockState state, Level level, BlockPos pos, Player player) {
        return false;
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        return true;
    }

    @Override
    public void postHurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        stack.hurtAndBreak(1, attacker, EquipmentSlot.MAINHAND);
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
