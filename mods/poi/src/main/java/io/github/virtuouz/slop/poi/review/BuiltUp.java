package io.github.virtuouz.slop.poi.review;

import io.github.virtuouz.slop.poi.SlopPoi;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What counts as built up, so that a place isn't put over someone's work without asking: any block
 * that isn't air, a fluid or in the block tag {@code #slop_poi:natural}; any block that keeps data,
 * such as a chest, a sign or a spawner; and leaves that a player placed. A house of dirt or logs
 * passes as natural.
 */
final class BuiltUp {
    static final TagKey<Block> NATURAL =
            TagKey.create(
                    Registries.BLOCK,
                    ResourceLocation.fromNamespaceAndPath(SlopPoi.MOD_ID, "natural"));

    private BuiltUp() {}

    static boolean is(BlockState state) {
        if (state.isAir() || state.getBlock() instanceof LiquidBlock) {
            return false;
        }
        if (state.hasBlockEntity()) {
            return true;
        }
        if (state.getBlock() instanceof LeavesBlock && state.getValue(LeavesBlock.PERSISTENT)) {
            return true;
        }
        return !state.is(NATURAL);
    }
}
