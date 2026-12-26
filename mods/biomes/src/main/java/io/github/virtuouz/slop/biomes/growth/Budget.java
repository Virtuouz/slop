package io.github.virtuouz.slop.biomes.growth;

import io.github.virtuouz.slop.biomes.growth.shape.Cells;
import io.github.virtuouz.slop.biomes.growth.shape.Dice;
import io.github.virtuouz.slop.biomes.growth.shape.Land;
import io.github.virtuouz.slop.biomes.growth.shape.Shapes;
import java.util.Comparator;
import java.util.List;

/**
 * How many blocks the things of a biome put into a chunk. The time they take grows with it, and
 * unlike the time it is the same on every computer.
 */
public final class Budget {
    /**
     * More than this and new land comes noticeably slower. See the README for what was measured.
     */
    public static final int MOST = 2500;

    private static final int SAMPLES = 12;

    /** Without hills and with nothing above. */
    private static final Land FLAT =
            new Land() {
                @Override
                public int at(int x, int z) {
                    return -1;
                }

                @Override
                public int above() {
                    return 200;
                }
            };

    private Budget() {}

    /** On average, if all the land suits them. */
    public static int inChunk(List<Kind> kinds) {
        return (int) kinds.stream().mapToDouble(Budget::inChunk).sum();
    }

    /** The id of the thing that has the most of them. */
    public static String most(List<Kind> kinds) {
        return kinds.stream().max(Comparator.comparing(Budget::inChunk)).map(Kind::id).orElse("");
    }

    private static double inChunk(Kind kind) {
        long blocks = 0;
        for (int i = 0; i < SAMPLES; i++) {
            Cells cells = Shapes.make(kind.thing(), Dice.mix(kind.salt(), i, 0), FLAT);
            blocks += cells == null ? 0 : cells.size();
        }
        return kind.stand().inChunk() * blocks / SAMPLES;
    }
}
