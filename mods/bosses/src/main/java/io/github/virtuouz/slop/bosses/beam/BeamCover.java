package io.github.virtuouz.slop.bosses.beam;

import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.Vec3;

/**
 * Shelter. The light comes from the beam's start: a body is out of it when tagged blocks stand
 * between the start and its feet, its middle and its head.
 */
public final class BeamCover {
    private BeamCover() {}

    public static boolean shelters(
            LevelReader level,
            Optional<TagKey<Block>> cover,
            Vec3 start,
            double x,
            double bottom,
            double height,
            double z) {
        if (cover.isEmpty()) {
            return false;
        }
        for (double share : new double[] {0.9, 0.5, 0.1}) {
            if (!blocked(level, cover.get(), new Vec3(x, bottom + height * share, z), start)) {
                return false;
            }
        }
        return true;
    }

    static boolean loaded(LevelReader level, BlockPos pos) {
        return level.getChunk(pos.getX() >> 4, pos.getZ() >> 4, ChunkStatus.FULL, false) != null;
    }

    private static boolean blocked(LevelReader level, TagKey<Block> cover, Vec3 from, Vec3 to) {
        BlockPos.MutableBlockPos chunk = new BlockPos.MutableBlockPos();
        return BlockGetter.traverseBlocks(
                from,
                to,
                level,
                (context, pos) -> {
                    // Nothing is loaded for the sake of a shadow.
                    if (!loaded(context, chunk.set(pos))) {
                        return null;
                    }
                    var state = context.getBlockState(pos);
                    if (!state.is(cover)) {
                        return null;
                    }
                    var shape = state.getCollisionShape(context, pos);
                    return shape.clip(from, to, pos) == null ? null : Boolean.TRUE;
                },
                context -> Boolean.FALSE);
    }
}
