package io.github.virtuouz.slop.packs.impl;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.stream.Stream;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapedRecipePattern;
import net.minecraft.world.level.Level;

/** A shaped recipe with a pack in it, which has to be empty. Its name stays. */
public final class PackUpgrade extends ShapedRecipe {
    private final ShapedRecipePattern shape;
    private final ItemStack made;

    PackUpgrade(
            String group,
            CraftingBookCategory category,
            ShapedRecipePattern shape,
            ItemStack made) {
        super(group, category, shape, made);
        this.shape = shape;
        this.made = made;
    }

    private static Stream<ItemStack> packs(CraftingInput input) {
        return input.items().stream().filter(item -> item.getItem() instanceof PackItem);
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return shape.matches(input)
                && packs(input).allMatch(pack -> PackContents.of(pack).isEmpty());
    }

    /** Whether only what is in the pack stands in the way. */
    public boolean refuses(CraftingInput input) {
        return shape.matches(input)
                && packs(input).anyMatch(pack -> !PackContents.of(pack).isEmpty());
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        return packs(input)
                .findFirst()
                .map(pack -> pack.transmuteCopy(made.getItem(), made.getCount()))
                .orElseGet(made::copy);
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return PackItems.UPGRADE;
    }

    static final class Serializer implements RecipeSerializer<PackUpgrade> {
        private static final MapCodec<PackUpgrade> CODEC =
                RecordCodecBuilder.mapCodec(i ->
                        i.group(
                                        Codec.STRING
                                                .optionalFieldOf("group", "")
                                                .forGetter(PackUpgrade::getGroup),
                                        CraftingBookCategory.CODEC
                                                .optionalFieldOf(
                                                        "category", CraftingBookCategory.MISC)
                                                .forGetter(PackUpgrade::category),
                                        ShapedRecipePattern.MAP_CODEC.forGetter(
                                                recipe -> recipe.shape),
                                        ItemStack.STRICT_CODEC
                                                .fieldOf("result")
                                                .forGetter(recipe -> recipe.made))
                                .apply(i, PackUpgrade::new));

        private static final StreamCodec<RegistryFriendlyByteBuf, PackUpgrade> STREAM_CODEC =
                StreamCodec.composite(
                        ByteBufCodecs.STRING_UTF8,
                        PackUpgrade::getGroup,
                        CraftingBookCategory.STREAM_CODEC,
                        PackUpgrade::category,
                        ShapedRecipePattern.STREAM_CODEC,
                        recipe -> recipe.shape,
                        ItemStack.STREAM_CODEC,
                        recipe -> recipe.made,
                        PackUpgrade::new);

        @Override
        public MapCodec<PackUpgrade> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, PackUpgrade> streamCodec() {
            return STREAM_CODEC;
        }
    }
}
