package io.github.virtuouz.slop.blocks;

import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.DirectionalPlaceContext;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ComposterBlock;
import net.minecraft.world.level.block.DoublePlantBlock;

public final class PlantGameTest implements FabricGameTest {
    @GameTest(template = EMPTY_STRUCTURE)
    public void fileOnlyCube(GameTestHelper helper) {
        var id = ResourceLocation.parse("slop_blocks_test:slate");
        Block block = BuiltInRegistries.BLOCK.get(id);
        helper.assertTrue(
                block != Blocks.AIR && block.asItem() == BuiltInRegistries.ITEM.get(id),
                "missing cube");
        helper.assertTrue(
                block.defaultBlockState().requiresCorrectToolForDrops(), "tool requirement");
        helper.setBlock(1, 1, 1, block);
        helper.assertBlockPresent(block, 1, 1, 1);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void harvestAndPlant(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(3, 3, 3));
        for (String name :
                List.of(
                        "lidwort",
                        "stillwing",
                        "coiltongue",
                        "hushpod",
                        "mothshelf",
                        "broodreed")) {
            Block block =
                    BuiltInRegistries.BLOCK.get(ResourceLocation.parse("slop_blocks:" + name));
            Direction face =
                    switch (name) {
                        case "hushpod" -> Direction.DOWN;
                        case "mothshelf" -> Direction.SOUTH;
                        default -> Direction.UP;
                    };
            BlockPos support = pos.relative(face.getOpposite());
            var item = (BlockItem) block.asItem();
            var context =
                    new DirectionalPlaceContext(
                            level, pos, face.getOpposite(), new ItemStack(item), face);
            helper.assertFalse(item.place(context).consumesAction(), name + " in air");
            level.setBlockAndUpdate(
                    support,
                    (face == Direction.UP ? Blocks.MOSS_BLOCK : Blocks.CHERRY_LOG)
                            .defaultBlockState());
            helper.assertTrue(item.place(context).consumesAction(), name + " placement");
            var state = level.getBlockState(pos);
            helper.assertTrue(
                    state.is(block)
                            && state.getLightEmission()
                                    == (name.equals("coiltongue") || name.equals("hushpod")
                                            ? 7
                                            : 6),
                    name + " light");
            if (block instanceof DoublePlantBlock) {
                helper.assertTrue(level.getBlockState(pos.above()).is(block), "upper half");
                helper.assertTrue(
                        level.getBlockState(pos.above()).getLightEmission() == 7, "upper light");
                helper.assertTrue(
                        Block.getDrops(level.getBlockState(pos.above()), level, pos.above(), null)
                                .isEmpty(),
                        "double drop");
            }
            var drops = Block.getDrops(state, level, pos, null);
            helper.assertTrue(drops.size() == 1 && drops.getFirst().is(item), name + " drop");
            var input = CraftingInput.of(1, 1, drops);
            var recipe =
                    level.getRecipeManager()
                            .getRecipeFor(RecipeType.CRAFTING, input, level)
                            .orElseThrow();
            helper.assertTrue(
                    recipe.value().assemble(input, level.registryAccess()).getItem()
                            instanceof DyeItem,
                    name + " dye");
            helper.assertTrue(ComposterBlock.COMPOSTABLES.getFloat(item) > 0, name + " compost");
            level.removeBlock(support, false);
            helper.assertTrue(
                    level.isEmptyBlock(pos) && level.isEmptyBlock(pos.above()),
                    name + " without support");
        }
        helper.succeed();
    }
}
