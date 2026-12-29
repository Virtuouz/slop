package io.github.virtuouz.slop.vigils.fire;

import java.util.Comparator;
import java.util.Optional;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.vehicle.DismountHelper;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/** Where somebody can stand beside a fire or another player. */
public final class SafeGround {
    // How far before the fire one likes to stand.
    private static final int BEFORE = 2;

    private SafeGround() {}

    /**
     * The best place: on firm ground, dry, with nothing that hurts, and with no wall between it and
     * the fire. As close as can be to the keeper's face, or empty if there is none.
     */
    static Optional<Vec3> near(ServerLevel level, BlockPos fire, Direction facing, int within) {
        return near(level, fire, Vec3.atBottomCenterOf(fire.relative(facing, BEFORE)), within)
                .findFirst();
    }

    /**
     * Every such place around a block, but not on it, the closest to the liked one first. Looks no
     * further than it is asked to.
     */
    public static Stream<Vec3> near(ServerLevel level, BlockPos middle, Vec3 liked, int within) {
        return StreamSupport.stream(
                        BlockPos.betweenClosed(
                                        middle.offset(-within, -2, -within),
                                        middle.offset(within, 1, within))
                                .spliterator(),
                        false)
                // Not on the keeper's head.
                .filter(pos -> pos.getX() != middle.getX() || pos.getZ() != middle.getZ())
                .map(BlockPos::immutable)
                .sorted(
                        Comparator.comparingDouble((BlockPos pos) -> pos.distToCenterSqr(liked))
                                .thenComparing(pos -> pos))
                .map(pos -> stand(level, pos))
                .flatMap(Optional::stream)
                .filter(at -> isOpen(level, middle, at));
    }

    private static Optional<Vec3> stand(ServerLevel level, BlockPos pos) {
        Vec3 at = DismountHelper.findSafeDismountLocation(EntityType.PLAYER, level, pos, true);
        if (at == null) {
            return Optional.empty();
        }
        BlockPos feet = BlockPos.containing(at);
        boolean dry =
                level.getFluidState(feet.below()).isEmpty()
                        && level.getFluidState(feet).isEmpty()
                        && level.getFluidState(feet.above()).isEmpty();
        // The game's own look leaves out what hurts at the height of the head.
        boolean harmless =
                !EntityType.PLAYER.isBlockDangerous(level.getBlockState(feet.above()))
                        && !EntityType.PLAYER.isBlockDangerous(level.getBlockState(feet.below()))
                        && !level.getBlockState(feet).is(BlockTags.FIRE);
        return dry && harmless ? Optional.of(at) : Optional.empty();
    }

    /** Nobody comes out on the other side of a wall, or on another floor. */
    private static boolean isOpen(ServerLevel level, BlockPos middle, Vec3 at) {
        Vec3 over = Vec3.atBottomCenterOf(middle).add(0, 1.2, 0);
        ClipContext way =
                new ClipContext(
                        at.add(0, 1.2, 0),
                        over,
                        ClipContext.Block.COLLIDER,
                        ClipContext.Fluid.NONE,
                        CollisionContext.empty());
        return level.clip(way).getType() == HitResult.Type.MISS;
    }
}
