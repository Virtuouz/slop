package io.github.virtuouz.slop.bosses.reset;

import io.github.virtuouz.slop.bosses.reset.mixin.NavigatingMobsAccessor;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;

/**
 * Tells walking mobs about many changed blocks at once. The game asks every mob about every block
 * that changes its shape, whether the block is near its path. While changes are held back here, it
 * doesn't; afterwards every mob is asked once, about the block nearest to it of the box around all
 * that changed. Who would have looked for a new path still does, and sees the blocks as they are
 * after all of it. Everything else that follows a block change happens as usual.
 */
public final class PathNotices {
    private static ServerLevel holding;
    private static int minX;
    private static int minY;
    private static int minZ;
    private static int maxX;
    private static int maxY;
    private static int maxZ;
    private static boolean changed;

    private PathNotices() {}

    /** Does work that changes many blocks of a world, and then tells its mobs. */
    public static void afterwards(ServerLevel level, Runnable work) {
        holding = level;
        changed = false;
        minX = minY = minZ = Integer.MAX_VALUE;
        maxX = maxY = maxZ = Integer.MIN_VALUE;
        try {
            work.run();
        } finally {
            holding = null;
            if (changed) {
                tell(level);
            }
        }
    }

    /** For the mixin: whether the mobs hear of this block later, together with others. */
    public static boolean hold(ServerLevel level, BlockPos pos) {
        if (level != holding) {
            return false;
        }
        changed = true;
        minX = Math.min(minX, pos.getX());
        minY = Math.min(minY, pos.getY());
        minZ = Math.min(minZ, pos.getZ());
        maxX = Math.max(maxX, pos.getX());
        maxY = Math.max(maxY, pos.getY());
        maxZ = Math.max(maxZ, pos.getZ());
        return true;
    }

    private static void tell(ServerLevel level) {
        // Looking for a path may not happen while the mobs are being gone through.
        List<PathNavigation> again = new ArrayList<>();
        for (Mob mob : ((NavigatingMobsAccessor) level).slopBosses$navigatingMobs()) {
            PathNavigation navigation = mob.getNavigation();
            Path path = navigation.getPath();
            Node end = path == null ? null : path.getEndNode();
            // The game measures from halfway to where the path ends. A mob without one is asked
            // all the same, as the game would.
            double x = end == null ? mob.getX() : (end.x + mob.getX()) / 2;
            double y = end == null ? mob.getY() : (end.y + mob.getY()) / 2;
            double z = end == null ? mob.getZ() : (end.z + mob.getZ()) / 2;
            BlockPos nearest =
                    new BlockPos(
                            Mth.clamp(Mth.floor(x), minX, maxX),
                            Mth.clamp(Mth.floor(y), minY, maxY),
                            Mth.clamp(Mth.floor(z), minZ, maxZ));
            if (navigation.shouldRecomputePath(nearest)) {
                again.add(navigation);
            }
        }
        again.forEach(PathNavigation::recomputePath);
    }
}
