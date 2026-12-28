package io.github.virtuouz.slop.metals.impl.anvil;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

/**
 * What hammer blows make of one or two metals: {@code slop_metals:shaping}.
 *
 * @param metal the one whose level says which anvil it takes
 * @param ingredients what lies in the anvil's two slots, in any order
 * @param blows how many have to land
 */
public record Shaping(
        ResourceLocation metal, List<Part> ingredients, int blows, ItemStack result)
        implements Recipe<Shaping.Laid> {
    static final RecipeType<Shaping> TYPE =
            new RecipeType<>() {
                @Override
                public String toString() {
                    return "slop_metals:shaping";
                }
            };

    /** An ingredient and how many of it. */
    public record Part(Ingredient ingredient, int count) {
        private static final Codec<Part> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        Ingredient.CODEC_NONEMPTY
                                                .fieldOf("ingredient")
                                                .forGetter(Part::ingredient),
                                        Codec.intRange(1, 64)
                                                .optionalFieldOf("count", 1)
                                                .forGetter(Part::count))
                                .apply(i, Part::new));

        private static final StreamCodec<RegistryFriendlyByteBuf, Part> STREAM_CODEC =
                StreamCodec.composite(
                        Ingredient.CONTENTS_STREAM_CODEC,
                        Part::ingredient,
                        ByteBufCodecs.VAR_INT,
                        Part::count,
                        Part::new);

        private boolean paid(ItemStack stack) {
            return ingredient.test(stack) && stack.getCount() >= count;
        }
    }

    /** What lies in an anvil's two slots. */
    public record Laid(ItemStack first, ItemStack second) implements RecipeInput {
        @Override
        public ItemStack getItem(int slot) {
            return slot == 0 ? first : second;
        }

        @Override
        public int size() {
            return 2;
        }
    }

    static final RecipeSerializer<Shaping> SERIALIZER =
            new RecipeSerializer<>() {
                private static final int MOST_BLOWS = 5;

                private static final MapCodec<Shaping> CODEC =
                        RecordCodecBuilder.mapCodec(i ->
                                i.group(
                                                ResourceLocation.CODEC
                                                        .fieldOf("metal")
                                                        .forGetter(Shaping::metal),
                                                Part.CODEC
                                                        .listOf()
                                                        .validate(parts ->
                                                                parts.isEmpty() || parts.size() > 2
                                                                        ? DataResult.error(
                                                                                () ->
                                                                                        "ingredients:"
                                                                                                + " an anvil"
                                                                                                + " has room"
                                                                                                + " for one"
                                                                                                + " or two")
                                                                        : DataResult.success(parts))
                                                        .fieldOf("ingredients")
                                                        .forGetter(Shaping::ingredients),
                                                Codec.intRange(1, MOST_BLOWS)
                                                        .optionalFieldOf("blows", 4)
                                                        .forGetter(Shaping::blows),
                                                ItemStack.STRICT_CODEC
                                                        .fieldOf("result")
                                                        .forGetter(Shaping::result))
                                        .apply(i, Shaping::new));

                private static final StreamCodec<RegistryFriendlyByteBuf, Shaping> STREAM_CODEC =
                        StreamCodec.composite(
                                ResourceLocation.STREAM_CODEC,
                                Shaping::metal,
                                Part.STREAM_CODEC.apply(ByteBufCodecs.list(2)),
                                Shaping::ingredients,
                                ByteBufCodecs.VAR_INT,
                                Shaping::blows,
                                ItemStack.STREAM_CODEC,
                                Shaping::result,
                                Shaping::new);

                @Override
                public MapCodec<Shaping> codec() {
                    return CODEC;
                }

                @Override
                public StreamCodec<RegistryFriendlyByteBuf, Shaping> streamCodec() {
                    return STREAM_CODEC;
                }
            };

    /**
     * How many it takes from each slot, or null if it can't be made of this. Whatever else lies
     * there makes it another recipe or none.
     */
    int[] takes(Laid laid) {
        Part first = ingredients.getFirst();
        if (ingredients.size() == 1) {
            if (laid.second.isEmpty()) {
                return first.paid(laid.first) ? new int[] {first.count, 0} : null;
            }
            return laid.first.isEmpty() && first.paid(laid.second)
                    ? new int[] {0, first.count}
                    : null;
        }
        Part second = ingredients.getLast();
        if (first.paid(laid.first) && second.paid(laid.second)) {
            return new int[] {first.count, second.count};
        }
        return second.paid(laid.first) && first.paid(laid.second)
                ? new int[] {second.count, first.count}
                : null;
    }

    @Override
    public boolean matches(Laid laid, Level level) {
        return takes(laid) != null;
    }

    @Override
    public ItemStack assemble(Laid laid, HolderLookup.Provider registries) {
        return result.copy();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return result;
    }

    @Override
    public NonNullList<Ingredient> getIngredients() {
        NonNullList<Ingredient> all = NonNullList.create();
        ingredients.forEach(part -> all.add(part.ingredient));
        return all;
    }

    @Override
    public ItemStack getToastSymbol() {
        return new ItemStack(MetalAnvil.STEEL);
    }

    /** The anvil's screen shows it, and the game's recipe book has no place for it. */
    @Override
    public boolean isSpecial() {
        return true;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return SERIALIZER;
    }

    @Override
    public RecipeType<?> getType() {
        return TYPE;
    }
}
