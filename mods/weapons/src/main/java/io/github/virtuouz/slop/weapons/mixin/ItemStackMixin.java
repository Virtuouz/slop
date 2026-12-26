package io.github.virtuouz.slop.weapons.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.virtuouz.slop.weapons.impl.Enchanting;
import io.github.virtuouz.slop.weapons.impl.RolledItems;
import io.github.virtuouz.slop.weapons.impl.WeaponComponent;
import io.github.virtuouz.slop.weapons.impl.WeaponItem;
import io.github.virtuouz.slop.weapons.impl.Weapons;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.TooltipProvider;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Wear stops at 0 durability, so a weapon of ours is never gone. What was rolled on another
 * weapon's own numbers acts here. And the damage with enchantments stands under their list in the
 * tooltip.
 */
@Mixin(ItemStack.class)
public abstract class ItemStackMixin {
    @Inject(
            method =
                    "hurtAndBreak(ILnet/minecraft/server/level/ServerLevel;Lnet/minecraft/server/level/ServerPlayer;Ljava/util/function/Consumer;)V",
            at = @At("HEAD"),
            cancellable = true)
    private void slopWeapons$keep(
            int amount,
            ServerLevel level,
            ServerPlayer player,
            Consumer<Item> onBreak,
            CallbackInfo callback) {
        ItemStack stack = (ItemStack) (Object) this;
        if (!(stack.getItem() instanceof WeaponItem) || !stack.isDamageableItem()) {
            return;
        }
        callback.cancel();
        if (player != null && player.hasInfiniteMaterials()) {
            return;
        }
        // Unbreaking, as vanilla asks it.
        int wear =
                amount > 0
                        ? EnchantmentHelper.processDurabilityChange(level, stack, amount)
                        : amount;
        if (wear == 0) {
            return;
        }
        int damage = Math.min(stack.getDamageValue() + wear, stack.getMaxDamage());
        if (player != null) {
            CriteriaTriggers.ITEM_DURABILITY_CHANGED.trigger(player, stack, damage);
        }
        stack.setDamageValue(damage);
        if (Weapons.isBroken(stack)) {
            Weapons.refresh(stack, level.registryAccess());
        }
    }

    @ModifyReturnValue(method = "getMaxDamage", at = @At("RETURN"))
    private int slopWeapons$rolledDurability(int usual) {
        return RolledItems.durability((ItemStack) (Object) this, usual);
    }

    // Both methods ask either the component or the item, so both calls are wrapped. What
    // enchantments add comes after and isn't rolled.
    @WrapOperation(
            method =
                    "forEachModifier(Lnet/minecraft/world/entity/EquipmentSlot;Ljava/util/function/BiConsumer;)V",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/item/component/ItemAttributeModifiers;forEach(Lnet/minecraft/world/entity/EquipmentSlot;Ljava/util/function/BiConsumer;)V"))
    private void slopWeapons$rolledInSlot(
            ItemAttributeModifiers modifiers,
            EquipmentSlot slot,
            BiConsumer<Holder<Attribute>, AttributeModifier> consumer,
            Operation<Void> original) {
        ItemStack stack = (ItemStack) (Object) this;
        if (slot != EquipmentSlot.MAINHAND) {
            original.call(modifiers, slot, consumer);
            return;
        }
        original.call(modifiers, slot, RolledItems.modifiers(stack, consumer));
        RolledItems.reach(stack, consumer);
    }

    @WrapOperation(
            method =
                    "forEachModifier(Lnet/minecraft/world/entity/EquipmentSlotGroup;Ljava/util/function/BiConsumer;)V",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/item/component/ItemAttributeModifiers;forEach(Lnet/minecraft/world/entity/EquipmentSlotGroup;Ljava/util/function/BiConsumer;)V"))
    private void slopWeapons$rolledInGroup(
            ItemAttributeModifiers modifiers,
            EquipmentSlotGroup group,
            BiConsumer<Holder<Attribute>, AttributeModifier> consumer,
            Operation<Void> original) {
        ItemStack stack = (ItemStack) (Object) this;
        if (group != EquipmentSlotGroup.MAINHAND) {
            original.call(modifiers, group, consumer);
            return;
        }
        original.call(modifiers, group, RolledItems.modifiers(stack, consumer));
        RolledItems.reach(stack, consumer);
    }

    @Inject(method = "addModifierTooltip", at = @At("HEAD"), cancellable = true)
    private void slopWeapons$wholeReach(
            Consumer<Component> consumer,
            Player player,
            Holder<Attribute> attribute,
            AttributeModifier modifier,
            CallbackInfo callback) {
        if (RolledItems.isHidden((ItemStack) (Object) this, modifier)) {
            callback.cancel();
        }
    }

    @Inject(method = "addToTooltip", at = @At("TAIL"))
    private <T extends TooltipProvider> void slopWeapons$enchanted(
            DataComponentType<T> type,
            Item.TooltipContext context,
            Consumer<Component> tooltip,
            TooltipFlag flag,
            CallbackInfo callback) {
        ItemStack stack = (ItemStack) (Object) this;
        HolderLookup.Provider registries = context.registries();
        if (type != DataComponents.ENCHANTMENTS
                || registries == null
                || !(stack.getItem() instanceof WeaponItem)
                || stack.has(WeaponComponent.PREVIEW)
                || stack.has(DataComponents.HIDE_ADDITIONAL_TOOLTIP)) {
            return;
        }
        List<Component> lines = new ArrayList<>();
        Enchanting.describe(lines, stack, registries);
        lines.forEach(tooltip);
    }
}
