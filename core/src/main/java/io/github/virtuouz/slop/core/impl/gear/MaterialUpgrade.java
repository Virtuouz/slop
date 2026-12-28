package io.github.virtuouz.slop.core.impl.gear;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.SlopCore;
import io.github.virtuouz.slop.core.api.gear.GearMod;
import java.util.Optional;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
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
        Ingredient template, Ingredient addition, ResourceLocation from, ResourceLocation to)
        implements SmithingRecipe {
    private static final MapCodec<MaterialUpgrade> CODEC =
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
                            .apply(i, MaterialUpgrade::new));

    private static final StreamCodec<RegistryFriendlyByteBuf, MaterialUpgrade> STREAM_CODEC =
            StreamCodec.composite(
                    Ingredient.CONTENTS_STREAM_CODEC,
                    MaterialUpgrade::template,
                    Ingredient.CONTENTS_STREAM_CODEC,
                    MaterialUpgrade::addition,
                    ResourceLocation.STREAM_CODEC,
                    MaterialUpgrade::from,
                    ResourceLocation.STREAM_CODEC,
                    MaterialUpgrade::to,
                    MaterialUpgrade::new);

    private static final RecipeSerializer<MaterialUpgrade> SERIALIZER =
            new RecipeSerializer<>() {
                @Override
                public MapCodec<MaterialUpgrade> codec() {
                    return CODEC;
                }

                @Override
                public StreamCodec<RegistryFriendlyByteBuf, MaterialUpgrade> streamCodec() {
                    return STREAM_CODEC;
                }
            };

    public static void register() {
        Registry.register(
                BuiltInRegistries.RECIPE_SERIALIZER,
                ResourceLocation.fromNamespaceAndPath(SlopCore.MOD_ID, "material_upgrade"),
                SERIALIZER);
    }

    @Override
    public boolean isTemplateIngredient(ItemStack stack) {
        return template.test(stack);
    }

    @Override
    public boolean isBaseIngredient(ItemStack stack) {
        return mod(stack).isPresent();
    }

    @Override
    public boolean isAdditionIngredient(ItemStack stack) {
        return addition.test(stack);
    }

    private Optional<GearMod> mod(ItemStack stack) {
        return stack.isEmpty()
                ? Optional.empty()
                : GearMods.all().stream()
                        .filter(mod -> mod.material(stack).equals(Optional.of(from)))
                        .findFirst();
    }

    @Override
    public boolean matches(SmithingRecipeInput input, Level level) {
        return template.test(input.template())
                && addition.test(input.addition())
                && !assemble(input, level.registryAccess()).isEmpty();
    }

    @Override
    public ItemStack assemble(SmithingRecipeInput input, HolderLookup.Provider registries) {
        return mod(input.base())
                .flatMap(mod -> mod.withMaterial(input.base().copyWithCount(1), to, registries))
                .orElse(ItemStack.EMPTY);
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
        return SERIALIZER;
    }
}
