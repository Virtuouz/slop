package io.github.virtuouz.slop.bosses.beam;

import java.util.Optional;
import java.util.function.UnaryOperator;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.Vec3;

/**
 * Shelter. The light comes from the beam's start, or falls the same way everywhere: a body is out
 * of it when tagged blocks stand between it and the light, for its feet, its middle and its head.
 */
public final class BeamCover {
    private BeamCover() {}

    /**
     * @param light where the light that falls on a place comes from
     */
    public static boolean shelters(
            LevelReader level,
            Optional<TagKey<Block>> cover,
            UnaryOperator<Vec3> light,
            double x,
            double bottom,
            double height,
            double z) {
        if (cover.isEmpty()) {
            return false;
        }
        for (double share : new double[] {0.9, 0.5, 0.1}) {
            Vec3 from = new Vec3(x, bottom + height * share, z);
            if (!blocked(level, cover.get(), from, below(level, from, light.apply(from)))) {
                return false;
            }
        }
        return true;
    }

    /** The way to the light as far as there can be blocks. */
    private static Vec3 below(LevelReader level, Vec3 from, Vec3 to) {
        double top = level.getMaxBuildHeight();
        return to.y <= top || from.y >= top ? to : from.lerp(to, (top - from.y) / (to.y - from.y));
    }

    static boolean loaded(LevelReader level, BlockPos pos) {
        return chunk(level, pos) != null;
    }

    private static ChunkAccess chunk(LevelReader level, BlockPos pos) {
        return level.getChunk(pos.getX() >> 4, pos.getZ() >> 4, ChunkStatus.FULL, false);
    }

    private static boolean blocked(LevelReader level, TagKey<Block> cover, Vec3 from, Vec3 to) {
        // The way goes through many blocks of few chunks.
        ChunkAccess[] last = new ChunkAccess[1];
        return BlockGetter.traverseBlocks(
                from,
                to,
                level,
                (context, pos) -> {
                    // Nothing is loaded for the sake of a shadow.
                    ChunkAccess chunk = last[0];
                    if (chunk == null
                            || chunk.getPos().x != pos.getX() >> 4
                            || chunk.getPos().z != pos.getZ() >> 4) {
                        chunk = chunk(context, pos);
                        last[0] = chunk;
                    }
                    if (chunk == null) {
                        return null;
                    }
                    var state = chunk.getBlockState(pos);
                    if (state.isAir() || !state.is(cover)) {
                        return null;
                    }
                    var shape = state.getCollisionShape(context, pos);
                    return shape.clip(from, to, pos) == null ? null : Boolean.TRUE;
                },
                context -> Boolean.FALSE);
    }
}
