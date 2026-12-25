package io.github.virtuouz.slop.weapons.impl;

import io.github.virtuouz.slop.core.api.combat.WeaponGuard;
import io.github.virtuouz.slop.weapons.impl.data.Material;
import io.github.virtuouz.slop.weapons.impl.data.Part;
import io.github.virtuouz.slop.weapons.impl.data.Trade;
import io.github.virtuouz.slop.weapons.impl.data.TradeData;
import io.github.virtuouz.slop.weapons.impl.data.WeaponRegistries;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** What a weapon's materials give and take, worked out and said in words. */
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
        Trade trade = acting(player.registryAccess(), stack, true);
        return new WeaponGuard(trade.blockLeak(), trade.blockCost());
    }

    /**
     * What the weapon in hand gains and pays, what it gains first. Vanilla lists armor and
     * knockback resistance itself.
     */
    static List<Component> describe(Trade trade) {
        List<Component> lines = new ArrayList<>();
        factor(lines, "block_leak", trade.blockLeak(), false);
        factor(lines, "block_cost", trade.blockCost(), false);
        factor(lines, "damage", trade.damage(), true);
        factor(lines, "durability", trade.durability(), true);
        return lines;
    }

    /** What changes with other materials, what gets better first. Durability is said in hits. */
    static List<Component> changes(Trade before, Trade after) {
        List<Component> lines = new ArrayList<>();
        factor(lines, "change.damage", ratio(before.damage(), after.damage()), true);
        factor(lines, "block_leak", ratio(before.blockLeak(), after.blockLeak()), false);
        factor(lines, "block_cost", ratio(before.blockCost(), after.blockCost()), false);
        added(lines, "change.armor", after.armor() - before.armor());
        added(
                lines,
                "change.knockback",
                Math.round((after.knockbackResistance() - before.knockbackResistance()) * 100));
        lines.sort((a, b) -> Boolean.compare(isWorse(a), isWorse(b)));
        return lines;
    }

    private static double ratio(double before, double after) {
        // From nothing there is no ratio to tell; only a pack can come here.
        return before == 0 ? 1 : after / before;
    }

    private static void factor(
            List<Component> lines, String what, double factor, boolean moreIsBetter) {
        long percent = Math.round(Math.abs(factor - 1) * 100);
        if (percent > 0) {
            lines.add(line(what, factor > 1, factor > 1 == moreIsBetter, Long.toString(percent)));
        }
    }

    private static void added(List<Component> lines, String what, double amount) {
        String number = number(Math.abs(amount));
        if (!number.equals("0")) {
            lines.add(line(what, amount > 0, amount > 0, number));
        }
    }

    private static Component line(String what, boolean more, boolean better, String number) {
        return Component.translatable(
                        "tooltip.slop_weapons.trade." + what + (more ? ".more" : ".less"), number)
                .withStyle(better ? ChatFormatting.DARK_GREEN : ChatFormatting.RED);
    }

    private static boolean isWorse(Component line) {
        return ChatFormatting.RED.getColor().equals(line.getStyle().getColor().getValue());
    }

    private static String number(double value) {
        return String.format(Locale.ROOT, "%.1f", value).replaceAll("\\.0$", "");
    }
}
