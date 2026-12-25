package io.github.virtuouz.slop.armor.impl.trim;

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
