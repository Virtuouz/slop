package io.github.virtuouz.slop.events;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

final class SpawnSites {
    private SpawnSites() {}

    static boolean fits(ServerLevel level, BlockPos pos, AABB box, EntityType<?> type) {
        return clear(level, pos, box, type) && covered(level, box);
    }

    static boolean clear(ServerLevel level, BlockPos pos, AABB box, EntityType<?> type) {
        return clear(level, pos, box, type, false);
    }

    static boolean clear(
            ServerLevel level, BlockPos pos, AABB box, EntityType<?> type, boolean allowGrass) {
        if (!level.isPositionEntityTicking(pos)
                || !level.getWorldBorder().isWithinBounds(box)
                || box.maxY > level.getMaxBuildHeight()
                || box.minY <= level.getMinBuildHeight()) return false;
        for (var block :
                BlockPos.betweenClosed(
                        BlockPos.containing(box.minX, box.minY, box.minZ),
                        BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
            var chunk = level.getChunkSource().getChunkNow(block.getX() >> 4, block.getZ() >> 4);
            if (chunk == null) return false;
            var state = chunk.getBlockState(block);
            if (!state.isAir()
                    && !(allowGrass
                            && (state.is(Blocks.SHORT_GRASS)
                                    || state.is(Blocks.TALL_GRASS)
                                    || state.is(Blocks.FERN)))) return false;
        }
        var floor = level.getBlockState(pos.below());
        if (!floor.isFaceSturdy(level, pos.below(), Direction.UP)
                || floor.hasBlockEntity()
                || type.isBlockDangerous(floor)
                || !level.noCollision(box)
                || !level.getEntities(null, box).isEmpty()) return false;
        return true;
    }

    static boolean covered(ServerLevel level, AABB box) {
        for (var player : level.players()) {
            var eye = player.getEyePosition();
            if (eye.distanceToSqr(box.getCenter()) > 256 * 256) continue;
            if (!hidden(level, eye, box.getCenter())) return false;
            for (int i = 0; i < 8; i++) {
                var corner =
                        new Vec3(
                                (i & 1) == 0 ? box.minX : box.maxX,
                                (i & 2) == 0 ? box.minY : box.maxY,
                                (i & 4) == 0 ? box.minZ : box.maxZ);
                if (!hidden(level, eye, corner)) return false;
            }
        }
        return true;
    }

    static boolean distant(ServerLevel level, Vec3 feet) {
        boolean far = true;
        boolean unseen = true;
        for (var player : level.players()) {
            double distance = player.distanceToSqr(feet);
            if (distance < 12 * 12) return false;
            if (distance < 24 * 24) far = false;
            // Treat the entire forward hemisphere as visible.
            if (player.getLookAngle().dot(feet.subtract(player.getEyePosition())) >= 0)
                unseen = false;
            if (!far && !unseen) return false;
        }
        return true;
    }

    static double nearest(ServerLevel level, Vec3 feet) {
        double nearest = Double.MAX_VALUE;
        for (var player : level.players()) nearest = Math.min(nearest, player.distanceToSqr(feet));
        return nearest;
    }

    // A collision ray also hits clear glass. Require opaque cover, without fetching chunks.
    private static boolean hidden(ServerLevel level, Vec3 eye, Vec3 target) {
        return BlockGetter.traverseBlocks(
                eye,
                target,
                level,
                (world, pos) -> {
                    var chunk =
                            world.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
                    if (chunk == null) return Boolean.FALSE;
                    if (chunk.getBlockState(pos).isSolidRender(chunk, pos)) return Boolean.TRUE;
                    return null;
                },
                world -> false);
    }
}
