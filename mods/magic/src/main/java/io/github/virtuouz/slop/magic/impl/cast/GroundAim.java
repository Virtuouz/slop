package io.github.virtuouz.slop.magic.impl.cast;

import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The place on the ground that somebody aims at. Asked the same way by the server, whose answer
 * counts, and the player's game, which shows it. There always is one, at worst their own feet.
 */
public final class GroundAim {
    /** So far below the line of sight the ground is still meant. */
    private static final double DOWN = 16;

    /** This far in front of a wall it goes down. */
    private static final double OFF_WALL = 0.3;

    private GroundAim() {}

    public static Vec3 find(Entity viewer, Vec3 eye, Vec3 look, double range) {
        BlockHitResult seen = clip(viewer, eye, eye.add(look.scale(range)));
        boolean blocked = seen.getType() != HitResult.Type.MISS;
        if (blocked && seen.getDirection() == Direction.UP) {
            return seen.getLocation();
        }
        double far = eye.distanceTo(seen.getLocation()) - (blocked ? OFF_WALL : 0);
        // Over a chasm it is the edge on this side.
        for (double along = far; along > 0; along--) {
            Vec3 above = eye.add(look.scale(along));
            BlockHitResult ground = clip(viewer, above, above.subtract(0, DOWN, 0));
            if (ground.getType() != HitResult.Type.MISS) {
                return ground.getLocation();
            }
        }
        return viewer.position();
    }

    /**
     * The ground under or right above a place, or the place itself if there is none near.
     *
     * @param reach how far up and down it is looked for
     */
    public static Vec3 near(Entity viewer, Vec3 place, double reach) {
        BlockHitResult ground = clip(viewer, place.add(0, reach, 0), place.subtract(0, reach, 0));
        // Inside a block there is no top to be found.
        return ground.getType() == HitResult.Type.MISS || ground.isInside()
                ? place
                : ground.getLocation();
    }

    private static BlockHitResult clip(Entity viewer, Vec3 from, Vec3 to) {
        return viewer.level()
                .clip(
                        new ClipContext(
                                from,
                                to,
                                ClipContext.Block.COLLIDER,
                                ClipContext.Fluid.NONE,
                                viewer));
    }
}
