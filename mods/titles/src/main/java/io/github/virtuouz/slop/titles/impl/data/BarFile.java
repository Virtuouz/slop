package io.github.virtuouz.slop.titles.impl.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.BossEvent;

/**
 * Which boss bars look how: {@code assets/<namespace>/titles/bar/}. A bar that no file knows stays
 * as it is.
 *
 * @param entities whose bar it is. The bar's name tells it if it is an entity's own.
 * @param names translation keys that the bar's name contains, or beginnings of them with {@code *}
 * @param notches the shares of health at which phases begin, unless the server tells
 * @param weakColor the color that the bar takes while its boss is weak
 * @param priority decides between files that both fit
 */
public record BarFile(
        List<ResourceLocation> entities,
        List<String> names,
        ResourceLocation style,
        List<Float> notches,
        Optional<BossEvent.BossBarColor> weakColor,
        int priority) {
    private static final Codec<BossEvent.BossBarColor> COLOR =
            Codec.stringResolver(BossEvent.BossBarColor::getName, BossEvent.BossBarColor::byName);

    public static final Codec<BarFile> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    ResourceLocation.CODEC
                                            .listOf()
                                            .optionalFieldOf("entities", List.of())
                                            .forGetter(BarFile::entities),
                                    Codec.STRING
                                            .listOf()
                                            .optionalFieldOf("names", List.of())
                                            .forGetter(BarFile::names),
                                    ResourceLocation.CODEC
                                            .fieldOf("style")
                                            .forGetter(BarFile::style),
                                    Codec.floatRange(0, 1)
                                            .listOf(0, 20)
                                            .optionalFieldOf("notches", List.of())
                                            .forGetter(BarFile::notches),
                                    COLOR.optionalFieldOf("weak_color")
                                            .forGetter(BarFile::weakColor),
                                    Codec.INT
                                            .optionalFieldOf("priority", 0)
                                            .forGetter(BarFile::priority))
                            .apply(i, BarFile::new));

    /** A name beats an entity: a boss may change its name in the middle of a fight. */
    public static Optional<Map.Entry<ResourceLocation, BarFile>> select(
            Map<ResourceLocation, BarFile> bars,
            Collection<ResourceLocation> entities,
            Collection<String> keys) {
        record Found(Map.Entry<ResourceLocation, BarFile> entry, int level) {}
        return bars.entrySet().stream()
                .map(entry -> new Found(entry, entry.getValue().level(entities, keys)))
                .filter(found -> found.level > 0)
                .min(
                        Comparator.comparingInt((Found found) -> -found.level)
                                .thenComparingInt(found -> -found.entry.getValue().priority)
                                .thenComparing(found -> found.entry.getKey()))
                .map(Found::entry);
    }

    private int level(Collection<ResourceLocation> bosses, Collection<String> keys) {
        if (names.stream().anyMatch(keys::contains)) {
            return 3;
        }
        if (entities.stream().anyMatch(bosses::contains)) {
            return 2;
        }
        return names.stream()
                        .filter(name -> name.endsWith("*"))
                        .map(name -> name.substring(0, name.length() - 1))
                        .anyMatch(start -> keys.stream().anyMatch(key -> key.startsWith(start)))
                ? 1
                : 0;
    }
}
