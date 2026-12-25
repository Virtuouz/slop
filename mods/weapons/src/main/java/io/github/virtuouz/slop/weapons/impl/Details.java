package io.github.virtuouz.slop.weapons.impl;

import java.util.List;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import net.minecraft.network.chat.Component;

/**
 * The lines of a weapon's tooltip that are more than a glance needs. The player's game may hand in
 * a mark, which a tooltip mod reads to fold them away; without one they are ordinary lines, which
 * the player's game wraps itself.
 */
public final class Details {
    private static UnaryOperator<Component> mark = UnaryOperator.identity();

    private static Function<Component, List<Component>> wrap = List::of;

    private Details() {}

    public static void markWith(UnaryOperator<Component> newMark) {
        mark = newMark;
    }

    public static void wrapWith(Function<Component, List<Component>> newWrap) {
        wrap = newWrap;
    }

    static void add(List<Component> lines, Component line) {
        wrap.apply(line).forEach(part -> lines.add(mark.apply(part)));
    }
}
