package io.github.virtuouz.slop.weapons.impl.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.gear.DataCodecs;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;

/**
 * One kind of weapon: {@code data/<pack>/slop_weapons/weapon_type/<name>.json}.
 *
 * @param item the item that is this kind of weapon
 * @param head the {@link HeadClass} that makes it
 * @param handle the {@link HandleLength} that makes it
 * @param ownHands whether it takes both hands, if that isn't as its handle's length says
 * @param blades more blades that fit; from before there were classes
 * @param handles more handles that fit; from before there were lengths
 * @param sizes the size a tier is held at, by the tier's number; other tiers are normal
 * @param heldSize how large the kind is held in the third person, times its size or tier's extra
 */
public record WeaponType(
        ResourceLocation item,
        Optional<ResourceLocation> head,
        Optional<ResourceLocation> handle,
        double attackSpeed,
        double damageFactor,
        Optional<Boolean> ownHands,
        Optional<TagKey<Part>> blades,
        Optional<TagKey<Part>> handles,
        int weight,
        Map<String, String> sizes,
        double heldSize) {

    static final Codec<String> TIER =
            Codec.STRING.validate(tier ->
                    tier.matches("[1-5]")
                            ? DataResult.success(tier)
                            : DataResult.error(() -> "not a tier from 1 to 5: " + tier));

    static final Codec<WeaponType> CODEC =
            DataCodecs.strict(
                    RecordCodecBuilder.<WeaponType>create(i ->
                                    i.group(
                                                    ResourceLocation.CODEC
                                                            .fieldOf("item")
                                                            .forGetter(WeaponType::item),
                                                    ResourceLocation.CODEC
                                                            .optionalFieldOf("head")
                                                            .forGetter(WeaponType::head),
                                                    ResourceLocation.CODEC
                                                            .optionalFieldOf("handle")
                                                            .forGetter(WeaponType::handle),
                                                    DataCodecs.number("attack_speed", 0.01, 100)
                                                            .fieldOf("attack_speed")
                                                            .forGetter(WeaponType::attackSpeed),
                                                    DataCodecs.number("damage_factor", 0.01, 100)
                                                            .fieldOf("damage_factor")
                                                            .forGetter(WeaponType::damageFactor),
                                                    Codec.BOOL
                                                            .optionalFieldOf("two_handed")
                                                            .forGetter(WeaponType::ownHands),
                                                    TagKey.hashedCodec(WeaponRegistries.PARTS_KEY)
                                                            .optionalFieldOf("blades")
                                                            .forGetter(WeaponType::blades),
                                                    TagKey.hashedCodec(WeaponRegistries.PARTS_KEY)
                                                            .optionalFieldOf("handles")
                                                            .forGetter(WeaponType::handles),
                                                    Codec.intRange(0, 1_000_000)
                                                            .optionalFieldOf("weight", 10)
                                                            .forGetter(WeaponType::weight),
                                                    Codec.unboundedMap(TIER, Codec.STRING)
                                                            .optionalFieldOf("sizes", Map.of())
                                                            .forGetter(WeaponType::sizes),
                                                    DataCodecs.number("held_size", 0.1, 4)
                                                            .optionalFieldOf("held_size", 1.0)
                                                            .forGetter(WeaponType::heldSize))
                                            .apply(i, WeaponType::new))
                            .validate(WeaponType::check),
                    "item",
                    "head",
                    "handle",
                    "attack_speed",
                    "damage_factor",
                    "two_handed",
                    "blades",
                    "handles",
                    "weight",
                    "sizes",
                    "held_size");

    private static DataResult<WeaponType> check(WeaponType type) {
        if (type.head.isEmpty() && type.blades.isEmpty()) {
            return DataResult.error(() -> "head: missing, the class of its blades");
        }
        if (type.handle.isEmpty() && type.handles.isEmpty()) {
            return DataResult.error(() -> "handle: missing, the length of its handles");
        }
        return DataResult.success(type);
    }
}
