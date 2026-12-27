package io.github.virtuouz.slop.bosses.shatter;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.feature.SpikeFeature;

/**
 * One of the End's obsidian towers. It falls as a whole, a moment after the ground around it.
 *
 * @param height the lowest block above the obsidian, where its cage and its crystal stand
 */
public record Tower(int x, int z, int radius, int height) {
    // As the game builds them.
    private static final int CAGE = 2;
    private static final int CAGE_HEIGHT = 4;

    public boolean has(int bx, int by, int bz) {
        int dx = bx - x;
        int dz = bz - z;
        return dx * dx + dz * dz <= radius * radius + 1 && by < height + CAGE_HEIGHT
                || by >= height
                        && by < height + CAGE_HEIGHT
                        && Math.abs(dx) <= CAGE
                        && Math.abs(dz) <= CAGE;
    }

    /** How far to each side it has blocks. */
    public int reach() {
        return Math.max(radius, CAGE);
    }

    public int top() {
        return height + CAGE_HEIGHT - 1;
    }

    /** The towers that lie in a part with all they have. */
    static List<Tower> in(ServerLevel level, BreakShape shape) {
        if (level.dimension() != Level.END) {
            return List.of();
        }
        List<Tower> found = new ArrayList<>();
        for (SpikeFeature.EndSpike spike : SpikeFeature.getSpikesForLevel(level)) {
            Tower tower =
                    new Tower(
                            spike.getCenterX(),
                            spike.getCenterZ(),
                            spike.getRadius(),
                            spike.getHeight());
            if (tower.whole(shape)) {
                found.add(tower);
            }
        }
        return found;
    }

    private boolean whole(BreakShape shape) {
        for (int bx = x - reach(); bx <= x + reach(); bx++) {
            for (int bz = z - reach(); bz <= z + reach(); bz++) {
                if (shape.column(bx, bz) != BreakShape.Column.INSIDE) {
                    return false;
                }
            }
        }
        return top() <= shape.maxY();
    }
}
