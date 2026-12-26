package io.github.virtuouz.slop.armor.impl;

import io.github.virtuouz.slop.armor.SlopArmor;
import io.github.virtuouz.slop.armor.impl.shell.ShellTooltip;
import io.github.virtuouz.slop.core.api.gear.Gear;
import io.github.virtuouz.slop.core.api.gear.GearEffect;
import io.github.virtuouz.slop.core.api.gear.GearPiece;
import io.github.virtuouz.slop.core.api.gear.GearSlot;
import io.github.virtuouz.slop.core.api.gear.GearSource;
import io.github.virtuouz.slop.core.api.gear.Rarity;
import io.github.virtuouz.slop.core.api.gear.gem.GemSocket;
import io.github.virtuouz.slop.core.api.gear.tooltip.GearTooltip;
import io.github.virtuouz.slop.core.api.gear.tooltip.TooltipLines;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** What a roll adds to the tooltip of a piece of armor. */
public final class ArmorTooltip {
    /** The hit that the worth of armor is explained with. */
    private static final double HIT = 40;

    // What vanilla divides armor points by to get the part of a hit they stop.
    private static final double POINTS = 25;
    private static final int TOP_TIER = 5;

    // The player's game says who looks at tooltips; a server has nobody.
    private static Supplier<Player> viewer = () -> null;

    private ArmorTooltip() {}

    public static void viewer(Supplier<Player> player) {
        viewer = player;
    }

    /** What the roll says, and the weight if there is a combat engine for it. */
    public static List<Component> lines(
            ItemStack stack, HolderLookup.Provider registries, Optional<GearSource> result) {
        List<Component> lines = rollLines(stack, registries, result);
        ShellTooltip.add(lines, stack, registries, viewer.get(), ArmorSettings.shown().engine());
        WeightTooltip.add(lines, stack, viewer.get(), ArmorSettings.shown());
        Outfit.add(lines, stack, registries, viewer.get(), ArmorSettings.shown());
        return lines;
    }

    /**
     * @param result what lies in the result slot of a crafting grid or a trade, if it is this stack
     */
    private static List<Component> rollLines(
            ItemStack stack, HolderLookup.Provider registries, Optional<GearSource> result) {
        List<Component> lines = new ArrayList<>();
        ArmorSettings settings = ArmorSettings.shown();
        ArmorConfig config = settings.config();
        if (!ArmorRoll.present(stack)) {
            boolean may = result.map(source -> config.chances().of(source) > 0).orElse(false);
            if (may && Armor.canRoll(stack, config)) {
                GearTooltip.mayRoll(lines);
            }
            return lines;
        }
        Optional<EquipmentSlot> worn = Armor.slot(stack);
        if (worn.isEmpty()) {
            return lines;
        }
        EquipmentSlot slot = worn.get();
        ArmorRoll roll = Armor.roll(stack);
        boolean unrolled = stack.has(ArmorReroll.PREVIEW);
        rarity(lines, roll.rarity(), Armor.rarity(stack, registries), unrolled);
        worth(lines, Armor.bonus(stack, config));
        for (GearEffect effect : Armor.effects(stack, Armor.gearSlot(slot), registries, settings)) {
            GearTooltip.effect(lines, effect);
        }
        double cost = Armor.cost(stack, slot, settings);
        if (cost > 0) {
            TooltipLines.add(
                    lines,
                    Component.translatable("tooltip.slop_armor.cost", number(cost))
                            .withStyle(ChatFormatting.DARK_GRAY));
        }
        if (unrolled) {
            GearTooltip.reroll(lines, roll.gems(), ArmorRoller.fewestGemSlots(registries));
        } else {
            gems(lines, stack, slot, registries, config);
        }
        return lines;
    }

    /**
     * The rarity in its color. The tier is a value for loot, and players never see it.
     *
     * @param unrolled whether this is the anvil's stand-in for a roll that is still to come
     */
    private static void rarity(
            List<Component> lines,
            Optional<ResourceLocation> id,
            Optional<Rarity> data,
            boolean unrolled) {
        if (id.isEmpty() && !unrolled) {
            return;
        }
        MutableComponent line = Component.empty();
        id.ifPresent(found -> line.append(GearTooltip.name("rarity", found, data.isPresent())));
        if (unrolled) {
            line.append(id.isPresent() ? " - ???" : "???");
        }
        lines.add(
                data.map(found -> line.withStyle(style -> style.withColor(found.color())))
                        .orElseGet(() -> line.withStyle(ChatFormatting.GRAY)));
    }

    /** What the armor bar can't show, as it is full with netherite. */
    private static void worth(List<Component> lines, double bonus) {
        if (!(bonus > 0)) {
            return;
        }
        lines.add(
                Component.translatable(
                                "tooltip.slop_armor.worth",
                                number(bonus),
                                number(bonus / POINTS * HIT),
                                number(HIT))
                        .withStyle(ChatFormatting.BLUE));
        TooltipLines.add(
                lines,
                Component.translatable("tooltip.slop_armor.worth.why")
                        .withStyle(ChatFormatting.DARK_GRAY));
    }

    private static void gems(
            List<Component> lines,
            ItemStack stack,
            EquipmentSlot slot,
            HolderLookup.Provider registries,
            ArmorConfig config) {
        Player player = viewer.get();
        List<GearPiece> pieces = new ArrayList<>();
        int place = -1;
        if (player != null) {
            for (GearPiece piece : Gear.worn(player)) {
                if (piece.stack() == stack) {
                    place = pieces.size();
                }
                pieces.add(piece);
            }
        }
        if (place < 0) {
            // Not worn: shown as if it were the only one.
            pieces = List.of(new Shown(stack, Armor.gearSlot(slot), registries, config));
            place = 0;
        }
        List<GemSocket> sockets = Gear.sockets(registries, pieces).get(place);
        GearTooltip.gems(
                lines, sockets, Armor.gemSlots(stack, registries, config) - sockets.size());
    }

    private record Shown(
            ItemStack stack, GearSlot slot, HolderLookup.Provider registries, ArmorConfig config)
            implements GearPiece {
        @Override
        public List<GearEffect> effects() {
            return List.of();
        }

        @Override
        public List<ResourceLocation> gems() {
            return Armor.roll(stack).gems();
        }

        @Override
        public int gemSlots() {
            return Armor.gemSlots(stack, registries, config);
        }
    }

    /** Two decimals at most, and none for whole numbers. */
    public static String number(double value) {
        double rounded = Math.round(value * 100) / 100.0;
        return rounded == Math.rint(rounded)
                ? Long.toString((long) rounded)
                : Double.toString(rounded);
    }

    /**
     * Which frame the tooltip wears with Slop Tooltips: IDs of tooltip styles, the most special
     * first. The first one that a file describes counts.
     */
    public static List<ResourceLocation> frames(ItemStack stack) {
        Optional<ResourceLocation> rarity = Armor.roll(stack).rarity();
        if (rarity.isEmpty()) {
            return List.of();
        }
        ResourceLocation frame = rarity.get().withPrefix("rarity/");
        return Armor.tier(stack) >= TOP_TIER
                ? List.of(SlopArmor.id("tier/" + TOP_TIER), frame)
                : List.of(frame);
    }
}
