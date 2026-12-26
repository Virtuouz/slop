package io.github.virtuouz.slop.armor.impl.trim;

import io.github.virtuouz.slop.armor.SlopArmor;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A way through a wall for a whole body: which blocks are in it, and where one comes out.
 *
 * @param wall every block passed, the first one first
 * @param side how far the wall's far side is along the way, as a coordinate
 * @param to where the player stands afterwards
 */
record Passage(List<BlockPos> wall, double side, Vec3 to) {
    /** Blocks that let nobody through, though they can be broken. */
    static final TagKey<Block> STOPS = TagKey.create(Registries.BLOCK, SlopArmor.id("not_passed"));

    // Room between the body and the wall behind it, so that it doesn't count as touching.
    private static final double GAP = 0.02;
    private static final double REACH = 0.06;
    private static final double DROP = 3;

    /** Whether the player stands right at a wall on this side. */
    static boolean touches(ServerPlayer player, Direction to) {
        AABB body = player.getBoundingBox();
        AABB ahead = body.move(Vec3.atLowerCornerOf(to.getNormal()).scale(REACH));
        return player.level().getBlockCollisions(player, ahead).iterator().hasNext();
    }

    /** Where the feet would be if the body stood in the wall's surface. */
    static Vec3 face(ServerPlayer player, Direction to) {
        double half = player.getBbWidth() / 2 - 0.03;
        return player.position().add(Vec3.atLowerCornerOf(to.getNormal()).scale(half));
    }

    /** Where the outline stands on the far side of the wall. */
    Vec3 exit(Direction direction) {
        double at = side + 0.05 * direction.getAxisDirection().getStep();
        return direction.getAxis() == Direction.Axis.X
                ? new Vec3(at, to.y, to.z)
                : new Vec3(to.x, to.y, at);
    }

    /** The first spot behind the wall with room for a standing body, at most this far through. */
    static Optional<Passage> find(ServerPlayer player, Direction direction, int blocks) {
        ServerLevel level = player.serverLevel();
        Direction.Axis axis = direction.getAxis();
        int sign = direction.getAxisDirection().getStep();
        AABB body = player.getDimensions(Pose.STANDING).makeBoundingBox(player.position());
        double front = sign > 0 ? body.max(axis) : body.min(axis);
        int first = (int) Math.floor(front + sign * REACH);
        for (int layers = 1; layers <= blocks; layers++) {
            double side = sign > 0 ? first + layers : first - layers + 1;
            double back = sign > 0 ? body.min(axis) : body.max(axis);
            double moved = side + sign * GAP - back;
            Vec3 way = axis == Direction.Axis.X ? new Vec3(moved, 0, 0) : new Vec3(0, 0, moved);
            Vec3 spot = floor(level, player, body.move(way));
            if (spot == null) {
                continue;
            }
            List<BlockPos> wall = between(level, player, body.minmax(body.move(way)), direction);
            return wall != null && !wall.isEmpty()
                    ? Optional.of(new Passage(wall, side, spot))
                    : Optional.empty();
        }
        return Optional.empty();
    }

    /** Where this body comes to stand, or null if it has no room or would fall too far. */
    private static Vec3 floor(ServerLevel level, ServerPlayer player, AABB body) {
        BlockPos below = BlockPos.containing(body.minX, body.minY - DROP - 1, body.minZ);
        BlockPos above = BlockPos.containing(body.maxX, body.maxY, body.maxZ);
        if (below.getY() < level.getMinBuildHeight()
                || !BlockPos.betweenClosedStream(below, above).allMatch(level::isLoaded)
                || !free(level, player, body)) {
            return null;
        }
        Vec3 down = new Vec3(0, -DROP - 0.01, 0);
        double fall = Entity.collideBoundingBox(player, down, body, level, List.of()).y;
        AABB stands = body.move(0, fall, 0);
        return fall > -DROP - 0.005 && free(level, player, stands)
                ? new Vec3(stands.getCenter().x, stands.minY, stands.getCenter().z)
                : null;
    }

    private static boolean free(ServerLevel level, ServerPlayer player, AABB body) {
        return level.getWorldBorder().isWithinBounds(body)
                && level.noCollision(player, body)
                && !level.containsAnyLiquid(body)
                // Nobody comes out in a fire, or on something that burns.
                && BlockPos.betweenClosedStream(body.expandTowards(0, -0.1, 0))
                        .map(level::getBlockState)
                        .noneMatch(Passage::hurts);
    }

    private static boolean hurts(BlockState state) {
        return state.is(BlockTags.FIRE)
                || state.is(BlockTags.CAMPFIRES)
                || state.is(Blocks.MAGMA_BLOCK)
                || state.is(Blocks.CACTUS)
                || state.is(Blocks.SWEET_BERRY_BUSH)
                || state.is(Blocks.WITHER_ROSE)
                || state.is(Blocks.POWDER_SNOW);
    }

    /** The blocks in the way, or null if one of them lets nobody through. */
    private static List<BlockPos> between(
            ServerLevel level, ServerPlayer player, AABB way, Direction direction) {
        List<BlockPos> wall = new ArrayList<>();
        AABB inside = way.deflate(1e-4);
        for (BlockPos at :
                BlockPos.betweenClosed(
                        BlockPos.containing(inside.minX, inside.minY, inside.minZ),
                        BlockPos.containing(inside.maxX, inside.maxY, inside.maxZ))) {
            BlockState state = level.getBlockState(at);
            VoxelShape shape = state.getCollisionShape(level, at, CollisionContext.of(player));
            if (shape.isEmpty()
                    || shape.toAabbs().stream()
                            .noneMatch(part -> part.move(at).intersects(inside))) {
                continue;
            }
            if (state.is(STOPS) || state.getDestroySpeed(level, at) < 0) {
                return null;
            }
            wall.add(at.immutable());
        }
        wall.sort((a, b) ->
                direction.getAxisDirection().getStep()
                        * Integer.compare(a.get(direction.getAxis()), b.get(direction.getAxis())));
        return wall;
    }

    /**
     * Whether nobody minds. Asks what decides about breaking a block, as mods that protect land
     * answer there: for every block of the wall, and for the floor on both sides, so that nobody
     * gets into or out of land where they may break nothing. Nothing is broken.
     */
    boolean allowed(ServerPlayer player) {
        List<BlockPos> asked = new ArrayList<>(wall);
        asked.add(player.getOnPos());
        asked.add(BlockPos.containing(to.x, to.y - 0.01, to.z));
        ServerLevel level = player.serverLevel();
        for (BlockPos at : asked) {
            BlockState state = level.getBlockState(at);
            if (!level.mayInteract(player, at)
                    || player.blockActionRestricted(
                            level, at, player.gameMode.getGameModeForPlayer())
                    || !PlayerBlockBreakEvents.BEFORE
                            .invoker()
                            .beforeBlockBreak(level, player, at, state, level.getBlockEntity(at))) {
                return false;
            }
        }
        return true;
    }
}
