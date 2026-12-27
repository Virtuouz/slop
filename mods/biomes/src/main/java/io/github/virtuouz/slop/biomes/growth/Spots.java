package io.github.virtuouz.slop.biomes.growth;

import io.github.virtuouz.slop.biomes.data.Stand;
import io.github.virtuouz.slop.biomes.growth.shape.Dice;
import io.github.virtuouz.slop.biomes.growth.shape.Noise;
import java.util.function.Consumer;

/**
 * The places where things of one kind could stand in one biome. They lie on a grid, each moved by
 * chance, and follow from the seed alone, so every chunk finds the same ones, also beyond its edge.
 */
final class Spots {
    /** How far from its place on the grid a spot can be, as a share of the way to the next. */
    private static final double MOVED = 0.8;

    /** Two of the same are never nearer than this share of what they are apart. */
    private static final double CLOSEST = 0.55;

    /**
     * @param x in blocks of the world
     * @param chance the smaller, the sooner it gives way at the edge of a land. From 0 to 1.
     * @param weight of two that are too near, the one with more stays
     */
    record Spot(Kind kind, int x, int z, long seed, double chance, double weight) {
        double far(Spot other) {
            return Math.hypot((double) x - other.x, (double) z - other.z);
        }
    }

    private final Kind kind;
    private final long seed;
    private final Noise groves;
    private final double alongX;
    private final double alongZ;
    private final boolean rows;

    Spots(Kind kind, long level, long biome) {
        this.kind = kind;
        seed = Dice.mix(level, biome, kind.salt());
        groves = new Noise(Dice.mix(seed));
        Stand stand = kind.stand();
        rows = stand.rows().isPresent();
        double between = stand.rows().map(Stand.Rows::between).orElse(stand.apart());
        // Which way the rows run is the same in the whole world.
        boolean turned = rows && (level & 1) == 0;
        alongX = turned ? between : stand.apart();
        alongZ = turned ? stand.apart() : between;
    }

    Kind kind() {
        return kind;
    }

    /** All spots in this area, both ends included. */
    void each(int minX, int minZ, int maxX, int maxZ, Consumer<Spot> found) {
        if (kind.stand().share() == 0) {
            return;
        }
        for (long i = (long) Math.floor(minX / alongX) - 1; i <= Math.floor(maxX / alongX); i++) {
            for (long k = (long) Math.floor(minZ / alongZ) - 1;
                    k <= Math.floor(maxZ / alongZ);
                    k++) {
                Spot spot = at(i, k);
                if (spot != null
                        && spot.x >= minX
                        && spot.x <= maxX
                        && spot.z >= minZ
                        && spot.z <= maxZ
                        && (rows || !crowded(i, k, spot))) {
                    found.accept(spot);
                }
            }
        }
    }

    /** Null if there is none in this field of the grid. */
    private Spot at(long i, long k) {
        Dice dice = new Dice(Dice.mix(seed, i, k));
        double chance = dice.next();
        double moved = rows ? 0 : MOVED;
        double x = (i + 0.5 + (dice.next() - 0.5) * moved) * alongX;
        double z = (k + 0.5 + (dice.next() - 0.5) * moved) * alongZ;
        int blockX = (int) Math.floor(x);
        int blockZ = (int) Math.floor(z);
        if (kind.large()) {
            // The trunk stands in one chunk, whose land all chunks around it can see.
            blockX = inside(blockX);
            blockZ = inside(blockZ);
        }
        if (chance >= kind.stand().share() || !inGrove(blockX, blockZ)) {
            return null;
        }
        return new Spot(
                kind, blockX, blockZ, dice.seed(), chance / kind.stand().share(), dice.next());
    }

    private static int inside(int block) {
        int chunk = block & ~15;
        return Math.clamp(block, chunk + Grower.CORE, chunk + 15 - Grower.CORE);
    }

    private boolean inGrove(int x, int z) {
        return kind.stand()
                .groves()
                .map(grove ->
                        grove.share() == 1
                                || groves.at(x / grove.size(), z / grove.size()) < grove.share())
                .orElse(true);
    }

    /** Whether a neighbor on the grid that stays is too near. */
    private boolean crowded(long i, long k, Spot spot) {
        double closest = kind.stand().apart() * CLOSEST;
        for (int di = -1; di <= 1; di++) {
            for (int dk = -1; dk <= 1; dk++) {
                Spot other = di == 0 && dk == 0 ? null : at(i + di, k + dk);
                if (other != null && other.weight > spot.weight && other.far(spot) < closest) {
                    return true;
                }
            }
        }
        return false;
    }
}
