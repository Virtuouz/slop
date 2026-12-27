package io.github.virtuouz.slop.combat.impl.move.travel;

import io.github.virtuouz.slop.combat.impl.move.Room;
import java.util.List;
import java.util.OptionalDouble;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The world around a body, by blocks alone. Who else stands there isn't looked at yet. */
public record WorldRoom(LivingEntity body) implements Room {
    private static final double EPSILON = 1.0E-4;

    private AABB box(Vec3 feet) {
        return body.getBoundingBox().move(feet.subtract(body.position())).deflate(EPSILON);
    }

    @Override
    public boolean fits(Vec3 feet) {
        // Touching the ground is no obstacle.
        return body.level().noBlockCollision(body, box(feet.add(0, 2 * EPSILON, 0)));
    }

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
        BlockPos at = BlockPos.containing(feet.x, ground + 0.05, feet.z);
        return body.level().getFluidState(at).isEmpty()
                ? OptionalDouble.of(ground)
                : OptionalDouble.empty();
    }
}
