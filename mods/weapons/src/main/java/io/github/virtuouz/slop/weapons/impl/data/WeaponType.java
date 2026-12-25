package io.github.virtuouz.slop.weapons.impl.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.gear.DataCodecs;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;

/**
 * One kind of weapon: {@code data/<pack>/slop_weapons/weapon_type/<name>.json}.
 *
 * @param item the item that is this kind of weapon
 * @param blades the parts that fit, for making weapons
 * @param sizes the size a tier is held at, by the tier's number; other tiers are normal
 */
public record WeaponType(
        ResourceLocation item,
        double attackSpeed,
        double damageFactor,
        boolean twoHanded,
        TagKey<Part> blades,
        TagKey<Part> handles,
        int weight,
        Map<String, String> sizes) {

    static final Codec<String> TIER =
            Codec.STRING.validate(tier ->
                    tier.matches("[1-5]")
                            ? DataResult.success(tier)
                            : DataResult.error(() -> "not a tier from 1 to 5: " + tier));

    static final Codec<WeaponType> CODEC =
            DataCodecs.strict(
                    RecordCodecBuilder.create(i ->
                            i.group(
                                            ResourceLocation.CODEC
                                                    .fieldOf("item")
                                                    .forGetter(WeaponType::item),
                                            DataCodecs.number("attack_speed", 0.01, 100)
                                                    .fieldOf("attack_speed")
                                                    .forGetter(WeaponType::attackSpeed),
                                            DataCodecs.number("damage_factor", 0.01, 100)
                                                    .fieldOf("damage_factor")
                                                    .forGetter(WeaponType::damageFactor),
                                            Codec.BOOL
                                                    .optionalFieldOf("two_handed", false)
                                                    .forGetter(WeaponType::twoHanded),
                                            TagKey.hashedCodec(WeaponRegistries.PARTS_KEY)
                                                    .fieldOf("blades")
                                                    .forGetter(WeaponType::blades),
                                            TagKey.hashedCodec(WeaponRegistries.PARTS_KEY)
                                                    .fieldOf("handles")
                                                    .forGetter(WeaponType::handles),
                                            Codec.intRange(0, 1_000_000)
                                                    .optionalFieldOf("weight", 10)
                                                    .forGetter(WeaponType::weight),
                                            Codec.unboundedMap(TIER, Codec.STRING)
                                                    .optionalFieldOf("sizes", Map.of())
                                                    .forGetter(WeaponType::sizes))
                                    .apply(i, WeaponType::new)),
                    "item",
                    "attack_speed",
                    "damage_factor",
                    "two_handed",
                    "blades",
                    "handles",
                    "weight",
                    "sizes");
}
