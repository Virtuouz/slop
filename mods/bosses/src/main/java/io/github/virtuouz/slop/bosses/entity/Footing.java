package io.github.virtuouz.slop.bosses.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Whether a place has ground all round. Arrivals, deaths and pools reach below a boss's feet and
 * count on the ground to hide that.
 */
public final class Footing {
    private Footing() {}

    /**
     * Whether every block under the circle has a solid top, with no fluid in the block above it. A
     * block that isn't loaded counts as none.
     */
    public static boolean firm(Level level, Vec3 feet, double radius) {
        int reach = (int) Math.ceil(radius);
        BlockPos middle = BlockPos.containing(feet.x, feet.y + 0.5, feet.z);
        for (int x = -reach; x <= reach; x++) {
            for (int z = -reach; z <= reach; z++) {
                if (x * x + z * z > radius * radius) {
                    continue;
                }
                BlockPos above = middle.offset(x, 0, z);
                BlockPos ground = above.below();
                if (!level.isLoaded(ground)
                        || !level.getBlockState(ground).isFaceSturdy(level, ground, Direction.UP)
                        || !level.getFluidState(above).isEmpty()) {
                    return false;
                }
            }
        }
        return true;
    }
}
