package io.github.virtuouz.slop.bosses.wound;

import java.util.Collection;
import java.util.function.UnaryOperator;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Where a ring may lie beside those that are there already. Between any two of them there is always
 * ground to stand on, so whoever leaves a ring by the shortest way is safe there.
 */
public final class WoundSpots {
    private static final int WAYS = 16;

    /** A ring that is there, or its fist still is. */
    public record Taken(Vec3 at, double radius) {}

    private WoundSpots() {}

    /**
     * The place nearest to the wished one that is far enough from all others.
     *
     * @param gap of free ground between two rings
     * @param farthest how far from the wish it may be
     * @param ground puts a place on the ground, or gives null where there is none
     * @return null if there is no room
     */
    @Nullable
    public static Vec3 find(
            Vec3 wish,
            double radius,
            Collection<Taken> taken,
            double gap,
            double farthest,
            UnaryOperator<Vec3> ground) {
        for (double out = 0; out <= farthest; out++) {
            int ways = out == 0 ? 1 : WAYS;
            for (int i = 0; i < ways; i++) {
                double angle = Math.PI * 2 * i / WAYS;
                Vec3 at = wish.add(Math.cos(angle) * out, 0, Math.sin(angle) * out);
                if (!isFree(at, radius, taken, gap)) {
                    continue;
                }
                Vec3 place = ground.apply(at);
                if (place != null) {
                    return place;
                }
            }
        }
        return null;
    }

    static boolean isFree(Vec3 at, double radius, Collection<Taken> taken, double gap) {
        for (Taken other : taken) {
            double least = radius + other.radius + gap;
            double x = at.x - other.at.x;
            double z = at.z - other.at.z;
            if (x * x + z * z < least * least) {
                return false;
            }
        }
        return true;
    }
}
