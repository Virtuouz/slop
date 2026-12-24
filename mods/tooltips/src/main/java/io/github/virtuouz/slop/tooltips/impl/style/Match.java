package io.github.virtuouz.slop.tooltips.impl.style;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.resources.ResourceLocation;

/**
 * Which items a style is for. Any one entry is enough.
 *
 * @param rarities vanilla rarity names: common, uncommon, rare, epic
 * @param mods item namespaces
 */
public record Match(
        List<ResourceLocation> items,
        List<ResourceLocation> tags,
        List<String> rarities,
        List<String> mods,
        int priority) {
    public static final Match NOTHING = new Match(List.of(), List.of(), List.of(), List.of(), 0);

    static final Codec<Match> CODEC =
            RecordCodecBuilder.create(instance ->
                    instance.group(
                                    ResourceLocation.CODEC
                                            .listOf()
                                            .optionalFieldOf("items", List.of())
                                            .forGetter(Match::items),
                                    ResourceLocation.CODEC
                                            .listOf()
                                            .optionalFieldOf("tags", List.of())
                                            .forGetter(Match::tags),
                                    Codec.STRING
                                            .listOf()
                                            .optionalFieldOf("rarities", List.of())
                                            .forGetter(Match::rarities),
                                    Codec.STRING
                                            .listOf()
                                            .optionalFieldOf("mods", List.of())
                                            .forGetter(Match::mods),
                                    Codec.INT
                                            .optionalFieldOf("priority", 0)
                                            .forGetter(Match::priority))
                            .apply(instance, Match::new));
}
