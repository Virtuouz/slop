package io.github.virtuouz.slop.core.api.gear.tooltip;

import io.github.virtuouz.slop.core.api.gear.EffectData;
import io.github.virtuouz.slop.core.api.gear.GearEffect;
import io.github.virtuouz.slop.core.api.gear.effect.Action;
import io.github.virtuouz.slop.core.api.gear.effect.Condition;
import io.github.virtuouz.slop.core.api.gear.gem.GemSocket;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;

/** The parts of a tooltip that show what gear has: effects with their numbers, and gems. */
public final class GearTooltip {
    private GearTooltip() {}

    /** An effect's name, and under it what it does with its numbers. */
    public static void effect(List<Component> lines, GearEffect effect) {
        if (effect.data().isEmpty()) {
            lines.add(
                    Component.translatable(
                                    "tooltip.slop_weapons.unknown.effect", effect.id().toString())
                            .withStyle(ChatFormatting.GRAY));
            return;
        }
        boolean awake = effect.asleep().isEmpty();
        MutableComponent name =
                Component.translatableWithFallback(
                        effect.id().toLanguageKey("effect"), effect.id().getPath());
        effect.asleep().ifPresent(reason -> name.append(" - ").append(reason));
        lines.add(name.withStyle(awake ? ChatFormatting.GOLD : ChatFormatting.GRAY));
        TooltipLines.add(
                lines,
                Component.literal(" ")
                        .append(describe(effect.data().get(), effect.strength()))
                        .withStyle(awake ? ChatFormatting.GRAY : ChatFormatting.DARK_GRAY));
    }

    /**
     * The gems set in a piece, each with what it does, then its empty slots.
     *
     * @param empty how many slots are free
     */
    public static void gems(List<Component> lines, List<GemSocket> sockets, int empty) {
        for (GemSocket socket : sockets) {
            MutableComponent name = gemName(socket.id());
            socket.asleep().ifPresent(reason -> name.append(" - ").append(reason));
            boolean awake = socket.asleep().isEmpty();
            lines.add(
                    awake
                            ? name.withStyle(
                                    style -> style.withColor(socket.data().orElseThrow().color()))
                            : name.withStyle(ChatFormatting.GRAY));
            socket.data()
                    .ifPresent(gem ->
                            gem.behavior()
                                    .describe()
                                    .forEach(line ->
                                            TooltipLines.add(
                                                    lines,
                                                    Component.literal(" ")
                                                            .append(line)
                                                            .withStyle(
                                                                    awake
                                                                            ? ChatFormatting.GRAY
                                                                            : ChatFormatting
                                                                                    .DARK_GRAY))));
        }
        for (int i = 0; i < empty; i++) {
            lines.add(
                    Component.translatable("tooltip.slop_weapons.empty_slot")
                            .withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    public static MutableComponent gemName(ResourceLocation gem) {
        return Component.translatableWithFallback(
                Util.makeDescriptionId("gem", gem), gem.toString());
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
