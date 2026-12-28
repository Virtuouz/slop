package io.github.virtuouz.slop.biomes.layer;

import io.github.virtuouz.slop.biomes.data.Shape;
import io.github.virtuouz.slop.biomes.world.OwnBiome;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.util.Mth;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.DensityFunction;
import org.jetbrains.annotations.Nullable;

/** The Overworld depth gradient falls one unit in 128 blocks. */
final class Raise implements DensityFunction.SimpleFunction {
    static final int LOW = 64;
    static final int HIGH = 144;
    private static final int WIDTH = 256;

    // A corner affects blocks up to three away. Biome zoom may look another quart beyond them.
    // Keep even the diagonal (2, 2) out of the ramp.
    private static final int BUFFER = 3;
    private static final int FULL = BUFFER + 6;

    private record Column(int x, int z, @Nullable Holder<Biome> owner) {}

    private record Offset(int x, int z, double blocks) {}

    // Immutable entries. A race or eviction only repeats the calculation.
    private final Column[] columns = new Column[WIDTH * WIDTH];
    private final Offset[] offsets = new Offset[WIDTH * WIDTH];
    private final Layer layer;

    Raise(Layer layer) {
        this.layer = layer;
    }

    private static int slot(int x, int z) {
        return (x & WIDTH - 1) * WIDTH + (z & WIDTH - 1);
    }

    private @Nullable Holder<Biome> owner(int x, int z) {
        int slot = slot(x, z);
        Column column = columns[slot];
        if (column == null || column.x != x || column.z != z) {
            column = new Column(x, z, commonOwner(x, z));
            columns[slot] = column;
        }
        return column.owner;
    }

    private @Nullable Holder<Biome> commonOwner(int x, int z) {
        int first = QuartPos.fromBlock(LOW) - 1;
        Holder<Biome> here = layer.forShape(x, first, z);
        if (here == null || OwnBiome.of(here.value()).orElseThrow().raise() == 0) {
            return null;
        }
        for (int y = first + 1; y <= QuartPos.fromBlock(HIGH); y++) {
            if (layer.forShape(x, y, z) != here) {
                return null;
            }
        }
        return here;
    }

    double blocks(int x, int z) {
        int slot = slot(x, z);
        Offset offset = offsets[slot];
        if (offset == null || offset.x != x || offset.z != z) {
            offset = new Offset(x, z, amount(x, z));
            offsets[slot] = offset;
        }
        return offset.blocks;
    }

    private double amount(int x, int z) {
        Holder<Biome> here = owner(x, z);
        if (here == null) {
            return 0;
        }
        int nearest = FULL * FULL;
        for (int dx = 1 - FULL; dx < FULL; dx++) {
            for (int dz = 1 - FULL; dz < FULL; dz++) {
                int distance = dx * dx + dz * dz;
                if (distance < nearest && owner(x + dx, z + dz) != here) {
                    if (distance <= BUFFER * BUFFER) {
                        return 0;
                    }
                    nearest = distance;
                }
            }
        }
        double weight = Mth.smoothstep((Math.sqrt(nearest) - BUFFER) / (FULL - BUFFER));
        return weight * OwnBiome.of(here.value()).orElseThrow().raise();
    }

    @Override
    public double compute(FunctionContext context) {
        int y = context.blockY();
        if (y <= LOW || y >= HIGH) {
            return 0;
        }
        return fade(y)
                * blocks(QuartPos.fromBlock(context.blockX()), QuartPos.fromBlock(context.blockZ()))
                / 128;
    }

    static double fade(int y) {
        return Math.clamp(Math.min(y - LOW, HIGH - y) / 16.0, 0, 1);
    }

    @Override
    public double minValue() {
        return -Shape.LIMIT / 128;
    }

    @Override
    public double maxValue() {
        return Shape.LIMIT / 128;
    }

    @Override
    public KeyDispatchDataCodec<? extends DensityFunction> codec() {
        throw new UnsupportedOperationException("only for making chunks");
    }
}
