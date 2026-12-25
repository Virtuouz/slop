package io.github.virtuouz.slop.armor.impl.trim;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.gear.DataCodecs;
import io.github.virtuouz.slop.core.api.gear.effect.Condition;
import io.github.virtuouz.slop.core.api.gear.effect.Conditions;
import net.minecraft.resources.ResourceLocation;

/**
 * When a trim material helps: {@code data/<pack>/slop_armor/trim_material/<name>.json}. While the
 * condition holds, the pattern counts as if one more piece had it.
 *
 * @param lingers seconds it goes on after the condition ended, so that it doesn't flicker
 */
public record MaterialData(ResourceLocation material, Condition when, double lingers) {
    private static final Codec<MaterialData> FIELDS =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    ResourceLocation.CODEC
                                            .fieldOf("material")
                                            .forGetter(MaterialData::material),
                                    Conditions.codec()
                                            .fieldOf("when")
                                            .forGetter(MaterialData::when),
                                    DataCodecs.number("lingers", 0, 3600)
                                            .optionalFieldOf("lingers", 0.0)
                                            .forGetter(MaterialData::lingers))
                            .apply(i, MaterialData::new));

    public static final Codec<MaterialData> CODEC =
            DataCodecs.strict(FIELDS, "material", "when", "lingers");
}
