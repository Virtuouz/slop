package io.github.virtuouz.slop.bosses.morwenna;

import io.github.virtuouz.slop.bosses.attack.Terrain;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * The ground that rings run over, column by column outward from their middle: up and down steps,
 * past walls and over holes. The server hits and a player's game draws by the same answer. A column
 * is only looked at when somebody asks for it, and only once.
 */
public final class RingGround {
    // More than this from one block to the next isn't a step, but a wall or a hole.
    private static final int STEP = 3;
    private static final int DEEP = 10;
    // How fast the land may have fallen away behind a hole, for each block.
    private static final double SLOPE = 0.5;

    /**
     * One column.
     *
     * @param ground the top of the ground, or NaN if there is none
     * @param land the height at which the rings pass here, also over a hole or through a wall
     */
    public record Column(double ground, double land) {}

    private final Level level;
    private final Vec3 middle;
    private final Map<Long, Column> known = new HashMap<>();

    public RingGround(Level level, Vec3 middle) {
        this.level = level;
        this.middle = middle;
    }

    public Vec3 middle() {
        return middle;
    }

    public Column at(double x, double z) {
        int blockX = Mth.floor(x);
        int blockZ = Mth.floor(z);
        // Inward to the first that is known, and from there out again.
        Deque<BlockPos> way = new ArrayDeque<>();
        Column inner = null;
        while (inner == null) {
            Column here = known.get(BlockPos.asLong(blockX, 0, blockZ));
            if (here != null) {
                inner = here;
                break;
            }
            way.push(new BlockPos(blockX, 0, blockZ));
            double outX = blockX + 0.5 - middle.x;
            double outZ = blockZ + 0.5 - middle.z;
            double out = Math.sqrt(outX * outX + outZ * outZ);
            if (out <= 1) {
                inner = new Column(middle.y, middle.y);
            } else {
                blockX = Mth.floor(blockX + 0.5 - outX / out);
                blockZ = Mth.floor(blockZ + 0.5 - outZ / out);
            }
        }
        while (!way.isEmpty()) {
            BlockPos pos = way.pop();
            inner = next(pos, inner.land());
            known.put(BlockPos.asLong(pos.getX(), 0, pos.getZ()), inner);
        }
        return inner;
    }

    private Column next(BlockPos pos, double land) {
        double ground = Terrain.height(level, pos.getX() + 0.5, pos.getZ() + 0.5, land, STEP, DEEP);
        if (Double.isNaN(ground)) {
            return new Column(ground, land);
        }
        return new Column(
                ground,
                Math.abs(ground - land) <= STEP
                        ? ground
                        : land + Math.clamp(ground - land, -SLOPE, SLOPE));
    }
}
