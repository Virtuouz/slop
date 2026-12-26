package io.github.virtuouz.slop.weapons.impl;

import io.github.virtuouz.slop.core.api.combat.WeaponGuard;
import io.github.virtuouz.slop.weapons.impl.data.Material;
import io.github.virtuouz.slop.weapons.impl.data.Part;
import io.github.virtuouz.slop.weapons.impl.data.Trade;
import io.github.virtuouz.slop.weapons.impl.data.TradeData;
import io.github.virtuouz.slop.weapons.impl.data.WeaponRegistries;
import java.util.Optional;
import net.minecraft.core.HolderLookup;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** What a weapon's materials give and take. {@link Numbers} says what comes out. */
public final class Trades {
    private Trades() {}

    /**
     * What one material gives and takes: its own numbers, else its family's.
     *
     * @param engine whether Slop Combat is there
     * @param spells whether there are lesser spells
     */
    public static Trade of(
            HolderLookup.Provider registries, Material material, boolean engine, boolean spells) {
        TradeData family =
                WeaponRegistries.get(registries, WeaponRegistries.FAMILIES, material.family())
                        .orElse(TradeData.NONE);
        return material.trade().or(family).trade(engine, spells);
    }

    /** What a whole weapon's materials do. One without a known material is like metal. */
    public static Trade of(
            HolderLookup.Provider registries, WeaponData data, boolean engine, boolean spells) {
        return Trade.of(
                of(registries, data.material(Part.Slot.BLADE), engine, spells),
                of(registries, data.material(Part.Slot.HANDLE), engine, spells));
    }

    private static Trade of(
            HolderLookup.Provider registries,
            Optional<ResourceLocation> material,
            boolean engine,
            boolean spells) {
        return material.flatMap(
                        id -> WeaponRegistries.get(registries, WeaponRegistries.MATERIALS, id))
                .map(found -> of(registries, found, engine, spells))
                .orElse(Trade.NONE);
    }

    /** What acts now. Other mods' weapons never gain or pay, and a broken weapon does nothing. */
    static Trade acting(HolderLookup.Provider registries, ItemStack stack, boolean engine) {
        return stack.getItem() instanceof WeaponItem && !Weapons.isBroken(stack)
                ? of(registries, Weapons.data(stack), engine, LesserSpells.exist())
                : Trade.NONE;
    }

    /** For the combat engine, which asks only when it is there. */
    public static WeaponGuard guard(ServerPlayer player, ItemStack stack) {
        return guardOf(player.registryAccess(), stack);
    }

    /** What its materials and its own roll change about blocks. The engine keeps the limits. */
    static WeaponGuard guardOf(HolderLookup.Provider registries, ItemStack stack) {
        Trade trade = acting(registries, stack, true);
        double block = Weapons.isBroken(stack) ? 1 : Weapons.rolled(stack).block();
        return new WeaponGuard(trade.blockLeak() / block, trade.blockCost() / block);
    }
}
