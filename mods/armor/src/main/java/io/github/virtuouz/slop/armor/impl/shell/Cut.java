package io.github.virtuouz.slop.armor.impl.shell;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.armor.impl.Weight;
import io.github.virtuouz.slop.core.api.gear.DataCodecs;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;

/**
 * How a piece is cut, such as plate: {@code data/<pack>/slop_armor/cut/<name>.json}. It goes with
 * every material, without a file for the pair.
 *
 * @param look the model for materials that have none of their own here, as for {@link Shell#look}
 * @param looks models for single materials
 * @param cost how much of the material a bench takes for it
 * @param found how often it comes up in loot, compared with other cuts and with sets
 * @param materials what it is usually made of when found, see {@link Usual}
 */
public record Cut(
        Weight weight,
        ResourceLocation look,
        Map<ResourceLocation, ResourceLocation> looks,
        int cost,
        int found,
        Map<ResourceLocation, Integer> materials) {
    static final Codec<Cut> CODEC =
            DataCodecs.strict(
                    RecordCodecBuilder.create(i ->
                            i.group(
                                            Shell.WEIGHT
                                                    .optionalFieldOf("weight", Weight.MEDIUM)
                                                    .forGetter(Cut::weight),
                                            ResourceLocation.CODEC
                                                    .fieldOf("look")
                                                    .forGetter(Cut::look),
                                            Codec.unboundedMap(
                                                            ResourceLocation.CODEC,
                                                            ResourceLocation.CODEC)
                                                    .optionalFieldOf("looks", Map.of())
                                                    .forGetter(Cut::looks),
                                            Codec.intRange(1, 64)
                                                    .optionalFieldOf("cost", 6)
                                                    .forGetter(Cut::cost),
                                            Codec.intRange(0, 1_000_000)
                                                    .optionalFieldOf("found", 10)
                                                    .forGetter(Cut::found),
                                            Usual.FIELD.forGetter(Cut::materials))
                                    .apply(i, Cut::new)),
                    "weight",
                    "look",
                    "looks",
                    "cost",
                    "found",
                    "materials");

    public ResourceLocation look(ResourceLocation material) {
        return looks.getOrDefault(material, look);
    }

    static String key(ResourceLocation id) {
        return id.toLanguageKey("cut");
    }
}
