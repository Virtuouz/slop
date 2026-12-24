package io.github.virtuouz.slop.weapons.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.virtuouz.slop.weapons.impl.AnvilReroll;
import io.github.virtuouz.slop.weapons.impl.WeaponComponent;
import io.github.virtuouz.slop.weapons.impl.WeaponItem;
import io.github.virtuouz.slop.weapons.impl.Weapons;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.ItemCombinerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Repair with the weapon's material, the re-roll, and none of vanilla's enchantments or rising
 * repair costs, not even in creative mode.
 */
@Mixin(AnvilMenu.class)
public abstract class AnvilMenuMixin extends ItemCombinerMenu {
    @Shadow @Final private DataSlot cost;
    @Shadow private int repairItemCountCost;
    @Shadow private String itemName;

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
    private void slopWeapons$finish(CallbackInfo callback) {
        ItemStack weapon = getSlot(0).getItem();
        ItemStack addition = getSlot(1).getItem();
        boolean own = weapon.getItem() instanceof WeaponItem;
        if (own && (addition.has(DataComponents.STORED_ENCHANTMENTS) || addition.isEnchanted())) {
            getSlot(2).set(ItemStack.EMPTY);
            cost.set(0);
            return;
        }
        AnvilReroll.offer(player, weapon, addition, itemName)
                .ifPresent(offer -> {
                    repairItemCountCost = offer.materials();
                    cost.set(offer.levels());
                    getSlot(2).set(offer.preview());
                    broadcastChanges();
                });
        // Other items keep vanilla's repair costs and enchanting.
        if (!own) {
            return;
        }
        ItemStack result = getSlot(2).getItem();
        if (!result.isEmpty()) {
            result.set(DataComponents.REPAIR_COST, 0);
        }
    }

    // Vanilla refuses a free result, and doesn't look at the material again.
    @Inject(method = "mayPickup", at = @At("HEAD"), cancellable = true)
    private void slopWeapons$mayTake(
            Player taker, boolean hasStack, CallbackInfoReturnable<Boolean> callback) {
        if (getSlot(2).getItem().has(WeaponComponent.PREVIEW)) {
            callback.setReturnValue(
                    AnvilReroll.paid(getSlot(1).getItem(), repairItemCountCost)
                            && (taker.hasInfiniteMaterials()
                                    || taker.experienceLevel >= cost.get()));
        }
    }

    // The roll: only now, with the item on its way to the player.
    @Inject(method = "onTake", at = @At("HEAD"))
    private void slopWeapons$roll(Player taker, ItemStack taken, CallbackInfo callback) {
        AnvilReroll.reveal(taker, taken);
    }
}
