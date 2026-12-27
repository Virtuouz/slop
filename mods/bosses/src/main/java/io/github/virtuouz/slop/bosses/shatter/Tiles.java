package io.github.virtuouz.slop.bosses.shatter;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

/**
 * A part cut into squares of 4 by 4 columns, in the order in which a wave reaches them. Towers are
 * apart from the ground they stand on.
 */
final class Tiles {
    static final int SIZE = 4;

    // The ground on all sides of a tower has its turn before it, by the middles of its squares.
    private static final int AROUND = SIZE + 2;
    // From here up a tower grows back slowly. What is below hardly shows.
    private static final int TOWER_FOOT = 48;
    // How many blocks the wave runs while a tower grows by one.
    private static final double TOWER_GROWS = 1.2;

    /**
     * @param minY and maxY: only this much of its columns
     * @param tower one that stands on it, or null
     * @param falls whether it is what this square has of the tower, instead of everything else
     */
    record Tile(
            int x, int z, double away, int minY, int maxY, @Nullable Tower tower, boolean falls) {
        ChunkPos chunk() {
            return new ChunkPos(x >> 4, z >> 4);
        }

        AABB box() {
            return new AABB(x, minY, z, x + SIZE, maxY + 1, z + SIZE);
        }

        boolean has(int bx, int by, int bz) {
            return tower == null || tower.has(bx, by, bz) == falls;
        }
    }

    private Tiles() {}

    /** Outward from a blow. Each tower goes at once, when the wave has passed it. */
    static List<Tile> breaking(Blow blow, BreakShape shape, List<ChunkPos> in, List<Tower> towers) {
        List<Tile> tiles = ground(blow, shape, in, towers);
        for (Tower tower : towers) {
            double passed = blow.away(tower.x() + 0.5, tower.z() + 0.5) + tower.reach() + AROUND;
            add(tiles, shape, tower, passed, shape.minY(), shape.maxY());
        }
        return sorted(tiles);
    }

    /** Outward from the middle. Each tower grows out of the ground once that is there. */
    static List<Tile> mending(BreakShape shape, List<ChunkPos> in, List<Tower> towers) {
        Blow middle = Blow.point(shape.center());
        List<Tile> tiles = ground(middle, shape, in, towers);
        for (Tower tower : towers) {
            double there = middle.away(tower.x() + 0.5, tower.z() + 0.5) + tower.reach() + AROUND;
            int from = shape.minY();
            int to = Math.min(TOWER_FOOT, shape.maxY());
            while (from <= shape.maxY()) {
                add(tiles, shape, tower, there, from, to);
                from = to + 1;
                // Nothing of it is above its top, only what somebody may have built there.
                to = from > tower.top() ? shape.maxY() : Math.min(from + 1, shape.maxY());
                there += 2 * TOWER_GROWS;
            }
        }
        return sorted(tiles);
    }

    private static void add(
            List<Tile> to, BreakShape shape, Tower tower, double away, int minY, int maxY) {
        if (minY > maxY) {
            return;
        }
        int reach = tower.reach();
        for (int x = tower.x() - reach & -SIZE; x <= tower.x() + reach; x += SIZE) {
            for (int z = tower.z() - reach & -SIZE; z <= tower.z() + reach; z += SIZE) {
                if (touches(shape, x, z)) {
                    to.add(new Tile(x, z, away, minY, maxY, tower, true));
                }
            }
        }
    }

    private static List<Tile> ground(
            Blow blow, BreakShape shape, List<ChunkPos> chunks, List<Tower> towers) {
        List<Tile> tiles = new ArrayList<>();
        for (ChunkPos chunk : chunks) {
            for (int x = chunk.getMinBlockX(); x <= chunk.getMaxBlockX(); x += SIZE) {
                for (int z = chunk.getMinBlockZ(); z <= chunk.getMaxBlockZ(); z += SIZE) {
                    if (touches(shape, x, z)) {
                        tiles.add(
                                new Tile(
                                        x,
                                        z,
                                        blow.away(x + 2, z + 2),
                                        shape.minY(),
                                        shape.maxY(),
                                        standing(towers, x, z),
                                        false));
                    }
                }
            }
        }
        return tiles;
    }

    /** The tower on a square. They are too far apart for two. */
    @Nullable
    private static Tower standing(List<Tower> towers, int x, int z) {
        for (Tower tower : towers) {
            int reach = tower.reach();
            if (x + SIZE > tower.x() - reach
                    && x <= tower.x() + reach
                    && z + SIZE > tower.z() - reach
                    && z <= tower.z() + reach) {
                return tower;
            }
        }
        return null;
    }

    private static List<Tile> sorted(List<Tile> tiles) {
        tiles.sort(
                Comparator.comparingDouble(Tile::away)
                        .thenComparingInt(Tile::minY)
                        .thenComparingInt(Tile::x)
                        .thenComparingInt(Tile::z));
        return tiles;
    }

    private static boolean touches(BreakShape shape, int x, int z) {
        for (int i = 0; i < SIZE * SIZE; i++) {
            if (shape.column(x + i % SIZE, z + i / SIZE) != BreakShape.Column.OUTSIDE) {
                return true;
            }
        }
        return false;
    }
}
