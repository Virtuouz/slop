package io.github.virtuouz.slop.tooltips.api;

import io.github.virtuouz.slop.tooltips.impl.GroupedLine;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** A block of lines, with an optional 9 by 9 texture before each title. Lower orders come first. */
public record TooltipGroup(ResourceLocation id, int order, Optional<ResourceLocation> symbol) {
    public static final TooltipGroup RARITY = plain("rarity", 0);
    public static final TooltipGroup STATS = plain("stats", 10);
    public static final TooltipGroup PARTS = plain("parts", 20);
    public static final TooltipGroup EFFECT = illustrated("effect", 30);
    public static final TooltipGroup GEM = illustrated("gem", 40);
    public static final TooltipGroup ENCHANTMENT = illustrated("enchantment", 50);
    public static final TooltipGroup ABILITY = illustrated("ability", 60);
    public static final TooltipGroup SET = illustrated("set", 70);
    public static final TooltipGroup TRIM = illustrated("trim", 80);
    public static final TooltipGroup FLAVOR = plain("flavor", Integer.MAX_VALUE);

    private static TooltipGroup plain(String name, int order) {
        return new TooltipGroup(
                ResourceLocation.fromNamespaceAndPath("slop_tooltips", name),
                order,
                Optional.empty());
    }

    private static TooltipGroup illustrated(String name, int order) {
        return new TooltipGroup(
                ResourceLocation.fromNamespaceAndPath("slop_tooltips", name),
                order,
                Optional.of(
                        ResourceLocation.fromNamespaceAndPath(
                                "slop_tooltips", "textures/symbol/" + name + ".png")));
    }

    /** Add this copy to the tooltip. Equal orders keep insertion order, including descriptions. */
    public Component line(Component text, int position, boolean detail) {
        return GroupedLine.mark(text, new GroupedLine(this, position, detail));
    }
}
