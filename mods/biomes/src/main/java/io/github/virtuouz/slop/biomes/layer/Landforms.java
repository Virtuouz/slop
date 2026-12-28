package io.github.virtuouz.slop.biomes.layer;

import io.github.virtuouz.slop.biomes.data.Shape;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.util.Mth;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.synth.ImprovedNoise;
import org.jetbrains.annotations.Nullable;

/**
 * Moves the land of rare biomes into the {@link Shape} of their file. There is one in each of their
 * places, and it lies wholly in their land. As a density function it is what to add to the game's
 * depth.
 */
public final class Landforms implements DensityFunction.SimpleFunction {
    private static final double WANDER = 15;

    /** Below the floor the game's caves, water and ores begin again. */
    private static final int SOLID = 8;

    private static final int FADE = 20;

    /** Up to how far from the surface. */
    private static final int BUMPS = 24;

    private static final double STEEPER = 1.5;

    /** Water flows this far on level ground, and a lake is as large. */
    private static final int SPRING_REACH = 16;

    private static final int COLUMNS = 256;
    private static final int CELLS = 64;
    private static final int CELL_BITS = 5;

    private record Near(Site site, Holder<Biome> biome) {}

    private record Cell(int x, int z, List<Near> near) {}

    /**
     * @param shift blocks up or down
     * @param target about where the surface ends up
     * @param firm how much of the game's bumps goes, from 0 to 1
     */
    private record Column(
            int x,
            int z,
            double shift,
            double target,
            double firm,
            @Nullable Holder<Biome> biome) {}

    private final Layer layer;
    private final ImprovedNoise noise;
    // Threads may do the same twice. Records are whole wherever a thread sees them.
    private final Cell[] cells = new Cell[CELLS * CELLS];
    private final Column[] columns = new Column[COLUMNS * COLUMNS];

    Landforms(Layer layer, long seed) {
        this.layer = layer;
        noise = new ImprovedNoise(new LegacyRandomSource(Hash.of(seed, 77)));
    }

    /** All that reach within some blocks of a point. */
    public List<Site> near(double x, double z, double within) {
        return find(x, z, within).stream().map(Near::site).toList();
    }

    public boolean isNear(double x, double z, double within) {
        Cell cell = cell(Mth.floor(x) >> CELL_BITS + 2, Mth.floor(z) >> CELL_BITS + 2);
        for (Near one : cell.near) {
            if (Math.hypot(one.site.x() - x, one.site.z() - z) < one.site.reach() + within) {
                return true;
            }
        }
        return false;
    }

    private List<Near> find(double x, double z, double within) {
        List<Near> found = new ArrayList<>();
        for (int rare = 0; rare < layer.placed.size(); rare++) {
            Placed one = layer.placed.get(rare);
            if (!one.shaped()) {
                continue;
            }
            Shape shape = one.shape();
            double far =
                    layer.areas.across(one.spot().size()) * 1.5
                            + shape.radius() * shape.stretch()
                            + Site.MARGIN
                            + within;
            int steps = (int) Math.ceil(2 * far / one.every());
            for (int i = 0; i <= steps; i++) {
                for (int j = 0; j <= steps; j++) {
                    Site site =
                            layer.square(
                                            rare,
                                            x - far + 2 * far * i / steps,
                                            z - far + 2 * far * j / steps)
                                    .site();
                    if (site != null
                            && Math.hypot(site.x() - x, site.z() - z) < site.reach() + within
                            && found.stream().noneMatch(other -> other.site.equals(site))) {
                        found.add(new Near(site, one.biome()));
                    }
                }
            }
        }
        return List.copyOf(found);
    }

    /** With all that matter within 64 blocks around it. */
    private Cell cell(int x, int z) {
        int slot = (x & CELLS - 1) * CELLS + (z & CELLS - 1);
        Cell cell = cells[slot];
        if (cell == null || cell.x != x || cell.z != z) {
            cell = new Cell(x, z, find(x * 128 + 64, z * 128 + 64, 91 + 64));
            cells[slot] = cell;
        }
        return cell;
    }

    private Column column(int x, int z) {
        int slot = (x & COLUMNS - 1) * COLUMNS + (z & COLUMNS - 1);
        Column column = columns[slot];
        if (column == null || column.x != x || column.z != z) {
            column = make(x, z);
            columns[slot] = column;
        }
        return column;
    }

    private Column make(int quartX, int quartZ) {
        int x = QuartPos.toBlock(quartX);
        int z = QuartPos.toBlock(quartZ);
        for (Near one : cell(quartX >> CELL_BITS, quartZ >> CELL_BITS).near) {
            Site site = one.site;
            if (Math.hypot(x - site.x(), z - site.z()) > site.reach()) {
                continue;
            }
            double radius = site.shape().radius();
            double wander =
                    Math.min(WANDER / site.shape().stretch(), radius * site.scale() * 0.12)
                            / site.scale();
            double at =
                    site.across(x, z)
                            + wander
                                    * (0.72 * noise.noise(x / 70.0, 0, z / 70.0)
                                            + 0.28 * noise.noise(x / 24.0, 9.5, z / 24.0));
            if (at >= radius) {
                continue;
            }
            double ground = layer.ground(x, z);
            // Level inside, with the game's hills only toward the rim.
            double flat = Mth.smoothstep(Mth.clamp(2 * (1 - at / radius), 0, 1));
            double target =
                    Mth.lerp(flat, ground, site.level() + 2 * noise.noise(x / 30.0, 20.5, z / 30.0))
                            + site.shape().height(at);
            return new Column(quartX, quartZ, target - ground, target, flat, one.biome);
        }
        return new Column(quartX, quartZ, 0, 0, 0, null);
    }

    /** How far the land there is moved, between the columns that the game works out. */
    public double shift(int blockX, int blockZ) {
        int x = QuartPos.fromBlock(blockX);
        int z = QuartPos.fromBlock(blockZ);
        return Mth.lerp2(
                (blockX & 3) / 4.0,
                (blockZ & 3) / 4.0,
                column(x, z).shift,
                column(x + 1, z).shift,
                column(x, z + 1).shift,
                column(x + 1, z + 1).shift);
    }

    public boolean inside(int blockX, int blockZ) {
        return column(QuartPos.fromBlock(blockX), QuartPos.fromBlock(blockZ)).biome != null;
    }

    /** Whether the sea level doesn't count there. */
    public boolean dry(int blockX, int blockY, int blockZ) {
        Column column = column(QuartPos.fromBlock(blockX), QuartPos.fromBlock(blockZ));
        return column.biome != null && blockY >= bottom(column);
    }

    /** Whether a spring there would run into a landform or already be in it. */
    public boolean runsInto(int blockX, int blockY, int blockZ) {
        if (!isNear(blockX, blockZ, SPRING_REACH)) {
            return false;
        }
        for (int i = -1; i <= 1; i++) {
            for (int j = -1; j <= 1; j++) {
                if (dry(blockX + i * SPRING_REACH, blockY, blockZ + j * SPRING_REACH)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Whether water there would be in the ground and not above it. */
    public boolean underground(int blockX, int blockY, int blockZ) {
        return blockY < column(QuartPos.fromBlock(blockX), QuartPos.fromBlock(blockZ)).target - 1;
    }

    /** Down to here the land is made anew. */
    private static double bottom(Column column) {
        return Math.min(column.target, column.target - column.shift) - SOLID;
    }

    /** The game has caves at the height of a low floor, with biomes of their own. */
    Holder<Biome> at(int x, int y, int z, Holder<Biome> usual) {
        if (cell(x >> CELL_BITS, z >> CELL_BITS).near.isEmpty()) {
            return usual;
        }
        Column column = column(x, z);
        return column.biome != null && QuartPos.toBlock(y) >= bottom(column) - 4
                ? column.biome
                : usual;
    }

    @Override
    public double compute(FunctionContext context) {
        Column column =
                column(QuartPos.fromBlock(context.blockX()), QuartPos.fromBlock(context.blockZ()));
        if (column.biome == null) {
            return 0;
        }
        // Raised land has to get firmer all the way down, so its shift ends more slowly.
        double fade = Math.max(FADE, 1.5 * column.shift);
        // Steeper around the surface, so the noise that the game adds moves it less.
        double steeper =
                STEEPER * column.firm * Mth.clamp(column.target - context.blockY(), -BUMPS, BUMPS);
        return (column.shift + steeper)
                * Mth.clamp((context.blockY() - bottom(column) + fade) / fade, 0, 1)
                / 128;
    }

    @Override
    public double minValue() {
        return -2;
    }

    @Override
    public double maxValue() {
        return 2;
    }

    @Override
    public KeyDispatchDataCodec<? extends DensityFunction> codec() {
        throw new UnsupportedOperationException("only for making chunks");
    }
}
