package io.github.virtuouz.slop.core.api.gear.tooltip;

import java.util.List;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import net.minecraft.network.chat.Component;

/**
 * The lines of a tooltip of gear that are more than a glance needs. The player's game may hand in a
 * mark, which a tooltip mod reads to fold them away; without one they are ordinary lines, which the
 * player's game wraps itself.
 */
public final class TooltipLines {
    private static UnaryOperator<Component> mark = UnaryOperator.identity();

    private static Function<Component, List<Component>> wrap = List::of;

    public enum Kind {
        RARITY,
        STATS,
        PARTS,
        EFFECT,
        GEM,
        ENCHANTMENT,
        ABILITY,
        SET,
        TRIM,
        FLAVOR
    }

    @FunctionalInterface
    public interface Grouping {
        Component line(Kind kind, Component text, boolean detail);
    }

    private static final Grouping PLAIN = (kind, text, detail) -> detail ? mark.apply(text) : text;

    private static Grouping grouping = PLAIN;

    public static boolean grouped() {
        return grouping != PLAIN;
    }

    public static void groupWith(Grouping provider) {
        grouping = provider;
    }

    public static void title(List<Component> lines, Kind kind, Component line) {
        if (kind == Kind.FLAVOR) {
            wrap.apply(line).forEach(part -> lines.add(grouping.line(kind, part, false)));
        } else {
            lines.add(grouping.line(kind, line, false));
        }
    }

    public static void detail(List<Component> lines, Kind kind, Component line) {
        wrap.apply(line).forEach(part -> lines.add(grouping.line(kind, part, true)));
    }

    private TooltipLines() {}

    public static void markWith(UnaryOperator<Component> newMark) {
        mark = newMark;
    }

    public static void wrapWith(Function<Component, List<Component>> newWrap) {
        wrap = newWrap;
    }

    public static void add(List<Component> lines, Component line) {
        wrap.apply(line).forEach(part -> lines.add(mark.apply(part)));
    }
}
