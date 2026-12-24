package io.github.virtuouz.slop.tooltips.impl.style;

import java.util.Comparator;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.resources.ResourceLocation;

/**
 * Picks the style of an item. A match by item beats one by tag, which beats rarity, which beats
 * mod. Among equals the higher priority wins, then the id that sorts first.
 */
public final class Selection {
    private Selection() {}

    /**
     * @param hasTag whether the item is in the tag
     * @param rarity its rarity's name
     */
    public static Optional<ResourceLocation> select(
            Map<ResourceLocation, Match> styles,
            ResourceLocation item,
            Predicate<ResourceLocation> hasTag,
            String rarity) {
        record Found(ResourceLocation id, int level, int priority) {}
        return styles.entrySet().stream()
                .map(entry -> {
                    Match match = entry.getValue();
                    int level =
                            match.items().contains(item)
                                    ? 0
                                    : match.tags().stream().anyMatch(hasTag)
                                            ? 1
                                            : match.rarities().contains(rarity)
                                                    ? 2
                                                    : match.mods().contains(item.getNamespace())
                                                            ? 3
                                                            : 4;
                    return new Found(entry.getKey(), level, match.priority());
                })
                .filter(found -> found.level() < 4)
                .min(
                        Comparator.comparingInt(Found::level)
                                .thenComparing(Found::priority, Comparator.reverseOrder())
                                .thenComparing(Found::id))
                .map(Found::id);
    }
}
