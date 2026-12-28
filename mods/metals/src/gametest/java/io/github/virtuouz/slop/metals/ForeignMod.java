package io.github.virtuouz.slop.metals;

import net.fabricmc.api.ModInitializer;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;

/** Tools and ores as another mod would bring them, which knows nothing of ours. */
public final class ForeignMod implements ModInitializer {
    private record OtherTier(TagKey<Block> getIncorrectBlocksForDrops) implements Tier {
        @Override
        public int getUses() {
            return 300;
        }

        @Override
        public float getSpeed() {
            return 6;
        }

        @Override
        public float getAttackDamageBonus() {
            return 2;
        }

        @Override
        public int getEnchantmentValue() {
            return 10;
        }

        @Override
        public Ingredient getRepairIngredient() {
            return Ingredient.of(Items.FLINT);
        }
    }

    @Override
    public void onInitialize() {
        pickaxe("stone_level_pickaxe", BlockTags.INCORRECT_FOR_STONE_TOOL);
        pickaxe("diamond_level_pickaxe", BlockTags.INCORRECT_FOR_DIAMOND_TOOL);
        // On the game's iron level, but with a tag of its own.
        pickaxe("own_tag_pickaxe", TagKey.create(Registries.BLOCK, id("incorrect_for_own_tool")));
        // On the game's stone level, and a pack counts it as steel.
        pickaxe("raised_pickaxe", BlockTags.INCORRECT_FOR_STONE_TOOL);
        ore("other_tin_ore");
        ore("iron_level_ore");
        ore("moved_ore");
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("slop_metals_test", path);
    }

    private static void pickaxe(String name, TagKey<Block> incorrect) {
        Registry.register(
                BuiltInRegistries.ITEM,
                id(name),
                new PickaxeItem(new OtherTier(incorrect), new Item.Properties()));
    }

    private static void ore(String name) {
        Registry.register(
                BuiltInRegistries.BLOCK,
                id(name),
                new Block(
                        BlockBehaviour.Properties.of().strength(3).requiresCorrectToolForDrops()));
    }
}
