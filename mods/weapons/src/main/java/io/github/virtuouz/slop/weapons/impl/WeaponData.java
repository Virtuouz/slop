package io.github.virtuouz.slop.weapons.impl;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.weapons.impl.data.Part;
import java.util.List;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;

/**
 * What was rolled, never the results. IDs, not references, so an item stays when a data pack drops
 * what it names.
 */
public record WeaponData(
        double score,
        Optional<ResourceLocation> rarity,
        Optional<ResourceLocation> material,
        Optional<ResourceLocation> blade,
        Optional<ResourceLocation> handle,
        List<Effect> effects,
        List<ResourceLocation> gems,
        Optional<ResourceLocation> named,
        int version) {
    public static final int VERSION = 1;

    /** A weapon nothing was rolled for, such as one from a plain {@code /give}. */
    public static final WeaponData PLAIN =
            new WeaponData(
                    0,
                    Optional.empty(),
                    Optional.empty(),
                    Optional.empty(),
                    Optional.empty(),
                    List.of(),
                    List.of(),
                    Optional.empty(),
                    VERSION);

    /** The same weapon with another blade or handle; everything else stays. */
    public WeaponData withPart(Part.Slot slot, ResourceLocation part) {
        return new WeaponData(
                score,
                rarity,
                material,
                slot == Part.Slot.BLADE ? Optional.of(part) : blade,
                slot == Part.Slot.HANDLE ? Optional.of(part) : handle,
                effects,
                gems,
                named,
                version);
    }

    /** The same weapon with other gems. */
    public WeaponData withGems(List<ResourceLocation> gems) {
        return new WeaponData(
                score, rarity, material, blade, handle, effects, List.copyOf(gems), named, version);
    }

    public record Effect(ResourceLocation id, double share) {
        public static final Codec<Effect> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        ResourceLocation.CODEC.fieldOf("id").forGetter(Effect::id),
                                        number("share").fieldOf("share").forGetter(Effect::share))
                                .apply(i, Effect::new));

        // Here and not outside, or this class couldn't load before the outer one.
        private static Codec<Double> number(String name) {
            return Codec.DOUBLE.validate(value ->
                    value >= 0 && value <= 1
                            ? DataResult.success(value)
                            : DataResult.error(
                                    () -> name + ": must be from 0 to 1, but is " + value));
        }
    }

    static final Codec<WeaponData> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Effect.number("score")
                                            .fieldOf("score")
                                            .forGetter(WeaponData::score),
                                    ResourceLocation.CODEC
                                            .optionalFieldOf("rarity")
                                            .forGetter(WeaponData::rarity),
                                    ResourceLocation.CODEC
                                            .optionalFieldOf("material")
                                            .forGetter(WeaponData::material),
                                    ResourceLocation.CODEC
                                            .optionalFieldOf("blade")
                                            .forGetter(WeaponData::blade),
                                    ResourceLocation.CODEC
                                            .optionalFieldOf("handle")
                                            .forGetter(WeaponData::handle),
                                    Effect.CODEC
                                            .listOf()
                                            .optionalFieldOf("effects", List.of())
                                            .forGetter(WeaponData::effects),
                                    ResourceLocation.CODEC
                                            .listOf()
                                            .optionalFieldOf("gems", List.of())
                                            .forGetter(WeaponData::gems),
                                    ResourceLocation.CODEC
                                            .optionalFieldOf("named")
                                            .forGetter(WeaponData::named),
                                    Codec.intRange(VERSION, VERSION)
                                            .optionalFieldOf("version", VERSION)
                                            .forGetter(WeaponData::version))
                            .apply(i, WeaponData::new));
}
