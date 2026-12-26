package io.github.virtuouz.slop.core.api.gear;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;

/**
 * {@code data/<pack>/slop_weapons/rarity/<name>.json}.
 *
 * @param form which drawing of our own gear has this rarity, from 1, the plainest, to 5, the
 *     grandest. It is only for the eye.
 */
public record Rarity(int effects, int gems, int weight, TextColor color, int form) {
    public static final int PLAINEST = 1;
    public static final int GRANDEST = 5;

    public static final Codec<Rarity> CODEC =
            DataCodecs.strict(
                    RecordCodecBuilder.create(i ->
                            i.group(
                                            Codec.intRange(0, 16)
                                                    .fieldOf("effects")
                                                    .forGetter(Rarity::effects),
                                            Codec.intRange(0, 16)
                                                    .fieldOf("gems")
                                                    .forGetter(Rarity::gems),
                                            Codec.intRange(0, 1_000_000)
                                                    .fieldOf("weight")
                                                    .forGetter(Rarity::weight),
                                            TextColor.CODEC
                                                    .fieldOf("color")
                                                    .forGetter(Rarity::color),
                                            Codec.intRange(PLAINEST, GRANDEST)
                                                    .optionalFieldOf("form")
                                                    .forGetter(
                                                            rarity -> Optional.of(rarity.form())))
                                    .apply(
                                            i,
                                            (effects, gems, weight, color, form) ->
                                                    new Rarity(
                                                            effects,
                                                            gems,
                                                            weight,
                                                            color,
                                                            form.orElseGet(() ->
                                                                    usualForm(effects, gems))))),
                    "effects",
                    "gems",
                    "weight",
                    "color",
                    "form");

    /** With the form that a file without one gets. */
    public Rarity(int effects, int gems, int weight, TextColor color) {
        this(effects, gems, weight, color, usualForm(effects, gems));
    }

    /** One more for every effect and gem slot, which fits the five rarities we ship. */
    private static int usualForm(int effects, int gems) {
        return Math.min(GRANDEST, PLAINEST + effects + gems);
    }

    /** The form of a piece with this rarity, or the plainest if it has none or it isn't known. */
    public static int form(
            HolderLookup.Provider registries,
            ResourceKey<Registry<Loaded<Rarity>>> rarities,
            Optional<ResourceLocation> rarity) {
        return rarity.flatMap(id -> Loaded.get(registries, rarities, id))
                .map(Rarity::form)
                .orElse(PLAINEST);
    }
}
