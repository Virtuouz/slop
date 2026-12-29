package io.github.virtuouz.slop.occupations.impl;

import io.github.virtuouz.slop.occupations.SlopOccupations;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.state.BlockState;

/** A pack can narrow or widen the tag, but cannot give a miner access to stores or spawn. */
public final class MiningSite {
    private static final TagKey<Block> DIGGABLE =
            TagKey.create(Registries.BLOCK, SlopOccupations.id("diggable"));

    private MiningSite() {}

    public static boolean allowed(ServerLevel level, Mob mob, Player target, BlockPos pos) {
        return level.mayInteract(target, pos) && enabled(level) && breakable(level, mob, pos);
    }

    static boolean nearby(ServerLevel level, Mob mob) {
        BlockPos feet = mob.blockPosition();
        if (!enabled(level)
                || protectedSpawn(level, feet)
                || !level.getWorldBorder().isWithinBounds(feet)) return false;
        for (BlockPos pos : BlockPos.betweenClosed(feet.offset(-3, -1, -3), feet.offset(3, 1, 3))) {
            if (level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) != null
                    && level.getBlockState(pos).is(DIGGABLE)
                    && level.getWorldBorder().isWithinBounds(pos)
                    && breakable(level, mob, pos)) return true;
        }
        return false;
    }

    private static boolean enabled(ServerLevel level) {
        return SlopOccupations.CONFIG.get().mining().enabled()
                && level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)
                && level.getGameRules().getBoolean(GameRules.RULE_DOBLOCKDROPS);
    }

    private static boolean breakable(ServerLevel level, Mob mob, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!mob.mayInteract(level, pos)
                || protectedSpawn(level, pos)
                || !state.is(DIGGABLE)
                || state.getDestroySpeed(level, pos) < 0
                || !state.isCollisionShapeFullBlock(level, pos)
                || !state.getFluidState().isEmpty()
                || forbidden(state)
                || level.getBlockEntity(pos) != null) {
            return false;
        }
        // Don't pull the floor from under a door or dislodge a neighbouring container.
        for (Direction side : Direction.values()) {
            BlockPos adjacent = pos.relative(side);
            if (level.getChunkSource().getChunkNow(adjacent.getX() >> 4, adjacent.getZ() >> 4)
                    == null) return false;
            BlockState neighbor = level.getBlockState(adjacent);
            if (neighbor.hasBlockEntity()
                    || neighbor.getBlock() instanceof DoorBlock
                    || neighbor.getBlock() instanceof BedBlock
                    || neighbor.is(BlockTags.PORTALS)
                    || side == Direction.UP && neighbor.getBlock() instanceof FallingBlock) {
                return false;
            }
        }
        return true;
    }

    static boolean protectedSpawn(ServerLevel level, BlockPos pos) {
        // Even an operator as the target doesn't give the miner permission.
        int radius = level.getServer().getSpawnProtectionRadius();
        BlockPos spawn = level.getSharedSpawnPos();
        return level.dimension() == Level.OVERWORLD
                && radius > 0
                && Math.abs(pos.getX() - spawn.getX()) <= radius
                && Math.abs(pos.getZ() - spawn.getZ()) <= radius;
    }

    private static boolean forbidden(BlockState state) {
        return state.hasBlockEntity()
                || state.getBlock() instanceof BedBlock
                || state.getBlock() instanceof DoorBlock
                || state.is(BlockTags.BEDS)
                || state.is(BlockTags.DOORS)
                || state.is(BlockTags.PORTALS)
                || state.is(Blocks.OBSIDIAN)
                || state.is(Blocks.CRYING_OBSIDIAN)
                || state.is(Blocks.BEDROCK)
                || state.is(Blocks.SPAWNER)
                || state.is(Blocks.TRIAL_SPAWNER)
                || state.is(Blocks.END_PORTAL_FRAME)
                || state.is(Blocks.END_PORTAL)
                || state.is(Blocks.END_GATEWAY)
                || state.is(Blocks.NETHER_PORTAL)
                || state.is(Blocks.RESPAWN_ANCHOR);
    }
}
