package io.github.virtuouz.slop.weapons.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.virtuouz.slop.weapons.impl.WeaponItem;
import io.github.virtuouz.slop.weapons.impl.Weapons;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.player.Inventory;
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

/** Repair with the weapon's material, and no enchantments, not even in creative mode. */
@Mixin(AnvilMenu.class)
public abstract class AnvilMenuMixin extends ItemCombinerMenu {
    @Shadow @Final private DataSlot cost;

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

    @Inject(method = "createResult", at = @At("TAIL"))
    private void slopWeapons$refuseEnchantments(CallbackInfo callback) {
        ItemStack addition = getSlot(1).getItem();
        if (getSlot(0).getItem().getItem() instanceof WeaponItem
                && (addition.has(DataComponents.STORED_ENCHANTMENTS) || addition.isEnchanted())) {
            getSlot(2).set(ItemStack.EMPTY);
            cost.set(0);
        }
    }
}
