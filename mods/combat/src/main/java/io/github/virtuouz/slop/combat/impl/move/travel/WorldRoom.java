package io.github.virtuouz.slop.combat.impl.move.travel;

import io.github.virtuouz.slop.combat.impl.move.Room;
import java.util.List;
import java.util.OptionalDouble;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The world around a body: blocks, fluids, and who stands where it would come down. */
public record WorldRoom(LivingEntity body, Crowd crowd) implements Room {
    private static final double EPSILON = 1.0E-4;

    /** So much room is left to whoever stands beside a landing. */
    private static final double BESIDE = 0.05;

    public WorldRoom(LivingEntity body) {
        this(body, Crowd.of(body));
    }

    private AABB box(Vec3 feet) {
        return body.getBoundingBox().move(feet.subtract(body.position())).deflate(EPSILON);
    }

    @Override
    public boolean fits(Vec3 feet) {
        // Touching the ground is no obstacle.
        return body.level().noBlockCollision(body, box(feet.add(0, 2 * EPSILON, 0)));
    }

    @Override
    public boolean dry(Vec3 feet) {
        AABB box = box(feet);
        // Also the block below: lava level with the floor stops a step.
        for (BlockPos at :
                BlockPos.betweenClosed(
                        BlockPos.containing(box.minX, box.minY - 0.5, box.minZ),
                        BlockPos.containing(box.maxX, box.minY + 0.05, box.maxZ))) {
            if (!body.level().getFluidState(at).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    /** Whether a body that comes down here would stand in somebody. */
    boolean taken(Vec3 feet) {
        Vec3 way = feet.subtract(body.position());
        // Whoever stands chest to chest already may still begin a leap, and come down again there.
        if (way.lengthSqr() < 0.01 && body.onGround()) {
            return false;
        }
        AABB there = box(feet).inflate(BESIDE, 0, BESIDE);
        return crowd.near(there, true).stream().anyMatch(there::intersects);
    }

    /** As {@link Room#ground}, but never in somebody. */
    @Override
    public OptionalDouble ground(Vec3 feet, double deep) {
        double down =
                -Entity.collideBoundingBox(
                                body,
                                new Vec3(0, -deep - 2 * EPSILON, 0),
                                box(feet.add(0, 2 * EPSILON, 0)),
                                body.level(),
                                List.of())
                        .y;
        if (down >= deep + 2 * EPSILON - 1.0E-7) {
            return OptionalDouble.empty();
        }
        double ground = feet.y - down;
        if (taken(new Vec3(feet.x, ground, feet.z))) {
            return OptionalDouble.empty();
        }
        BlockPos at = BlockPos.containing(feet.x, ground + 0.05, feet.z);
        return body.level().getFluidState(at).isEmpty()
                ? OptionalDouble.of(ground)
                : OptionalDouble.empty();
    }
}
