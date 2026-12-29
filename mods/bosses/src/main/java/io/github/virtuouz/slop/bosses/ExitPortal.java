package io.github.virtuouz.slop.bosses;

import net.minecraft.world.level.Level;

/** Where the End's way out is, over which nothing may be laid down that somebody has to find. */
public final class ExitPortal {
    /** The portal with its rim, and a little round it. */
    private static final double NEAR = 7;

    private ExitPortal() {}

    public static boolean isNear(Level level, double x, double z) {
        return level.dimension() == Level.END && Math.hypot(x, z) < NEAR;
    }
}
