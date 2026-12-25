package io.github.virtuouz.slop.weapons.impl;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.gear.RolledEffect;
import io.github.virtuouz.slop.weapons.impl.data.Part;
import java.util.List;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;

/**
 * What was rolled, never the results. IDs, not references, so an item stays when a data pack drops
 * what it names.
 *
 * @param material the blade's
 * @param handleMaterial the handle's, only if it is another: a weapon of one material is saved as
 *     it was before parts had their own
 */
public record WeaponData(
        double score,
        Optional<ResourceLocation> rarity,
        Optional<ResourceLocation> material,
        Optional<ResourceLocation> handleMaterial,
        Optional<ResourceLocation> blade,
        Optional<ResourceLocation> handle,
        List<RolledEffect> effects,
        List<ResourceLocation> gems,
        Optional<ResourceLocation> named,
        int version) {
    public static final int VERSION = 1;

    public WeaponData {
        if (handleMaterial.equals(material)) {
            handleMaterial = Optional.empty();
        }
    }

    /** Both parts of one material. */
    public WeaponData(
            double score,
            Optional<ResourceLocation> rarity,
            Optional<ResourceLocation> material,
            Optional<ResourceLocation> blade,
            Optional<ResourceLocation> handle,
            List<RolledEffect> effects,
            List<ResourceLocation> gems,
            Optional<ResourceLocation> named,
            int version) {
        this(
                score,
                rarity,
                material,
                Optional.empty(),
                blade,
                handle,
                effects,
                gems,
                named,
                version);
    }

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

    public Optional<ResourceLocation> part(Part.Slot slot) {
        return slot == Part.Slot.BLADE ? blade : handle;
    }

    /** What this part is made of. */
    public Optional<ResourceLocation> material(Part.Slot slot) {
        return slot == Part.Slot.HANDLE && handleMaterial.isPresent() ? handleMaterial : material;
    }

    /** The same weapon with another blade or handle of this material; everything else stays. */
    public WeaponData withPart(
            Part.Slot slot, ResourceLocation part, Optional<ResourceLocation> of) {
        boolean head = slot == Part.Slot.BLADE;
        return new WeaponData(
                score,
                rarity,
                head ? of : material,
                head ? material(Part.Slot.HANDLE) : of,
                head ? Optional.of(part) : blade,
                head ? handle : Optional.of(part),
                effects,
                gems,
                named,
                version);
    }

    /** The same weapon with other gems. */
    public WeaponData withGems(List<ResourceLocation> gems) {
        return rolled(rarity, effects, List.copyOf(gems));
    }

    /** The same weapon with another roll. */
    WeaponData rolled(
            Optional<ResourceLocation> rarity,
            List<RolledEffect> effects,
            List<ResourceLocation> gems) {
        return new WeaponData(
                score,
                rarity,
                material,
                handleMaterial,
                blade,
                handle,
                effects,
                gems,
                named,
                version);
    }

    static final Codec<WeaponData> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    number("score").fieldOf("score").forGetter(WeaponData::score),
                                    ResourceLocation.CODEC
                                            .optionalFieldOf("rarity")
                                            .forGetter(WeaponData::rarity),
                                    ResourceLocation.CODEC
                                            .optionalFieldOf("material")
                                            .forGetter(WeaponData::material),
                                    ResourceLocation.CODEC
                                            .optionalFieldOf("handle_material")
                                            .forGetter(WeaponData::handleMaterial),
                                    ResourceLocation.CODEC
                                            .optionalFieldOf("blade")
                                            .forGetter(WeaponData::blade),
                                    ResourceLocation.CODEC
                                            .optionalFieldOf("handle")
                                            .forGetter(WeaponData::handle),
                                    RolledEffect.CODEC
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

    private static Codec<Double> number(String name) {
        return Codec.DOUBLE.validate(value ->
                value >= 0 && value <= 1
                        ? DataResult.success(value)
                        : DataResult.error(() -> name + ": must be from 0 to 1, but is " + value));
    }
}
