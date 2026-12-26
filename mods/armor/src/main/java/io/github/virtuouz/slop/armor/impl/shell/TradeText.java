package io.github.virtuouz.slop.armor.impl.shell;

import io.github.virtuouz.slop.armor.impl.ArmorTooltip;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

/** What a material gains and pays, in words. */
public final class TradeText {
    private TradeText() {}

    /**
     * All of it, what is better first.
     *
     * @param engine whether there is a combat engine; without one there are no blocks
     */
    public static List<Component> all(ShellMaterial.Trade trade, boolean engine) {
        List<Component> lines = new ArrayList<>();
        change(lines, "knockback", trade.knockbackResistance(), true);
        lines.addAll(blocks(trade, engine));
        change(lines, "damage", trade.damage() - 1, true);
        change(lines, "durability", trade.durability() - 1, true);
        if (trade.armor() != 0) {
            lines.add(
                    Component.translatable(
                                    "trade.slop_armor.armor.less",
                                    ArmorTooltip.number(-trade.armor()))
                            .withStyle(ChatFormatting.RED));
        }
        return lines;
    }

    /** What the game's own list of an item's values doesn't show. */
    static List<Component> blocks(ShellMaterial.Trade trade, boolean engine) {
        List<Component> lines = new ArrayList<>();
        if (engine) {
            change(lines, "block_leak", trade.blockLeak() - 1, false);
            change(lines, "block_cost", trade.blockCost() - 1, false);
        }
        return lines;
    }

    private static void change(
            List<Component> lines, String what, double part, boolean moreIsBetter) {
        long percent = Math.round(Math.abs(part) * 100);
        if (percent > 0) {
            lines.add(
                    Component.translatable(
                                    "trade.slop_armor." + what + (part > 0 ? ".more" : ".less"),
                                    percent)
                            .withStyle(
                                    part > 0 == moreIsBetter
                                            ? ChatFormatting.DARK_GREEN
                                            : ChatFormatting.RED));
        }
    }
}
