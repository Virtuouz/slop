package io.github.virtuouz.slop.weapons.impl.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.gear.DataCodecs;
import io.github.virtuouz.slop.core.api.gear.RolledEffect;
import io.github.virtuouz.slop.core.api.unique.Unique;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.ResourceLocation;

/**
 * A named weapon, a fixed recipe: {@code data/<pack>/slop_weapons/named/<name>.json}. Only the
 * score is rolled, within its range.
 *
 * @param type a weapon type's ID
 * @param score its place on the power curve, which isn't the gear score that loot asks for
 * @param handleMaterial the handle's, if it isn't the blade's
 * @param effects each with its share of the budget, which never shrinks
 * @param lore a line under the name in the tooltip
 * @param size the size it is held at, over its type's
 */
public record Named(
        ResourceLocation type,
        Score score,
        ResourceLocation rarity,
        ResourceLocation blade,
        ResourceLocation handle,
        ResourceLocation material,
        Optional<ResourceLocation> handleMaterial,
        List<RolledEffect> effects,
        Component name,
        Optional<Component> lore,
        Optional<String> size,
        Unique unique,
        Optional<Brood> biters) {
    /** Rolled evenly between the two. */
    public record Score(double min, double max) {
        static final Codec<Score> CODEC =
                Codec.DOUBLE
                        .listOf(2, 2)
                        .comapFlatMap(
                                list -> {
                                    double min = list.get(0);
                                    double max = list.get(1);
                                    return min >= 0 && min <= max && max <= 1
                                            ? DataResult.success(new Score(min, max))
                                            : DataResult.error(() ->
                                                    "score: must be [least, most] from 0 to 1,"
                                                            + " but is "
                                                            + list);
                                },
                                score -> List.of(score.min, score.max));
    }

    static final Codec<Named> CODEC =
            DataCodecs.strict(
                    RecordCodecBuilder.create(i ->
                            i.group(
                                            ResourceLocation.CODEC
                                                    .fieldOf("type")
                                                    .forGetter(Named::type),
                                            Score.CODEC.fieldOf("score").forGetter(Named::score),
                                            ResourceLocation.CODEC
                                                    .fieldOf("rarity")
                                                    .forGetter(Named::rarity),
                                            ResourceLocation.CODEC
                                                    .fieldOf("blade")
                                                    .forGetter(Named::blade),
                                            ResourceLocation.CODEC
                                                    .fieldOf("handle")
                                                    .forGetter(Named::handle),
                                            ResourceLocation.CODEC
                                                    .fieldOf("material")
                                                    .forGetter(Named::material),
                                            ResourceLocation.CODEC
                                                    .optionalFieldOf("handle_material")
                                                    .forGetter(Named::handleMaterial),
                                            RolledEffect.CODEC
                                                    .listOf()
                                                    .optionalFieldOf("effects", List.of())
                                                    .forGetter(Named::effects),
                                            ComponentSerialization.CODEC
                                                    .fieldOf("name")
                                                    .forGetter(Named::name),
                                            ComponentSerialization.CODEC
                                                    .optionalFieldOf("lore")
                                                    .forGetter(Named::lore),
                                            Codec.STRING
                                                    .optionalFieldOf("size")
                                                    .forGetter(Named::size),
                                            Unique.FIELDS.forGetter(Named::unique),
                                            Brood.CODEC
                                                    .optionalFieldOf("biters")
                                                    .forGetter(Named::biters))
                                    .apply(i, Named::new)),
                    "type",
                    "score",
                    "rarity",
                    "blade",
                    "handle",
                    "material",
                    "handle_material",
                    "effects",
                    "name",
                    "lore",
                    "size",
                    "ability",
                    "frame",
                    "looks",
                    "sources",
                    "biters");
}
