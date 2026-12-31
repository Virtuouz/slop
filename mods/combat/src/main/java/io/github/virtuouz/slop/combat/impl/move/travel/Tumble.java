package io.github.virtuouz.slop.combat.impl.move.travel;

import io.github.virtuouz.slop.combat.impl.Steps;
import io.github.virtuouz.slop.combat.impl.move.Profile.Posture;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** The attack is over. Only the velocity and gravity survive it. */
public final class Tumble {
    public record Release(Vec3 feet, Vec3 velocity, double gravity) {}

    private static final double FRICTION = .78;
    private static final double REST = .025;
    public static final int RISE = 10;
    private final double gravity;
    private Vec3 velocity;
    private int grounded = -1;

    Tumble(Release release, Player player) {
        gravity = release.gravity;
        velocity = release.velocity;
        // The predicting player can already be further along the same arc.
        Vec3 level = velocity.multiply(1, 0, 1);
        if (level.lengthSqr() > 1e-8) {
            double ahead = player.position().subtract(release.feet).dot(level) / level.lengthSqr();
            velocity = velocity.add(0, -gravity * Math.max(0, ahead), 0);
        }
    }

    public static int slide(double speed) {
        return speed <= REST ? 0 : (int) Math.ceil(Math.log(REST / speed) / Math.log(FRICTION));
    }

    Posture posture() {
        if (grounded < 0) return Posture.AIRBORNE;
        return grounded < RISE / 2 ? Posture.PRONE : Posture.KNEELING;
    }

    /** Return control after the slide and get-up. */
    boolean advance(Player player) {
        if (!Steps.may(player)) return false;
        Vec3 from = player.position();
        Vec3 move = velocity.add(0, -gravity / 2, 0);
        if (grounded >= 0) {
            move = velocity.add(0, Stride.STANDING, 0);
        } else if (move.y < 0) {
            // Only spend the fraction of the last tick before contact in flight.
            double dy =
                    Entity.collideBoundingBox(
                                    player,
                                    new Vec3(0, move.y - 1e-6, 0),
                                    player.getBoundingBox(),
                                    player.level(),
                                    List.of())
                            .y;
            if (dy > move.y - 1e-6) {
                double part =
                        (velocity.y + Math.sqrt(velocity.y * velocity.y - 2 * gravity * dy))
                                / gravity;
                move = new Vec3(move.x * part, dy - 1e-6, move.z * part);
            }
        }
        player.move(MoverType.SELF, move);
        Vec3 actual = player.position().subtract(from);
        if (player.horizontalCollision) velocity = new Vec3(actual.x, velocity.y, actual.z);
        if (player.onGround()) {
            velocity = velocity.multiply(1, 0, 1);
            if (grounded < 0) grounded = 0;
            else velocity = velocity.scale(FRICTION);
            if (velocity.horizontalDistance() <= REST) {
                velocity = Vec3.ZERO;
                grounded++;
            }
        } else {
            grounded = -1;
            velocity = velocity.add(0, -gravity, 0);
            if (player.verticalCollision) velocity = velocity.multiply(1, 0, 1);
        }
        player.setDeltaMovement(Vec3.ZERO);
        if (player instanceof ServerPlayer server)
            server.doCheckFallDamage(actual.x, actual.y, actual.z, player.onGround());
        return grounded < RISE;
    }
}
