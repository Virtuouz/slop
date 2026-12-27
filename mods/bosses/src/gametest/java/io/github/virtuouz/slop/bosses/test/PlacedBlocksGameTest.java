package io.github.virtuouz.slop.bosses.test;

import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.core.api.placed.PlacedBlocks;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Random;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.storage.ChunkSerializer;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** The record of what players placed. */
public final class PlacedBlocksGameTest implements FabricGameTest {
    /** Uses an item on the top of the block below, as a player does. */
    private static void place(Scene scene, ServerPlayer player, Item item, BlockPos at) {
        ItemStack stack = new ItemStack(item);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockHitResult hit =
                new BlockHitResult(Vec3.atBottomCenterOf(at), Direction.UP, at.below(), false);
        player.gameMode.useItemOn(player, scene.level, stack, InteractionHand.MAIN_HAND, hit);
        scene.check(!scene.level.getBlockState(at).isAir(), "Placed " + item);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "placed", timeoutTicks = 300)
    public void placedBlocksAreRememberedWhereverTheyGo(GameTestHelper helper) {
        Scene scene = new Scene(helper, 104);
        ServerLevel level = scene.level;
        ServerPlayer player = scene.player(-10, -10);
        BlockPos base = scene.floor.above();
        BlockPos door = base;
        BlockPos bed = base.east(3);
        BlockPos stone = base.east(6);
        BlockPos piston = base.south(4);
        BlockPos sand = base.north(5).above(4);
        BlockPos water = base.north(10);
        BlockPos natural = base.west(3);

        level.setBlockAndUpdate(natural, Blocks.STONE.defaultBlockState());
        place(scene, player, Items.OAK_DOOR, door);
        place(scene, player, Items.RED_BED, bed);
        place(scene, player, Items.COBBLESTONE, stone);
        // A piston facing east, with a block of each kind in front.
        PlacedBlocks.placing(() ->
                level.setBlockAndUpdate(
                        piston,
                        Blocks.PISTON
                                .defaultBlockState()
                                .setValue(PistonBaseBlock.FACING, Direction.EAST)));
        level.setBlockAndUpdate(piston.east(1), Blocks.STONE.defaultBlockState());
        PlacedBlocks.placing(
                () -> level.setBlockAndUpdate(piston.east(2), Blocks.STONE.defaultBlockState()));
        level.setBlockAndUpdate(piston.north(), Blocks.REDSTONE_BLOCK.defaultBlockState());
        // Sand on a block that goes again.
        level.setBlockAndUpdate(sand.below(), Blocks.STONE.defaultBlockState());
        place(scene, player, Items.SAND, sand);
        ((BucketItem) Items.WATER_BUCKET).emptyContents(player, level, water, null);

        scene.check(PlacedBlocks.isPlaced(level, door), "Door");
        scene.check(PlacedBlocks.isPlaced(level, door.above()), "Its upper half");
        long beds =
                BlockPos.betweenClosedStream(bed.offset(-1, 0, -1), bed.offset(1, 0, 1))
                        .filter(pos -> PlacedBlocks.isPlaced(level, pos))
                        .count();
        scene.check(beds == 2, "Both halves of the bed: " + beds);
        scene.check(!PlacedBlocks.isPlaced(level, natural), "Not placed by a player");
        scene.check(!PlacedBlocks.isPlaced(level, scene.floor), "The floor");
        level.setBlockAndUpdate(sand.below(), Blocks.AIR.defaultBlockState());
        // Turning into another block.
        level.setBlockAndUpdate(stone, Blocks.MOSSY_COBBLESTONE.defaultBlockState());
        scene.check(PlacedBlocks.isPlaced(level, stone), "Kept by another block");

        scene.after(
                60,
                () -> {
                    scene.check(level.getBlockState(piston.east(3)).is(Blocks.STONE), "It pushed");
                    scene.check(PlacedBlocks.isPlaced(level, piston.east(1)), "Its head");
                    scene.check(!PlacedBlocks.isPlaced(level, piston.east(2)), "A moved one");
                    scene.check(PlacedBlocks.isPlaced(level, piston.east(3)), "Its neighbor");
                    scene.check(!PlacedBlocks.isPlaced(level, sand), "The sand left");
                    scene.check(PlacedBlocks.isPlaced(level, base.north(5)), "And landed");
                    scene.check(!level.getBlockState(water.east(2)).isAir(), "Water flowed");
                    scene.check(PlacedBlocks.isPlaced(level, water.east(2)), "Flowing water");
                    level.destroyBlock(stone, false);
                    scene.check(!PlacedBlocks.isPlaced(level, stone), "Gone with the block");
                    level.setBlockAndUpdate(water, Blocks.AIR.defaultBlockState());
                    scene.end();
                });
    }

    private static int saved(ServerLevel level, LevelChunk chunk) throws IOException {
        CompoundTag tag = ChunkSerializer.write(level, chunk);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        NbtIo.writeCompressed(tag, bytes);
        return bytes.size();
    }

    /** A chunk with 16 sections built full, half of it at random, which packs worst. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "placed_cost", timeoutTicks = 300)
    public void measureAHeavilyBuiltChunk(GameTestHelper helper) throws IOException {
        Scene scene = new Scene(helper, 105);
        ServerLevel level = scene.level;
        LevelChunk chunk = level.getChunkAt(scene.floor);
        int x = chunk.getPos().getMinBlockX();
        int z = chunk.getPos().getMinBlockZ();
        Random random = new Random(1);
        long marks = 0;
        for (BlockPos pos : BlockPos.betweenClosed(x, 64, z, x + 15, 319, z + 15)) {
            Arena.set(level, pos, Blocks.STONE.defaultBlockState());
        }
        int bare = saved(level, chunk);
        long began = System.nanoTime();
        for (BlockPos pos : BlockPos.betweenClosed(x, 64, z, x + 15, 319, z + 15)) {
            if (random.nextBoolean()) {
                PlacedBlocks.set(chunk, pos, true);
                marks++;
            }
        }
        double perMark = (System.nanoTime() - began) / 65536.0;
        int half = saved(level, chunk);
        for (BlockPos pos : BlockPos.betweenClosed(x, 64, z, x + 15, 319, z + 15)) {
            PlacedBlocks.set(chunk, pos, true);
        }
        int full = saved(level, chunk);
        scene.check(PlacedBlocks.isPlaced(chunk, new BlockPos(x, 319, z)), "Marked");
        SlopBosses.LOGGER.info(
                "MEASURED record of {} marks in 16 sections: {} bytes of bits in memory, saved"
                        + " chunk {} bytes bare, {} half at random, {} full; {} ns a mark",
                marks,
                16 * 512,
                bare,
                half,
                full,
                perMark);
        scene.check(half - bare < 12_000, "Saved size " + (half - bare));
        scene.check(full - bare < 2_000, "Saved size " + (full - bare));
        for (BlockPos pos : BlockPos.betweenClosed(x, 64, z, x + 15, 319, z + 15)) {
            Arena.set(level, pos, Blocks.AIR.defaultBlockState());
        }
        scene.check(!PlacedBlocks.isPlaced(chunk, new BlockPos(x, 319, z)), "Cleared");
        scene.end();
    }
}
