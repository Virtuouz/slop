package io.github.virtuouz.slop.core.impl.gear;

import io.github.virtuouz.slop.core.api.gear.GearDraw;
import io.github.virtuouz.slop.core.api.gear.GearMod;
import io.github.virtuouz.slop.core.api.gear.GearSource;
import java.util.List;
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

/** Where items are made and found: asks every mod with a {@link GearDraw}. */
public final class GearDraws {
    private GearDraws() {}

    private static List<GearDraw> all() {
        return GearMods.all().stream().map(GearMod::draw).flatMap(Optional::stream).toList();
    }

    private static void draw(
            ItemStack stack,
            GearSource source,
            HolderLookup.Provider registries,
            RandomSource random) {
        all().forEach(draw -> draw.draw(stack, source, registries, random));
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
        GearSource from;
        if (source == LootContextParamSets.CHEST
                || source == LootContextParamSets.VAULT
                || source == LootContextParamSets.ARCHAEOLOGY) {
            from = GearSource.CHEST;
        } else if (source == LootContextParamSets.FISHING) {
            from = GearSource.FISHING;
        } else if (source == LootContextParamSets.ENTITY && subject instanceof LivingEntity mob) {
            from = from(mob);
        } else {
            return consumer;
        }
        return stack -> {
            // Not the table's own random numbers, so what else it gives stays the same.
            draw(stack, from, level.registryAccess(), level.getRandom());
            consumer.accept(stack);
        };
    }

    /** What a mob carried since it came, falling from it. */
    public static void dropped(Mob mob, ItemStack stack) {
        draw(stack, from(mob), mob.registryAccess(), mob.getRandom());
    }

    private static GearSource from(LivingEntity mob) {
        return Harm.isBoss(mob) ? GearSource.BOSS : GearSource.MOB;
    }

    /** A crafting result on its way out of the grid or the crafter. */
    public static void crafted(
            ItemStack stack,
            Iterable<ItemStack> inputs,
            HolderLookup.Provider registries,
            RandomSource random) {
        for (GearDraw draw : all()) {
            boolean fromGear = false;
            for (ItemStack input : inputs) {
                fromGear |= !input.isEmpty() && draw.isGear(input);
            }
            if (!fromGear) {
                draw.draw(stack, GearSource.CRAFTED, registries, random);
            }
        }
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
            draw(stack, GearSource.TRADE, player.registryAccess(), player.getRandom());
        }
    }

    /** Whether combining this item into another would lose what was rolled on it. */
    public static boolean hasRoll(ItemStack stack) {
        return !stack.isEmpty() && GearMods.all().stream().anyMatch(mod -> mod.hasRoll(stack));
    }
}
