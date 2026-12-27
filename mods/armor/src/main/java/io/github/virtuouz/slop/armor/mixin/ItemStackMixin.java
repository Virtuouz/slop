package io.github.virtuouz.slop.armor.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.virtuouz.slop.armor.impl.Armor;
import io.github.virtuouz.slop.armor.impl.ArmorTooltip;
import java.util.function.BiConsumer;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Adds what a roll changes to what an item gives its wearer, at the place where vanilla adds what
 * enchantments give. It holds for whoever wears the item, and shows in the tooltip.
 */
@Mixin(ItemStack.class)
public abstract class ItemStackMixin {
    @Inject(
            method =
                    "forEachModifier(Lnet/minecraft/world/entity/EquipmentSlot;Ljava/util/function/BiConsumer;)V",
            at = @At("TAIL"))
    private void slopArmor$add(
            EquipmentSlot slot,
            BiConsumer<Holder<Attribute>, AttributeModifier> consumer,
            CallbackInfo callback) {
        Armor.addModifiers((ItemStack) (Object) this, slot, consumer);
    }

    @Inject(
            method =
                    "forEachModifier(Lnet/minecraft/world/entity/EquipmentSlotGroup;Ljava/util/function/BiConsumer;)V",
            at = @At("TAIL"))
    private void slopArmor$add(
            EquipmentSlotGroup group,
            BiConsumer<Holder<Attribute>, AttributeModifier> consumer,
            CallbackInfo callback) {
        ItemStack stack = (ItemStack) (Object) this;
        Armor.slot(stack)
                .filter(slot -> EquipmentSlotGroup.bySlot(slot) == group)
                .ifPresent(slot -> Armor.addModifiers(stack, slot, consumer));
    }

    @ModifyReturnValue(method = "getMaxDamage", at = @At("RETURN"))
    private int slopArmor$durability(int usual) {
        return Armor.durability((ItemStack) (Object) this, usual);
    }

    /** Add up the lines only here. Equipment needs every modifier's own ID to take it off. */
    @WrapOperation(
            method = "addAttributeTooltips",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/item/ItemStack;forEachModifier(Lnet/minecraft/world/entity/EquipmentSlotGroup;Ljava/util/function/BiConsumer;)V"))
    private void slopArmor$totals(
            ItemStack stack,
            EquipmentSlotGroup group,
            BiConsumer<Holder<Attribute>, AttributeModifier> consumer,
            Operation<Void> original) {
        if (Armor.slot(stack).filter(slot -> EquipmentSlotGroup.bySlot(slot) == group).isEmpty()) {
            original.call(stack, group, consumer);
            return;
        }
        ArmorTooltip.Totals totals = new ArmorTooltip.Totals();
        original.call(stack, group, totals);
        totals.show(consumer);
    }
}
