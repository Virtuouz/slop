package io.github.virtuouz.slop.weapons.impl;

import io.github.virtuouz.slop.weapons.impl.effect.Harm;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.core.HolderLookup;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MerchantResultSlot;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSet;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;

/**
 * The one draw of vanilla's and other mods' weapons, made where an item is made and nowhere else.
 * An item that comes up empty is not marked in any way.
 */
public final class Draws {
    private Draws() {}

    /**
     * @param chance that it rolls at all
     * @param best the best rarity it may roll, if it is limited
     */
    public static void made(
            ItemStack stack,
            HolderLookup.Provider registries,
            RandomSource random,
            double chance,
            Optional<String> best) {
        if (!OtherKinds.canRoll(stack)
                || OtherRoll.present(stack)
                || random.nextDouble() >= chance) {
            return;
        }
        WeaponRoller.first(stack, registries, random, best);
    }

    /**
     * What takes a loot table's items, drawing for each on the way. Only chests and their like,
     * fishing and entities count: block drops and equipment are items that exist or aren't found.
     */
    public static Consumer<ItemStack> found(
            Consumer<ItemStack> consumer,
            LootContextParamSet source,
            ServerLevel level,
            Entity subject) {
        OtherWeapons settings = WeaponConfig.file().get().otherWeapons();
        double chance;
        if (source == LootContextParamSets.CHEST
                || source == LootContextParamSets.VAULT
                || source == LootContextParamSets.ARCHAEOLOGY) {
            chance = settings.chestChance();
        } else if (source == LootContextParamSets.FISHING) {
            chance = settings.fishingChance();
        } else if (source == LootContextParamSets.ENTITY && subject instanceof LivingEntity mob) {
            chance = dropChance(mob, settings);
        } else {
            return consumer;
        }
        return stack -> {
            // Not the table's own random numbers, so what else it gives stays the same.
            made(stack, level.registryAccess(), level.getRandom(), chance, Optional.empty());
            consumer.accept(stack);
        };
    }

    /** What a mob carried since it came, falling from it. */
    public static void dropped(Mob mob, ItemStack stack) {
        made(
                stack,
                mob.registryAccess(),
                mob.getRandom(),
                dropChance(mob, WeaponConfig.file().get().otherWeapons()),
                Optional.empty());
    }

    private static double dropChance(LivingEntity mob, OtherWeapons settings) {
        return Harm.isBoss(mob) ? settings.bossChance() : settings.mobChance();
    }

    /** A crafting result on its way out of the grid or the crafter. */
    public static void crafted(
            ItemStack stack,
            Iterable<ItemStack> inputs,
            HolderLookup.Provider registries,
            RandomSource random) {
        if (!fromParts(inputs)) {
            return;
        }
        OtherWeapons settings = WeaponConfig.file().get().otherWeapons();
        made(
                stack,
                registries,
                random,
                settings.craftedChance(),
                Optional.of(settings.craftedMaxRarity()));
    }

    /** Making a weapon out of weapons, such as a repair, makes nothing new. */
    public static boolean fromParts(Iterable<ItemStack> inputs) {
        for (ItemStack input : inputs) {
            if (input.getItem() instanceof WeaponItem
                    || OtherRoll.present(input)
                    || !input.isEmpty()
                            && input.getMaxStackSize() == 1
                            && OtherKinds.hand(input).damage() > 1) {
                return false;
            }
        }
        return true;
    }

    /** A player is taking what lies in a result slot. */
    public static void taken(
            Player player, Slot slot, ItemStack stack, Iterable<ItemStack> inputs) {
        if (player.level().isClientSide()) {
            return;
        }
        if (slot instanceof ResultSlot) {
            crafted(stack, inputs, player.registryAccess(), player.getRandom());
        } else if (slot instanceof MerchantResultSlot) {
            made(
                    stack,
                    player.registryAccess(),
                    player.getRandom(),
                    WeaponConfig.file().get().otherWeapons().tradeChance(),
                    Optional.empty());
        }
    }
}
