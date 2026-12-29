package io.github.virtuouz.slop.factions;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.ExtraCodecs;

record Side(
        List<ExtraCodecs.TagOrElementLocation> mobs,
        List<ResourceLocation> occupations,
        List<ResourceLocation> friends,
        List<ResourceLocation> enemies,
        List<ResourceLocation> neutral) {
    static final Codec<Side> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    ExtraCodecs.TAG_OR_ELEMENT_ID
                                            .listOf()
                                            .optionalFieldOf("mobs", List.of())
                                            .forGetter(Side::mobs),
                                    ResourceLocation.CODEC
                                            .listOf()
                                            .optionalFieldOf("occupations", List.of())
                                            .forGetter(Side::occupations),
                                    ResourceLocation.CODEC
                                            .listOf()
                                            .optionalFieldOf("friends", List.of())
                                            .forGetter(Side::friends),
                                    ResourceLocation.CODEC
                                            .listOf()
                                            .optionalFieldOf("enemies", List.of())
                                            .forGetter(Side::enemies),
                                    ResourceLocation.CODEC
                                            .listOf()
                                            .optionalFieldOf("neutral", List.of())
                                            .forGetter(Side::neutral))
                            .apply(i, Side::new));

    boolean hostileTo(ResourceLocation other) {
        return enemies.contains(other) && !friends.contains(other) && !neutral.contains(other);
    }
}
