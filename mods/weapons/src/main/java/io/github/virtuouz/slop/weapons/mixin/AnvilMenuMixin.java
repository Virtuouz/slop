package io.github.virtuouz.slop.weapons.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.virtuouz.slop.weapons.impl.WeaponItem;
import io.github.virtuouz.slop.weapons.impl.Weapons;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.ItemCombinerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Repair with the weapon's material and none of vanilla's rising repair costs. Enchanting with
 * books and combining two weapons stay vanilla's.
 */
@Mixin(AnvilMenu.class)
public abstract class AnvilMenuMixin extends ItemCombinerMenu {
    private AnvilMenuMixin(
            MenuType<?> type, int id, Inventory inventory, ContainerLevelAccess access) {
        super(type, id, inventory, access);
    }

    @WrapOperation(
            method = "createResult",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/item/Item;isValidRepairItem(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;)Z"))
    private boolean slopWeapons$repairs(
            Item item, ItemStack weapon, ItemStack material, Operation<Boolean> original) {
        if (!(item instanceof WeaponItem)) {
            return original.call(item, weapon, material);
        }
        return Weapons.material(player.registryAccess(), weapon)
                .map(found -> found.repairs(material))
                .orElse(false);
    }

    @WrapOperation(
            method = "createResult",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/item/ItemStack;getOrDefault(Lnet/minecraft/core/component/DataComponentType;Ljava/lang/Object;)Ljava/lang/Object;"))
    private Object slopWeapons$noRepairCost(
            ItemStack stack,
            DataComponentType<?> component,
            Object fallback,
            Operation<Object> original) {
        return component == DataComponents.REPAIR_COST
                        && getSlot(0).getItem().getItem() instanceof WeaponItem
                ? Integer.valueOf(0)
                : original.call(stack, component, fallback);
    }

    // Every return: vanilla leaves early for an item it doesn't know what to do with.
    @Inject(method = "createResult", at = @At("RETURN"))
    private void slopWeapons$noRepairCostLeft(CallbackInfo callback) {
        ItemStack result = getSlot(2).getItem();
        // Other items keep vanilla's repair costs.
        if (getSlot(0).getItem().getItem() instanceof WeaponItem && !result.isEmpty()) {
            result.set(DataComponents.REPAIR_COST, 0);
        }
    }
}
