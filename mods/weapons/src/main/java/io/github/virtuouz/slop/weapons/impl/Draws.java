package io.github.virtuouz.slop.weapons.impl;

import io.github.virtuouz.slop.core.api.gear.GearChances;
import io.github.virtuouz.slop.core.api.gear.GearDraw;
import io.github.virtuouz.slop.core.api.gear.GearSource;
import java.util.Optional;
import net.minecraft.core.HolderLookup;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;

/** The one draw of vanilla's and other mods' weapons. */
final class Draws implements GearDraw {
    @Override
    public void draw(
            ItemStack stack,
            GearSource source,
            HolderLookup.Provider registries,
            RandomSource random) {
        if (canRoll(stack)
                && random.nextDouble()
                        < WeaponConfig.file().get().otherWeapons().chances().of(source)) {
            roll(stack, source, registries, random);
        }
    }

    private static boolean canRoll(ItemStack stack) {
        return OtherKinds.canRoll(stack) && !OtherRoll.present(stack);
    }

    @Override
    public void roll(
            ItemStack stack,
            GearSource source,
            HolderLookup.Provider registries,
            RandomSource random) {
        if (!canRoll(stack)) {
            return;
        }
        GearChances chances = WeaponConfig.file().get().otherWeapons().chances();
        WeaponRoller.first(
                stack,
                registries,
                random,
                source,
                source == GearSource.CRAFTED
                        ? Optional.of(chances.craftedMaxRarity())
                        : Optional.empty());
    }

    @Override
    public boolean isGear(ItemStack ingredient) {
        return ingredient.getItem() instanceof WeaponItem
                || OtherRoll.present(ingredient)
                || ingredient.getMaxStackSize() == 1 && OtherKinds.hand(ingredient).damage() > 1;
    }
}
