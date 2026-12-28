package io.github.virtuouz.slop.biomes.layer;

import io.github.virtuouz.slop.biomes.SlopBiomes;
import io.github.virtuouz.slop.biomes.data.Shape.Basin;
import io.github.virtuouz.slop.biomes.world.OwnBiome;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.util.Mth;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.synth.ImprovedNoise;
import org.jetbrains.annotations.Nullable;

/** Trial: one basin in the middle of each piece of a rare land, where a whole one fits. */
public final class Basins implements DensityFunction.SimpleFunction {
    /** Kept free between a basin and other land. The rim wanders by up to 14 blocks. */
    private static final int MARGIN = 32;

    private static final int STEP = 32;
    private static final int WIDTH = 256;
    private static final int CELLS = 64;

    public record Site(
            int rare, double x, double z, Basin basin, double level, double floorY, double room) {
        double reach() {
            return basin.radius() + 16;
        }
    }

    private record Key(int rare, int x, int z) {}

    private record Cell(int x, int z, List<Site> sites) {}

    private record Column(int x, int z, double shift, double target) {}

    private final Layer layer;
    private final DensityFunction depth;
    private final ImprovedNoise noise;
    private final Map<Key, Optional<Site>> sites = new ConcurrentHashMap<>();
    // Whole or missing, as the fields of records are final.
    private final Cell[] cells = new Cell[CELLS * CELLS];
    private final Column[] columns = new Column[WIDTH * WIDTH];

    Basins(Layer layer, DensityFunction depth) {
        this.layer = layer;
        this.depth = depth;
        noise = new ImprovedNoise(new LegacyRandomSource(Hash.of(layer.placed.get(0).seed(), 77)));
    }

    private static @Nullable Basin basin(Placed one) {
        return OwnBiome.of(one.biome().value()).orElseThrow().shape().basin().orElse(null);
    }

    /** All that reach within some blocks of a point. */
    public List<Site> near(double x, double z, double reach) {
        List<Site> found = new ArrayList<>();
        for (int rare = 0; rare < layer.placed.size(); rare++) {
            Placed one = layer.placed.get(rare);
            Basin basin = one.rare() ? basin(one) : null;
            if (basin == null) {
                continue;
            }
            double far = layer.areas.across(one.spot().size()) + basin.radius() + reach;
            for (int i = 0; i < 4; i++) {
                double atX = x + ((i & 1) == 0 ? -far : far);
                double atZ = z + ((i & 2) == 0 ? -far : far);
                Site site = site(rare, atX, atZ);
                if (site != null
                        && !found.contains(site)
                        && Math.hypot(site.x - x, site.z - z) < site.reach() + reach) {
                    found.add(site);
                }
            }
        }
        return found;
    }

    /** That of the square of the rare biome's grid with this point, wherever in it. */
    public @Nullable Site site(int rare, double x, double z) {
        Layer.Square square = layer.square(rare, x, z);
        Basin basin = basin(layer.placed.get(rare));
        return basin == null || !square.found()
                ? null
                : sites.computeIfAbsent(
                                new Key(rare, square.x(), square.z()),
                                key -> Optional.ofNullable(find(rare, basin, square)))
                        .orElse(null);
    }

    /** All in the squares around the middle of the world. */
    public List<Site> all(int within) {
        List<Site> found = new ArrayList<>();
        for (int rare = 0; rare < layer.placed.size(); rare++) {
            Placed one = layer.placed.get(rare);
            if (!one.rare() || basin(one) == null) {
                continue;
            }
            for (double x = -within; x <= within; x += one.every()) {
                for (double z = -within; z <= within; z += one.every()) {
                    Site site = site(rare, x, z);
                    if (site != null) {
                        found.add(site);
                    }
                }
            }
        }
        return found;
    }

    private boolean ours(int rare, double x, double z) {
        int atX = QuartPos.fromBlock(Mth.floor(x));
        int atZ = QuartPos.fromBlock(Mth.floor(z));
        Holder<Biome> game = layer.usual(atX, layer.top(), atZ);
        return layer.onTheMap(atX, layer.top(), atZ, game) == layer.placed.get(rare).biome();
    }

    private double ground(double x, double z) {
        return 64
                + 128
                        * depth.compute(
                                new DensityFunction.SinglePointContext(
                                        Mth.floor(x), 64, Mth.floor(z)));
    }

    private @Nullable Site find(int rare, Basin basin, Layer.Square square) {
        long start = System.nanoTime();
        double across = layer.areas.across(layer.placed.get(rare).spot().size());
        int half = (int) Math.ceil(across * 0.75 / STEP);
        int side = 2 * half + 1;
        boolean[] ours = new boolean[side * side];
        int land = 0;
        for (int i = 0; i < side; i++) {
            for (int j = 0; j < side; j++) {
                ours[i * side + j] =
                        ours(
                                rare,
                                square.blockX() + (i - half) * STEP,
                                square.blockZ() + (j - half) * STEP);
                land += ours[i * side + j] ? 1 : 0;
            }
        }
        double best = 0;
        int bestI = 0;
        int bestJ = 0;
        for (int i = 0; i < side; i++) {
            for (int j = 0; j < side; j++) {
                double room = room(ours, side, i, j) * STEP;
                if (room > best) {
                    best = room;
                    bestI = i;
                    bestJ = j;
                }
            }
        }
        double x = square.blockX() + (bestI - half) * STEP;
        double z = square.blockZ() + (bestJ - half) * STEP;
        double needed = basin.radius() + MARGIN;
        double sum = 0;
        for (int i = 0; i < 16; i++) {
            double angle = i * Math.PI / 8;
            sum +=
                    ground(
                            x + basin.radius() * Math.cos(angle),
                            z + basin.radius() * Math.sin(angle));
        }
        double level = sum / 16;
        boolean whole = best >= needed - STEP / 2.0;
        double lowest = level;
        for (int i = -(int) needed; whole && i <= needed; i += 12) {
            for (int j = -(int) needed; j <= needed; j += 12) {
                if (i * i + j * j < needed * needed) {
                    lowest = Math.min(lowest, ground(x + i, z + j));
                    if (!ours(rare, x + i, z + j)) {
                        whole = false;
                        break;
                    }
                }
            }
        }
        SlopBiomes.LOGGER.info(
                "Basin site at {} {}: land {} blocks^2, room {}, ground {} lowest {}, {} in {} ms",
                Math.round(x),
                Math.round(z),
                land * STEP * STEP,
                Math.round(best),
                Math.round(level),
                Math.round(lowest),
                whole ? "whole" : "does not fit",
                (System.nanoTime() - start) / 1e6);
        return whole ? new Site(rare, x, z, basin, level, level - basin.depth(), best) : null;
    }

    private static double room(boolean[] ours, int side, int i, int j) {
        if (!ours[i * side + j]) {
            return 0;
        }
        int most = Math.min(Math.min(i, j), Math.min(side - 1 - i, side - 1 - j)) + 1;
        double nearest = most;
        for (int a = Math.max(0, i - most); a < Math.min(side, i + most); a++) {
            for (int b = Math.max(0, j - most); b < Math.min(side, j + most); b++) {
                if (!ours[a * side + b]) {
                    nearest = Math.min(nearest, Math.hypot(a - i, b - j));
                }
            }
        }
        return nearest;
    }

    private Column column(int x, int z) {
        int slot = (x & WIDTH - 1) * WIDTH + (z & WIDTH - 1);
        Column column = columns[slot];
        if (column == null || column.x != x || column.z != z) {
            column = make(x, z);
            columns[slot] = column;
        }
        return column;
    }

    private Cell cell(int x, int z) {
        int slot = (x & CELLS - 1) * CELLS + (z & CELLS - 1);
        Cell cell = cells[slot];
        if (cell == null || cell.x != x || cell.z != z) {
            cell = new Cell(x, z, near(x * 128 + 64, z * 128 + 64, 91));
            cells[slot] = cell;
        }
        return cell;
    }

    private Column make(int quartX, int quartZ) {
        double x = QuartPos.toBlock(quartX);
        double z = QuartPos.toBlock(quartZ);
        for (Site site : cell(quartX >> 5, quartZ >> 5).sites) {
            double away = Math.hypot(x - site.x, z - site.z);
            if (away > site.reach()) {
                continue;
            }
            away += 11 * noise.noise(x / 70, 0, z / 70) + 4 * noise.noise(x / 24, 9.5, z / 24);
            Basin basin = site.basin;
            double sunk = 1 - terraces((away - basin.floor()) / basin.slope(), basin.terraces());
            if (sunk <= 0) {
                continue;
            }
            double ground = ground(x, z);
            double floor = site.floorY + 2 * noise.noise(x / 30, 20.5, z / 30);
            double target = ground + sunk * (floor - ground);
            return new Column(quartX, quartZ, target - ground, target);
        }
        return new Column(quartX, quartZ, 0, 0);
    }

    /** From 0 to 1: a rise of one block per block, then a level step as wide. */
    private static double terraces(double way, int count) {
        if (way <= 0 || way >= 1) {
            return way <= 0 ? 0 : 1;
        }
        int step = (int) (way * count);
        return (step + Mth.clamp((way * count - step) * 2, 0, 1)) / count;
    }

    /** Zero outside of basins. */
    public double shift(int quartX, int quartZ) {
        return column(quartX, quartZ).shift;
    }

    public boolean inside(int blockX, int blockZ) {
        return shift(QuartPos.fromBlock(blockX), QuartPos.fromBlock(blockZ)) < -0.5;
    }

    Holder<Biome> at(int x, int y, int z, Holder<Biome> usual) {
        List<Site> near = cell(x >> 5, z >> 5).sites;
        if (near.isEmpty()) {
            return usual;
        }
        Column column = column(x, z);
        return column.shift < -4 && QuartPos.toBlock(y) >= column.target - 12
                ? layer.placed.get(near.get(0).rare).biome()
                : usual;
    }

    @Override
    public double compute(FunctionContext context) {
        Column column =
                column(
                        QuartPos.fromBlock(context.blockX()),
                        QuartPos.fromBlock(context.blockZ()));
        // What is far below the floor stays as it was, with its caves and ores.
        return column.shift == 0
                ? 0
                : column.shift
                        * Mth.clamp((context.blockY() - column.target + 28) / 20, 0, 1)
                        / 128;
    }

    @Override
    public double minValue() {
        return -1;
    }

    @Override
    public double maxValue() {
        return 1;
    }

    @Override
    public KeyDispatchDataCodec<? extends DensityFunction> codec() {
        throw new UnsupportedOperationException("only for making chunks");
    }
}
