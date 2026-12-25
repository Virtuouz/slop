package io.github.virtuouz.slop.bosses.reset;

import java.util.List;
import java.util.Optional;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;

/**
 * The way a reset goes through its area, such as that of a beam: along the points, clearing what is
 * beside each place as it passes. Heights don't matter.
 *
 * @param path at least one point. With one, the reset spreads outward from it
 * @param blocksPerSecond how fast it moves along, or 0 for as fast as the time per tick allows
 * @param last blocks that stay until all of the way is done, such as those that shelter from the
 *     beam: whoever stands behind one may rely on it
 */
public record Sweep(List<Vec3> path, double blocksPerSecond, Optional<TagKey<Block>> last) {
    public Sweep(List<Vec3> path, double blocksPerSecond) {
        this(path, blocksPerSecond, Optional.empty());
    }

    public Sweep {
        path = List.copyOf(path);
        if (path.isEmpty() || blocksPerSecond < 0) {
            throw new IllegalArgumentException("a sweep needs a point and no negative speed");
        }
    }

    /** How far along the path a column lies, and how far from it. */
    double[] place(double x, double z) {
        Vec3 first = path.get(0);
        double nearest = Math.hypot(x - first.x, z - first.z);
        double along = path.size() == 1 ? nearest : 0;
        double before = 0;
        for (int i = 1; i < path.size(); i++) {
            Vec3 from = path.get(i - 1);
            double dx = path.get(i).x - from.x;
            double dz = path.get(i).z - from.z;
            double length = Math.hypot(dx, dz);
            double share =
                    length == 0
                            ? 0
                            : Math.clamp(
                                    ((x - from.x) * dx + (z - from.z) * dz) / (length * length),
                                    0,
                                    1);
            double away = Math.hypot(x - from.x - share * dx, z - from.z - share * dz);
            if (away < nearest) {
                nearest = away;
                along = before + share * length;
            }
            before += length;
        }
        return new double[] {along, nearest};
    }
}
