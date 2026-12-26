package io.github.virtuouz.slop.bosses.celophane;

import io.github.virtuouz.slop.bosses.entity.Boss;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Where the hole opens: above the ground on the side of the arena away from her, so that what the
 * dead carried falls onto it, never into the void or the exit portal.
 *
 * @param at the middle of the hole
 * @param ground the place under it
 */
record DoomSpot(Vec3 at, Vec3 ground) {
    /** Ground this much higher or lower than hers is a tower's top or a pit. */
    private static final int LEVEL = 10;

    /** What falls from the hole scatters: the ground has to reach this far round. */
    private static final int ROUND = 3;

    private static final int[] FARTHER = {0, -4, 4, -8, 8, -12, -16};
    private static final int[] TURNED = {0, 20, -20, 40, -40, 70, -70, 110, -110, 180};

    /** The End's exit portal and a little round it. */
    private static final double PORTAL = 7;

    /**
     * @param usual how far from the middle of the arena, if there is ground
     * @param height above that ground
     */
    @Nullable
    static DoomSpot find(Boss boss, double usual, double height) {
        ServerLevel level = (ServerLevel) boss.level();
        Vec3 home = boss.home() == null ? boss.position() : boss.home();
        // The island's middle is where the exit portal is. Elsewhere it is before her.
        boolean end = level.dimension() == Level.END && home.horizontalDistance() < 160;
        Vec3 ahead = Vec3.directionFromRotation(0, boss.getYRot());
        Vec3 middle = end ? new Vec3(0.5, home.y, 0.5) : home;
        Vec3 away = new Vec3(middle.x - home.x, 0, middle.z - home.z);
        away = away.lengthSqr() < 4 ? ahead : away.normalize();
        for (int turned : TURNED) {
            Vec3 way = away.yRot((float) Math.toRadians(turned));
            for (int farther : FARTHER) {
                double distance = usual + farther;
                if (distance < 0) {
                    continue;
                }
                Vec3 flat = middle.add(way.scale(distance));
                double ground = ground(level, flat, home.y);
                if (!Double.isNaN(ground)) {
                    Vec3 under = new Vec3(flat.x, ground, flat.z);
                    return new DoomSpot(under.add(0, height, 0), under);
                }
            }
        }
        return null;
    }

    /** Directly between the two Wounds, with the same safe ground for drops. */
    @Nullable
    static DoomSpot between(Boss boss, Vec3 left, Vec3 right, double height) {
        Vec3 middle = left.lerp(right, 0.5);
        double y = ground((ServerLevel) boss.level(), middle, boss.getY());
        if (Double.isNaN(y)) {
            return null;
        }
        Vec3 under = new Vec3(middle.x, y, middle.z);
        return new DoomSpot(under.add(0, height, 0), under);
    }

    /** The height to stand at under the spot, or NaN where the spot won't do. */
    private static double ground(ServerLevel level, Vec3 at, double hers) {
        if (level.dimension() == Level.END && at.horizontalDistance() < PORTAL) {
            return Double.NaN;
        }
        double middle = Double.NaN;
        for (int x = -ROUND; x <= ROUND; x += ROUND) {
            for (int z = -ROUND; z <= ROUND; z += ROUND) {
                int bx = (int) Math.floor(at.x) + x;
                int bz = (int) Math.floor(at.z) + z;
                if (level.getChunk(bx >> 4, bz >> 4, ChunkStatus.FULL, false) == null) {
                    return Double.NaN;
                }
                int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, bx, bz);
                BlockState under = level.getBlockState(new BlockPos(bx, top - 1, bz));
                if (top <= level.getMinBuildHeight()
                        || Math.abs(top - hers) > LEVEL
                        || under.is(Blocks.END_PORTAL)
                        || under.is(Blocks.END_GATEWAY)) {
                    return Double.NaN;
                }
                if (x == 0 && z == 0) {
                    middle = top;
                }
            }
        }
        return middle;
    }
}
