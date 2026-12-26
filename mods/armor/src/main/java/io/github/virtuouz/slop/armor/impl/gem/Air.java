package io.github.virtuouz.slop.armor.impl.gem;

import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Whether somebody hangs in the air, and what is beside them. For the server and the player's game.
 */
public final class Air {
    // As close as walking against a wall brings somebody.
    private static final double REACH = 0.06;

    private Air() {}

    /** In the air on their own: nothing carries them, neither ground nor water nor wings. */
    public static boolean free(Player player) {
        return !player.onGround() && unaided(player);
    }

    /** Neither swimming, climbing, riding nor flying. */
    public static boolean unaided(Player player) {
        return player.isAlive()
                && !player.isSpectator()
                && !player.isInWater()
                && !player.isInLava()
                && !player.onClimbable()
                && !player.isPassenger()
                && !player.isSleeping()
                && !player.isFallFlying()
                && !player.isAutoSpinAttack()
                && !player.getAbilities().flying;
    }

    /** The direction away from the walls beside this player, or null without one. */
    public static Vec3 awayFromWall(Player player) {
        // Not only with the feet: the lowest and highest bit of a player hold nobody.
        AABB box = player.getBoundingBox();
        AABB body =
                new AABB(box.minX, box.minY + 0.3, box.minZ, box.maxX, box.maxY - 0.2, box.maxZ);
        Vec3 away = Vec3.ZERO;
        boolean wall = false;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            Vec3 to = Vec3.atLowerCornerOf(side.getNormal());
            AABB beside = body.expandTowards(to.scale(REACH));
            if (player.level().getBlockCollisions(player, beside).iterator().hasNext()) {
                away = away.subtract(to);
                wall = true;
            }
        }
        // In a corner between two walls that face each other there is no way off but up.
        return wall ? away.normalize() : null;
    }
}
