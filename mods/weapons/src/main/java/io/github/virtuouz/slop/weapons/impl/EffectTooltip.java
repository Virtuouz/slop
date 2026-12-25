package io.github.virtuouz.slop.weapons.impl;

import io.github.virtuouz.slop.core.api.gear.EffectData;
import io.github.virtuouz.slop.core.api.gear.GearEffect;
import io.github.virtuouz.slop.core.api.gear.effect.Action;
import io.github.virtuouz.slop.core.api.gear.effect.Condition;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;

/** An effect in a weapon's tooltip: its name, and under it what it does with its numbers. */
final class EffectTooltip {
    private EffectTooltip() {}

    static void add(List<Component> lines, GearEffect effect) {
        if (effect.data().isEmpty()) {
            lines.add(WeaponItem.name("effect", effect.id(), false).withStyle(ChatFormatting.GRAY));
            return;
        }
        boolean awake = effect.asleep().isEmpty();
        MutableComponent name =
                Component.translatableWithFallback(
                        effect.id().toLanguageKey("effect"), effect.id().getPath());
        effect.asleep().ifPresent(reason -> name.append(" - ").append(reason));
        lines.add(name.withStyle(awake ? ChatFormatting.GOLD : ChatFormatting.GRAY));
        Details.add(
                lines,
                Component.literal(" ")
                        .append(describe(effect.data().get(), effect.strength()))
                        .withStyle(awake ? ChatFormatting.GRAY : ChatFormatting.DARK_GRAY));
    }

    private static Component describe(EffectData effect, double strength) {
        if (effect.oneHanded()) {
            return Component.translatable("tooltip.slop_weapons.one_handed");
        }
        if (effect.attribute().isPresent()) {
            boolean part =
                    effect.operation().orElseThrow() != AttributeModifier.Operation.ADD_VALUE;
            double shown = Math.round((part ? strength * 100 : strength) * 10) / 10.0;
            var attribute = BuiltInRegistries.ATTRIBUTE.get(effect.attribute().get());
            return Component.translatable(
                    part ? "tooltip.slop_weapons.boost.percent" : "tooltip.slop_weapons.boost",
                    Double.toString(shown),
                    Component.translatable(attribute.getDescriptionId()));
        }
        MutableComponent text = effect.trigger().orElseThrow().describe().copy();
        if (effect.chance() < 1) {
            text.append(
                    Component.translatable(
                            "tooltip.slop_weapons.chance",
                            Long.toString(Math.round(effect.chance() * 100))));
        }
        for (Condition condition : effect.conditions()) {
            text.append(" ").append(condition.describe());
        }
        text.append(": ");
        boolean first = true;
        for (Action action : effect.actions()) {
            if (!first) {
                text.append(", ");
            }
            text.append(action.describe(strength));
            first = false;
        }
        return text;
    }
}
