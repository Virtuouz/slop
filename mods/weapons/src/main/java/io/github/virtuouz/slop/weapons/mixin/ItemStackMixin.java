package io.github.virtuouz.slop.weapons.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.virtuouz.slop.weapons.impl.Enchanting;
import io.github.virtuouz.slop.weapons.impl.NameColor;
import io.github.virtuouz.slop.weapons.impl.WeaponComponent;
import io.github.virtuouz.slop.weapons.impl.WeaponItem;
import io.github.virtuouz.slop.weapons.impl.Weapons;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipProvider;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Wear stops at 0 durability, so a weapon is never gone. And the damage with enchantments stands
 * under their list in the tooltip, where the name takes the rarity's color.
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

    @ModifyExpressionValue(
            method = "getTooltipLines",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/item/ItemStack;getHoverName()Lnet/minecraft/network/chat/Component;"))
    private Component slopWeapons$color(
            Component name, @Local(argsOnly = true) Item.TooltipContext context) {
        HolderLookup.Provider registries = context.registries();
        return registries == null
                ? name
                : NameColor.of(name, (ItemStack) (Object) this, registries);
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
