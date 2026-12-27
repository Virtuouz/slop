package io.github.virtuouz.slop.biomes.growth;

import io.github.virtuouz.slop.biomes.growth.shape.Cells;
import io.github.virtuouz.slop.biomes.growth.shape.Dice;
import io.github.virtuouz.slop.biomes.growth.shape.Land;
import io.github.virtuouz.slop.biomes.growth.shape.Shapes;
import java.util.List;

/** Estimated blocks per chunk on flat land, and which thing contributes the most. */
public record Budget(int blocks, String most) {
    /** A warning for pack makers. The measurements in the README show no sharp cutoff. */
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

    public static Budget estimate(List<Kind> kinds) {
        double total = 0;
        double largest = 0;
        String most = "";
        for (Kind kind : kinds) {
            double blocks = inChunk(kind);
            total += blocks;
            if (blocks > largest) {
                largest = blocks;
                most = kind.id();
            }
        }
        return new Budget((int) total, most);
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
