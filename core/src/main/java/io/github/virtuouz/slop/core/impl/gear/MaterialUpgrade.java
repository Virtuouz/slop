package io.github.virtuouz.slop.core.impl.gear;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.gear.GearMod;
import java.util.Optional;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SmithingRecipe;
import net.minecraft.world.item.crafting.SmithingRecipeInput;
import net.minecraft.world.level.Level;

/**
 * An upgrade at the smithing table for gear whose material is data, not an item of its own. The mod
 * of the gear does it, so that everything else on the piece stays.
 *
 * @param from the material that can be upgraded. No other can, which keeps the lines apart
 * @param to what it becomes
 */
public record MaterialUpgrade(
        Kind kind,
        Ingredient template,
        Ingredient addition,
        ResourceLocation from,
        ResourceLocation to)
        implements SmithingRecipe {
    /**
     * The recipes of one gear mod. Each mod has its own type: the core may run on a server alone,
     * where players without it couldn't join if it brought one.
     */
    public static final class Kind implements RecipeSerializer<MaterialUpgrade> {
        private final GearMod mod;
        private final MapCodec<MaterialUpgrade> codec =
                RecordCodecBuilder.mapCodec(i ->
                        i.group(
                                        Ingredient.CODEC_NONEMPTY
                                                .fieldOf("template")
                                                .forGetter(MaterialUpgrade::template),
                                        Ingredient.CODEC_NONEMPTY
                                                .fieldOf("addition")
                                                .forGetter(MaterialUpgrade::addition),
                                        ResourceLocation.CODEC
                                                .fieldOf("from")
                                                .forGetter(MaterialUpgrade::from),
                                        ResourceLocation.CODEC
                                                .fieldOf("to")
                                                .forGetter(MaterialUpgrade::to))
                                .apply(i, this::recipe));
        private final StreamCodec<RegistryFriendlyByteBuf, MaterialUpgrade> streamCodec =
                StreamCodec.composite(
                        Ingredient.CONTENTS_STREAM_CODEC,
                        MaterialUpgrade::template,
                        Ingredient.CONTENTS_STREAM_CODEC,
                        MaterialUpgrade::addition,
                        ResourceLocation.STREAM_CODEC,
                        MaterialUpgrade::from,
                        ResourceLocation.STREAM_CODEC,
                        MaterialUpgrade::to,
                        this::recipe);

        public Kind(GearMod mod) {
            this.mod = mod;
        }

        private MaterialUpgrade recipe(
                Ingredient template,
                Ingredient addition,
                ResourceLocation from,
                ResourceLocation to) {
            return new MaterialUpgrade(this, template, addition, from, to);
        }

        @Override
        public MapCodec<MaterialUpgrade> codec() {
            return codec;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, MaterialUpgrade> streamCodec() {
            return streamCodec;
        }
    }

    @Override
    public boolean isTemplateIngredient(ItemStack stack) {
        return template.test(stack);
    }

    @Override
    public boolean isBaseIngredient(ItemStack stack) {
        return !stack.isEmpty() && kind.mod.material(stack).equals(Optional.of(from));
    }

    @Override
    public boolean isAdditionIngredient(ItemStack stack) {
        return addition.test(stack);
    }

    @Override
    public boolean matches(SmithingRecipeInput input, Level level) {
        return template.test(input.template())
                && addition.test(input.addition())
                && !assemble(input, level.registryAccess()).isEmpty();
    }

    @Override
    public ItemStack assemble(SmithingRecipeInput input, HolderLookup.Provider registries) {
        return isBaseIngredient(input.base())
                ? kind.mod
                        .withMaterial(input.base().copyWithCount(1), to, registries)
                        .orElse(ItemStack.EMPTY)
                : ItemStack.EMPTY;
    }

    /** Nothing: what comes out depends on what is put in. */
    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean isSpecial() {
        return true;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return kind;
    }
}
