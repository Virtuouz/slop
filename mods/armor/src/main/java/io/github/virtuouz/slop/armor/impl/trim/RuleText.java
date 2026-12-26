package io.github.virtuouz.slop.armor.impl.trim;

import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** How rules show their numbers. */
final class RuleText {
    private RuleText() {}

    /** The rule's sentence, {@code rule.<namespace>.<path>}, with these values. */
    static Component line(ResourceLocation rule, Object... values) {
        return Component.translatable(rule.toLanguageKey("rule"), values);
    }

    /** Rolls belong to a combat engine. Without one the line says that nothing will happen. */
    static Component needsRolls(Component line) {
        return CombatSignals.isActive()
                ? line
                : line.copy()
                        .append(" ")
                        .append(Component.translatable("trim.slop_armor.no_rolls"));
    }

    static String percent(List<Double> steps, int step) {
        return number(steps.get(step - 1) * 100);
    }

    static String number(List<Double> steps, int step) {
        return number(steps.get(step - 1));
    }

    /** Two decimals at most, and none for whole numbers. */
    static String number(double value) {
        double rounded = Math.round(value * 100) / 100.0;
        return rounded == Math.rint(rounded)
                ? Long.toString((long) rounded)
                : Double.toString(rounded);
    }
}
