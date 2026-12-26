package io.github.virtuouz.slop.weapons.impl.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.gear.DataCodecs;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;

/**
 * How large a weapon is held: {@code data/<pack>/slop_weapons/size/<name>.json}. Looks only.
 *
 * @param factor times the hold without a size
 * @param items another factor for the weapon these items are
 * @param firstPerson the same in the first person, whatever the item
 */
public record WeaponSize(double factor, Map<ResourceLocation, Double> items, double firstPerson) {
    private static final Codec<Double> FACTOR = DataCodecs.number("factor", 0.25, 3);

    static final Codec<WeaponSize> CODEC =
            DataCodecs.strict(
                    RecordCodecBuilder.create(i ->
                            i.group(
                                            FACTOR.fieldOf("factor").forGetter(WeaponSize::factor),
                                            Codec.unboundedMap(ResourceLocation.CODEC, FACTOR)
                                                    .optionalFieldOf("items", Map.of())
                                                    .forGetter(WeaponSize::items),
                                            DataCodecs.number("first_person", 0.25, 3)
                                                    .optionalFieldOf("first_person", 1.0)
                                                    .forGetter(WeaponSize::firstPerson))
                                    .apply(i, WeaponSize::new)),
                    "factor",
                    "items",
                    "first_person",
                    // Of older packs, which is still allowed but does nothing.
                    "tiers");

    public double factor(ResourceLocation item) {
        return items.getOrDefault(item, factor);
    }
}
