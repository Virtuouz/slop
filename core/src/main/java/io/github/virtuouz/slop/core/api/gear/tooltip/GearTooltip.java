package io.github.virtuouz.slop.core.api.gear.tooltip;

import io.github.virtuouz.slop.core.api.gear.EffectData;
import io.github.virtuouz.slop.core.api.gear.GearEffect;
import io.github.virtuouz.slop.core.api.gear.Rarity;
import io.github.virtuouz.slop.core.api.gear.effect.Action;
import io.github.virtuouz.slop.core.api.gear.effect.Condition;
import io.github.virtuouz.slop.core.api.gear.gem.GemSocket;
import io.github.virtuouz.slop.core.api.gear.tooltip.TooltipLines.Kind;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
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

    /**
     * The name of something from a data file, such as {@code rarity.<namespace>.<path>}.
     *
     * @param known whether a file describes it
     */
    public static MutableComponent name(String kind, ResourceLocation id, boolean known) {
        return known
                ? Component.translatable(Util.makeDescriptionId(kind, id))
                : Component.translatable("tooltip.slop_weapons.unknown." + kind, id.toString());
    }

    /**
     * The rarity in its color. How good the piece is as a whole is a number for loot, which players
     * never see.
     *
     * @param data the rarity's file, if it could be read
     * @param unrolled whether this is the anvil's stand-in for a roll that is still to come
     */
    public static void rarity(
            List<Component> lines,
            Optional<ResourceLocation> rarity,
            Optional<Rarity> data,
            boolean unrolled) {
        if (rarity.isEmpty() && !unrolled) {
            return;
        }
        MutableComponent line = Component.empty();
        rarity.ifPresent(id -> line.append(name("rarity", id, data.isPresent())));
        if (unrolled) {
            line.append(rarity.isPresent() ? " - ???" : "???");
        }
        TooltipLines.title(
                lines,
                Kind.RARITY,
                data.map(found -> line.withStyle(style -> style.withColor(found.color())))
                        .orElseGet(() -> line.withStyle(ChatFormatting.GRAY)));
    }

    /** For an item that may get a roll as it is taken. */
    public static void mayRoll(List<Component> lines) {
        lines.add(
                Component.translatable("tooltip.slop_weapons.may_roll")
                        .withStyle(ChatFormatting.GOLD));
    }

    /**
     * What is unknown about the anvil's stand-in, with a warning for gems that may not fit.
     *
     * @param slots the fewest gem slots the roll can end with
     */
    public static void reroll(
            List<Component> lines, List<ResourceLocation> gems, OptionalInt slots) {
        lines.add(
                Component.translatable("tooltip.slop_weapons.reroll")
                        .withStyle(ChatFormatting.GOLD));
        if (slots.isPresent() && gems.size() > slots.getAsInt()) {
            lines.add(
                    Component.translatable("tooltip.slop_weapons.reroll.gems")
                            .withStyle(ChatFormatting.RED));
            gems.subList(slots.getAsInt(), gems.size())
                    .forEach(gem -> lines.add(gemName(gem).withStyle(ChatFormatting.RED)));
        }
    }

    /** An effect's name, and under it what it does with its numbers. */
    public static void effect(List<Component> lines, GearEffect effect) {
        if (effect.data().isEmpty()) {
            TooltipLines.title(
                    lines,
                    Kind.EFFECT,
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
        TooltipLines.title(
                lines,
                Kind.EFFECT,
                name.withStyle(awake ? ChatFormatting.GOLD : ChatFormatting.GRAY));
        TooltipLines.detail(
                lines,
                Kind.EFFECT,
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
            TooltipLines.title(
                    lines,
                    Kind.GEM,
                    awake
                            ? name.withStyle(
                                    style -> style.withColor(socket.data().orElseThrow().color()))
                            : name.withStyle(ChatFormatting.GRAY));
            socket.data()
                    .ifPresent(gem ->
                            gem.behavior()
                                    .describe()
                                    .forEach(line ->
                                            TooltipLines.detail(
                                                    lines,
                                                    Kind.GEM,
                                                    Component.literal(" ")
                                                            .append(line)
                                                            .withStyle(
                                                                    awake
                                                                            ? ChatFormatting.GRAY
                                                                            : ChatFormatting
                                                                                    .DARK_GRAY))));
        }
        for (int i = 0; i < empty; i++) {
            TooltipLines.title(
                    lines,
                    Kind.GEM,
                    Component.translatable("tooltip.slop_weapons.empty_slot")
                            .withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    public static MutableComponent gemName(ResourceLocation gem) {
        return Component.translatableWithFallback(
                Util.makeDescriptionId("gem", gem), gem.toString());
    }

    /** What an effect does at this strength, in one line. */
    public static Component describe(EffectData effect, double strength) {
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
