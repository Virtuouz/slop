package io.github.virtuouz.slop.occupations.impl;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.occupations.skill.Skill;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;

/**
 * One file in {@code data/<namespace>/slop_occupation}.
 *
 * @param mobs which kinds can have it, also tags. One of a mod that isn't there is no mistake
 * @param weight how often chance chooses it next to others that suit the mob, or 0 for never
 * @param kit the kinds of gear for a slot, one of which is drawn, see {@link Kits}
 */
public record Occupation(
        List<ExtraCodecs.TagOrElementLocation> mobs,
        int weight,
        Map<EquipmentSlot, List<ResourceLocation>> kit,
        List<Skill> skills) {
    private static final int USUAL_WEIGHT = 10;

    public static final Codec<Occupation> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    ExtraCodecs.nonEmptyList(ExtraCodecs.TAG_OR_ELEMENT_ID.listOf())
                                            .fieldOf("mobs")
                                            .forGetter(Occupation::mobs),
                                    ExtraCodecs.NON_NEGATIVE_INT
                                            .optionalFieldOf("weight", USUAL_WEIGHT)
                                            .forGetter(Occupation::weight),
                                    Codec.unboundedMap(
                                                    EquipmentSlot.CODEC,
                                                    ExtraCodecs.nonEmptyList(
                                                            ResourceLocation.CODEC.listOf()))
                                            .optionalFieldOf("kit", Map.of())
                                            .forGetter(Occupation::kit),
                                    Skill.CODEC
                                            .listOf()
                                            .optionalFieldOf("skills", List.of())
                                            .forGetter(Occupation::skills))
                            .apply(i, Occupation::new));

    public boolean suits(EntityType<?> type) {
        return mobs.stream()
                .anyMatch(mob ->
                        mob.tag()
                                ? type.is(TagKey.create(Registries.ENTITY_TYPE, mob.id()))
                                : EntityType.getKey(type).equals(mob.id()));
    }

    public boolean suits(Mob mob) {
        return suits(mob.getType());
    }
}
