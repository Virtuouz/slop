package io.github.virtuouz.slop.weapons.impl.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.gear.DataCodecs;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;

/**
 * How large a weapon is held in the third person: {@code
 * data/<pack>/slop_weapons/size/<name>.json}. Looks only.
 *
 * @param factor times the hold without a size
 * @param items another factor for the weapon these items are
 * @param tiers what a tier's weapon has on top of its factor, by the tier's number
 */
public record WeaponSize(
        double factor, Map<ResourceLocation, Double> items, Map<String, Double> tiers) {
    private static final Codec<Double> FACTOR = DataCodecs.number("factor", 0.25, 3);

    static final Codec<WeaponSize> CODEC =
            DataCodecs.strict(
                    RecordCodecBuilder.create(i ->
                            i.group(
                                            FACTOR.fieldOf("factor").forGetter(WeaponSize::factor),
                                            Codec.unboundedMap(ResourceLocation.CODEC, FACTOR)
                                                    .optionalFieldOf("items", Map.of())
                                                    .forGetter(WeaponSize::items),
                                            Codec.unboundedMap(WeaponType.TIER, FACTOR)
                                                    .optionalFieldOf("tiers", Map.of())
                                                    .forGetter(WeaponSize::tiers))
                                    .apply(i, WeaponSize::new)),
                    "factor",
                    "items",
                    "tiers");

    public double factor(ResourceLocation item, int tier) {
        return items.getOrDefault(item, factor) * tiers.getOrDefault(Integer.toString(tier), 1.0);
    }
}
