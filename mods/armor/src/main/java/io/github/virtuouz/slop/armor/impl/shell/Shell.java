package io.github.virtuouz.slop.armor.impl.shell;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.armor.impl.Weight;
import io.github.virtuouz.slop.core.api.gear.DataCodecs;
import java.util.List;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.crafting.Ingredient;

/**
 * The outside of a piece: how it looks, what it weighs, what repairs it, and what a set of it can
 * do. With bonuses, the pieces that share it are a named set.
 *
 * @param cut its cut, which it keeps: benches change nothing about such a shell
 * @param material what it is made of. A set gains and pays nothing for it, as its bonuses are
 *     balanced without
 * @param look the model, a file in {@code assets/<namespace>/shell_models} for each tier
 * @param found how often it comes up in loot, compared with other shells
 * @param two what two pieces do
 * @param four what four pieces do as well
 */
public record Shell(
        ResourceLocation look,
        Optional<ResourceLocation> cut,
        Optional<ResourceLocation> material,
        Weight weight,
        Ingredient repair,
        int found,
        Optional<Bonus> two,
        Optional<Bonus> four) {
    static final Codec<Weight> WEIGHT = StringRepresentable.fromEnum(Weight::values);

    static final Codec<Shell> CODEC =
            DataCodecs.strict(
                    RecordCodecBuilder.create(i ->
                            i.group(
                                            ResourceLocation.CODEC
                                                    .fieldOf("look")
                                                    .forGetter(Shell::look),
                                            ResourceLocation.CODEC
                                                    .optionalFieldOf("cut")
                                                    .forGetter(Shell::cut),
                                            ResourceLocation.CODEC
                                                    .optionalFieldOf("material")
                                                    .forGetter(Shell::material),
                                            WEIGHT.optionalFieldOf("weight", Weight.MEDIUM)
                                                    .forGetter(Shell::weight),
                                            Ingredient.CODEC_NONEMPTY
                                                    .fieldOf("repair")
                                                    .forGetter(Shell::repair),
                                            Codec.intRange(0, 1_000_000)
                                                    .optionalFieldOf("found", 10)
                                                    .forGetter(Shell::found),
                                            Bonus.CODEC
                                                    .optionalFieldOf("two_pieces")
                                                    .forGetter(Shell::two),
                                            Bonus.CODEC
                                                    .optionalFieldOf("four_pieces")
                                                    .forGetter(Shell::four))
                                    .apply(i, Shell::new)),
                    "look",
                    "cut",
                    "material",
                    "weight",
                    "repair",
                    "found",
                    "two_pieces",
                    "four_pieces");

    /** The key of its name. */
    public static String key(ResourceLocation id) {
        return id.toLanguageKey("shell");
    }

    /** What this many pieces of it do. */
    public List<Bonus> bonuses(int pieces) {
        return List.of(two.filter(b -> pieces >= 2), four.filter(b -> pieces >= 4)).stream()
                .flatMap(Optional::stream)
                .toList();
    }
}
