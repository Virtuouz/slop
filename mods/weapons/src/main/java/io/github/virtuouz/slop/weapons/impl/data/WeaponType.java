package io.github.virtuouz.slop.weapons.impl.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.gear.DataCodecs;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.crafting.Ingredient;

/**
 * One kind of weapon: {@code data/<pack>/slop_weapons/weapon_type/<name>.json}.
 *
 * @param item the item that is this kind of weapon
 * @param head the {@link HeadClass} that makes it
 * @param handle the {@link HandleLength} that makes it
 * @param ownHands whether it takes both hands, if that isn't as its handle's length says
 * @param blades more blades that fit; from before there were classes
 * @param handles more handles that fit; from before there were lengths
 * @param size the size it is held at, or empty for normal. A named weapon may have its own
 * @param heldSize how large the kind is held in the third person, times its size
 * @param stringing what a workbench takes to string loose limbs of this kind, if it does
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
        Optional<String> size,
        double heldSize,
        boolean ranged,
        Optional<Stringing> stringing) {
    /** The string goes into a bench's middle slot, what wraps the grip into its bottom one. */
    public record Stringing(Cost cord, Cost wrap) {
        static final Codec<Stringing> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        Cost.CODEC.fieldOf("cord").forGetter(Stringing::cord),
                                        Cost.CODEC.fieldOf("wrap").forGetter(Stringing::wrap))
                                .apply(i, Stringing::new));
    }

    public record Cost(Ingredient ingredient, int count) {
        static final Codec<Cost> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        Ingredient.CODEC_NONEMPTY
                                                .fieldOf("ingredient")
                                                .forGetter(Cost::ingredient),
                                        Codec.intRange(1, 64)
                                                .fieldOf("count")
                                                .forGetter(Cost::count))
                                .apply(i, Cost::new));
    }

    public Part.Slot core() {
        return ranged ? Part.Slot.LIMBS : Part.Slot.BLADE;
    }

    public Part.Slot mount() {
        return ranged ? Part.Slot.GRIP : Part.Slot.HANDLE;
    }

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
                                                    Codec.STRING
                                                            .optionalFieldOf("size")
                                                            .forGetter(WeaponType::size),
                                                    DataCodecs.number("held_size", 0.1, 5)
                                                            .optionalFieldOf("held_size", 1.0)
                                                            .forGetter(WeaponType::heldSize),
                                                    Codec.BOOL
                                                            .optionalFieldOf("ranged", false)
                                                            .forGetter(WeaponType::ranged),
                                                    Stringing.CODEC
                                                            .optionalFieldOf("stringing")
                                                            .forGetter(WeaponType::stringing))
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
                    "size",
                    // Of older packs, which is still allowed but does nothing.
                    "sizes",
                    "held_size",
                    "ranged",
                    "stringing");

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
