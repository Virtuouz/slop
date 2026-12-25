package io.github.virtuouz.slop.armor.mixin;

import io.github.virtuouz.slop.armor.impl.Armor;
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
}
