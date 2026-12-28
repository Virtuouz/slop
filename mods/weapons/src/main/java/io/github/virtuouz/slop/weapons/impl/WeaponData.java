package io.github.virtuouz.slop.weapons.impl;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.gear.RolledEffect;
import io.github.virtuouz.slop.weapons.impl.data.Base;
import io.github.virtuouz.slop.weapons.impl.data.Part;
import java.util.List;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;

/**
 * What was rolled, never the results. IDs, not references, so an item stays when a data pack drops
 * what it names.
 *
 * @param score of a weapon from before materials had levels, and of a named one. It alone says how
 *     strong such a weapon is, whatever it is made of
 * @param base what a weapon rolled on top of its materials' level; with it the score doesn't count
 * @param material the blade's
 * @param handleMaterial the handle's, only if it is another: a weapon of one material is saved as
 *     it was before parts had their own
 */
public record WeaponData(
        Optional<Double> score,
        Optional<Base> base,
        Optional<ResourceLocation> rarity,
        Optional<ResourceLocation> material,
        Optional<ResourceLocation> handleMaterial,
        Optional<ResourceLocation> blade,
        Optional<ResourceLocation> handle,
        List<RolledEffect> effects,
        List<ResourceLocation> gems,
        Optional<ResourceLocation> spell,
        Optional<ResourceLocation> named,
        int version) {
    public static final int VERSION = 1;

    public WeaponData {
        if (handleMaterial.equals(material)) {
            handleMaterial = Optional.empty();
        }
    }

    /** The original component, before weapons had a spell slot. */
    public WeaponData(
            Optional<Double> score,
            Optional<Base> base,
            Optional<ResourceLocation> rarity,
            Optional<ResourceLocation> material,
            Optional<ResourceLocation> handleMaterial,
            Optional<ResourceLocation> blade,
            Optional<ResourceLocation> handle,
            List<RolledEffect> effects,
            List<ResourceLocation> gems,
            Optional<ResourceLocation> named,
            int version) {
        this(
                score,
                base,
                rarity,
                material,
                handleMaterial,
                blade,
                handle,
                effects,
                gems,
                Optional.empty(),
                named,
                version);
    }

    /** A weapon that goes by its score. */
    public WeaponData(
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
        this(
                Optional.of(score),
                Optional.empty(),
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

    /** The same with both parts of one material. */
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
                Optional.of(score),
                Optional.empty(),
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

    /** The same weapon as strong as its materials make it. */
    public WeaponData withBase(Base base) {
        return new WeaponData(
                Optional.empty(),
                Optional.of(base),
                rarity,
                material,
                handleMaterial,
                blade,
                handle,
                effects,
                gems,
                spell,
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
        return slot.core() ? blade : handle;
    }

    /** What this part is made of. */
    public Optional<ResourceLocation> material(Part.Slot slot) {
        return !slot.core() && handleMaterial.isPresent() ? handleMaterial : material;
    }

    /** The same weapon with another handle of this material; everything else stays. */
    public WeaponData withHandle(ResourceLocation part, Optional<ResourceLocation> of) {
        return new WeaponData(
                score,
                base.map(Base::refitted),
                rarity,
                material,
                of,
                blade,
                Optional.of(part),
                effects,
                gems,
                spell,
                named,
                version);
    }

    /**
     * The same weapon with a blade of this material. A handle of the old one's becomes it too, any
     * other handle stays.
     */
    public WeaponData withMaterial(ResourceLocation of) {
        return new WeaponData(
                score,
                base.map(Base::refitted),
                rarity,
                Optional.of(of),
                handleMaterial,
                blade,
                handle,
                effects,
                gems,
                spell,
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
        return rolled(rarity, effects, gems, spell);
    }

    public WeaponData withSpell(Optional<ResourceLocation> spell) {
        if (this.spell.equals(spell)) {
            return this;
        }
        return rolled(rarity, effects, gems, spell);
    }

    private WeaponData rolled(
            Optional<ResourceLocation> rarity,
            List<RolledEffect> effects,
            List<ResourceLocation> gems,
            Optional<ResourceLocation> spell) {
        return new WeaponData(
                score,
                base,
                rarity,
                material,
                handleMaterial,
                blade,
                handle,
                effects,
                gems,
                spell,
                named,
                version);
    }

    static final Codec<WeaponData> CODEC =
            RecordCodecBuilder.<WeaponData>create(i ->
                            i.group(
                                            number("score")
                                                    .optionalFieldOf("score")
                                                    .forGetter(WeaponData::score),
                                            Base.CODEC
                                                    .optionalFieldOf("base")
                                                    .forGetter(WeaponData::base),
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
                                                    .optionalFieldOf("spell")
                                                    .forGetter(WeaponData::spell),
                                            ResourceLocation.CODEC
                                                    .optionalFieldOf("named")
                                                    .forGetter(WeaponData::named),
                                            Codec.intRange(VERSION, VERSION)
                                                    .optionalFieldOf("version", VERSION)
                                                    .forGetter(WeaponData::version))
                                    .apply(i, WeaponData::new))
                    .validate(data ->
                            data.score.isPresent() || data.base.isPresent()
                                    ? DataResult.success(data)
                                    : DataResult.error(() -> "score: missing"));

    private static Codec<Double> number(String name) {
        return Codec.DOUBLE.validate(value ->
                value >= 0 && value <= 1
                        ? DataResult.success(value)
                        : DataResult.error(() -> name + ": must be from 0 to 1, but is " + value));
    }
}
