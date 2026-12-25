package io.github.virtuouz.slop.bosses.bula;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * The land as Bula's attacks run over it. The server hits and a player's game draws by the same
 * answer. Trees don't count, so that a wave goes on under them, and water is ground.
 */
public final class Terrain {
    public static final int UP = 10;
    public static final int DOWN = 18;

    private Terrain() {}

    /** The top of the land there, near this height; NaN if there is none, or it isn't loaded. */
    public static double height(Level level, double x, double z, double near) {
        return height(level, x, z, near, UP, DOWN);
    }

    public static double height(
            Level level, double x, double z, double near, int above, int below) {
        BlockPos.MutableBlockPos pos =
                new BlockPos.MutableBlockPos(Mth.floor(x), Mth.floor(near) + above, Mth.floor(z));
        if (!level.hasChunk(pos.getX() >> 4, pos.getZ() >> 4)) {
            return Double.NaN;
        }
        boolean open = open(level, pos);
        for (int i = 0; i < above + below; i++) {
            pos.move(Direction.DOWN);
            BlockState state = level.getBlockState(pos);
            boolean now = open(level, pos);
            // The first floor with room over it.
            if (open && !now) {
                double top =
                        state.getFluidState().isEmpty()
                                ? state.getCollisionShape(level, pos).max(Direction.Axis.Y)
                                : state.getFluidState().getHeight(level, pos);
                return pos.getY() + top;
            }
            open = now;
        }
        return Double.NaN;
    }

    /** The place on the land under or over this one, or the place itself. */
    public static Vec3 on(Level level, Vec3 at) {
        double height = height(level, at.x, at.z, at.y);
        return Double.isNaN(height) ? at : new Vec3(at.x, height, at.z);
    }

    private static boolean open(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.isAir()
                || state.is(BlockTags.LEAVES)
                || state.is(BlockTags.LOGS)
                || state.getFluidState().isEmpty() && state.getCollisionShape(level, pos).isEmpty();
    }
}
