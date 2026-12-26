package io.github.virtuouz.slop.bosses.beam;

import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.BossPart;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Where a beam comes from. It is asked every tick; null ends the beam, as when its boss is gone.
 *
 * <p>The server doesn't know where a model's bones are. A beam that should come from a face or a
 * hand follows the boss's hitbox of that name, which its fight moves with the animation.
 */
@FunctionalInterface
public interface BeamSource {
    @Nullable
    Vec3 start();

    /**
     * Toward the light, a length of 1, for a beam that comes out of the sky: from so far away that
     * it falls the same way everywhere, as sunlight does. {@link #start} is then only asked whether
     * the beam goes on.
     */
    default Optional<Vec3> sky() {
        return Optional.empty();
    }

    /**
     * Out of the sky, from the direction in which a break of it is seen.
     *
     * @param yaw as an entity's: 0 is south, 180 north
     * @param elevation degrees above the horizon, more than 0
     */
    static BeamSource sky(float yaw, float elevation) {
        Vec3 toward = Vec3.directionFromRotation(-elevation, yaw);
        return new BeamSource() {
            @Override
            public Vec3 start() {
                return toward;
            }

            @Override
            public Optional<Vec3> sky() {
                return Optional.of(toward);
            }
        };
    }

    static BeamSource at(Vec3 point) {
        return () -> point;
    }

    static BeamSource given(Supplier<@Nullable Vec3> place) {
        return place::get;
    }

    /**
     * The middle of a boss's hitbox, or with an empty name its feet, moved by so much to its right,
     * up and ahead as it faces.
     */
    static BeamSource of(Boss boss, String part, Vec3 offset) {
        return () -> {
            if (!boss.isAlive() || boss.isRemoved()) {
                return null;
            }
            BossPart box = part.isEmpty() ? null : boss.part(part);
            Vec3 at =
                    box == null ? boss.position() : box.position().add(0, box.getBbHeight() / 2, 0);
            double turn = Math.toRadians(boss.yBodyRot);
            Vec3 ahead = new Vec3(-Math.sin(turn), 0, Math.cos(turn));
            Vec3 right = new Vec3(-ahead.z, 0, ahead.x);
            return at.add(right.scale(offset.x)).add(0, offset.y, 0).add(ahead.scale(offset.z));
        };
    }
}
