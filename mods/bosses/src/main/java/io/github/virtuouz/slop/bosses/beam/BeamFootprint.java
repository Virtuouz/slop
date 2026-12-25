package io.github.virtuouz.slop.bosses.beam;

import io.github.virtuouz.slop.bosses.beam.BeamShape.Capsule;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;

/**
 * The ground a beam will strike: of every spot one can stand on, the part where a standing body
 * touches the beam. A body is hit when any of it is over that ground.
 *
 * <p>It is worked out a piece at a time, so that a long beam doesn't hold up a tick.
 */
public final class BeamFootprint {
    /** Each block top is judged on a grid this many times finer. */
    public static final int FINE = 4;

    private static final double BODY = 1.8;
    // Columns are gathered roughly: from capsules this far apart, every few blocks along each,
    // and this much wider than they are, which makes up for both.
    private static final double DRIFT = 2;
    private static final double STRIDE = 3;
    private static final double SLACK = 4;

    /**
     * One block top that is struck, at least in part.
     *
     * @param y the height of its surface
     * @param field at the {@code (FINE + 1)²} corners of its grid, row by row along x: how far the
     *     beam's surface is from a body standing there, negative inside
     * @param covered bit {@code x + z * FINE}: that square of the grid is sheltered
     * @param first the first tick of the column that strikes it
     * @param last the last one
     */
    public record Cell(int x, double y, int z, float[] field, int covered, int first, int last) {
        public boolean struck(int gridX, int gridZ) {
            return (covered >> (gridX + gridZ * FINE) & 1) == 0;
        }

        /** Whether a point of this block top is marked. */
        public boolean marks(double atX, double atZ) {
            double u = Math.clamp((atX - x) * FINE, 0, FINE - 1e-6);
            double v = Math.clamp((atZ - z) * FINE, 0, FINE - 1e-6);
            int i = (int) u;
            int j = (int) v;
            double a = lerp(u - i, field[j * (FINE + 1) + i], field[j * (FINE + 1) + i + 1]);
            double b =
                    lerp(
                            u - i,
                            field[(j + 1) * (FINE + 1) + i],
                            field[(j + 1) * (FINE + 1) + i + 1]);
            return struck(i, j) && lerp(v - j, a, b) <= 0;
        }

        private static double lerp(double share, double a, double b) {
            return a + (b - a) * share;
        }
    }

    private record Column(int x, int z) {}

    private final LevelReader level;
    private final Optional<TagKey<Block>> cover;
    private final Vec3 start;
    private final List<Capsule> capsules;
    private final ArrayDeque<Column> left = new ArrayDeque<>();
    private final List<Cell> cells = new ArrayList<>();
    private final Set<Long> sheltered = new HashSet<>();

    /**
     * @param near what is closest to this is worked out first
     */
    public BeamFootprint(
            LevelReader level,
            Optional<TagKey<Block>> cover,
            Vec3 start,
            List<Capsule> capsules,
            Vec3 near) {
        this.level = level;
        this.cover = cover;
        this.start = start;
        this.capsules = capsules;
        Set<Column> columns = new HashSet<>();
        Capsule taken = null;
        for (Capsule capsule : capsules) {
            // Ones next to each other cover nearly the same columns.
            if (taken == null || apart(taken, capsule) > DRIFT) {
                taken = capsule;
                columnsOf(capsule, columns);
            }
        }
        columns.stream()
                .sorted(
                        Comparator.comparingDouble(
                                c -> Math.hypot(c.x + 0.5 - near.x, c.z + 0.5 - near.z)))
                .forEach(left::add);
    }

    private static double apart(Capsule a, Capsule b) {
        return Math.max(a.from().distanceTo(b.from()), a.to().distanceTo(b.to()))
                + Math.abs(a.radius() - b.radius());
    }

    private static void columnsOf(Capsule capsule, Set<Column> columns) {
        Vec3 way = capsule.to().subtract(capsule.from());
        double reach = capsule.radius() + SLACK;
        int steps = Math.max(1, (int) Math.ceil(way.horizontalDistance() / STRIDE));
        for (int step = 0; step <= steps; step++) {
            Vec3 at = capsule.from().add(way.scale((double) step / steps));
            int lowX = (int) Math.floor(at.x - reach);
            int highX = (int) Math.floor(at.x + reach);
            int lowZ = (int) Math.floor(at.z - reach);
            int highZ = (int) Math.floor(at.z + reach);
            for (int x = lowX; x <= highX; x++) {
                for (int z = lowZ; z <= highZ; z++) {
                    columns.add(new Column(x, z));
                }
            }
        }
    }

    public boolean done() {
        return left.isEmpty();
    }

    public List<Cell> cells() {
        return cells;
    }

    /** Works for about this long. */
    public void work(long nanos) {
        long until = System.nanoTime() + nanos;
        while (!left.isEmpty()) {
            column(left.poll());
            if (System.nanoTime() > until) {
                return;
            }
        }
    }

    /**
     * The block tops that the beam would strike but for something in its way, each as {@link #key}
     * of its column and the whole height of its surface.
     */
    public Set<Long> sheltered() {
        return sheltered;
    }

    public static long key(int x, double y, int z) {
        return BlockPos.asLong(x, (int) Math.round(y), z);
    }

    public BeamFootprint finish() {
        work(Long.MAX_VALUE / 4);
        return this;
    }

    private void column(Column column) {
        double x = column.x + 0.5;
        double z = column.z + 0.5;
        // The capsules that come near this column, and between which heights.
        List<Capsule> here = new ArrayList<>();
        double low = Double.MAX_VALUE;
        double high = -Double.MAX_VALUE;
        for (Capsule capsule : capsules) {
            double[] heights = heights(capsule, x, z, capsule.radius() + 0.75);
            if (heights != null) {
                here.add(capsule);
                low = Math.min(low, heights[0]);
                high = Math.max(high, heights[1]);
            }
        }
        if (here.isEmpty()) {
            return;
        }
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(column.x, 0, column.z);
        if (!BeamCover.loaded(level, pos)) {
            return;
        }
        int bottom =
                Math.max(
                        level.getMinBuildHeight(),
                        (int) Math.floor(low - capsules.getFirst().radius() - BODY) - 1);
        int top =
                Math.min(
                        level.getMaxBuildHeight() - 1,
                        (int) Math.ceil(high + capsules.getFirst().radius()));
        for (int y = bottom; y <= top; y++) {
            double surface = surface(pos.setY(y));
            if (!Double.isNaN(surface)) {
                cell(column, surface, here);
            }
        }
    }

    /** The top of what one can stand on in this block, if there is room above it. */
    private double surface(BlockPos.MutableBlockPos pos) {
        var state = level.getBlockState(pos);
        var shape = state.getCollisionShape(level, pos);
        double top;
        if (!shape.isEmpty()) {
            top = shape.max(net.minecraft.core.Direction.Axis.Y);
        } else if (!state.getFluidState().isEmpty()) {
            top = state.getFluidState().getHeight(level, pos);
        } else {
            return Double.NaN;
        }
        int y = pos.getY();
        if (top >= 1) {
            var above = level.getBlockState(pos.setY(y + 1));
            boolean full = above.isCollisionShapeFullBlock(level, pos);
            boolean fluid = shape.isEmpty() && !above.getFluidState().isEmpty();
            pos.setY(y);
            if (full || fluid) {
                return Double.NaN;
            }
        }
        return y + top;
    }

    /** The lowest and highest the segment is while this close to x and z, or null if never. */
    private static double[] heights(Capsule capsule, double x, double z, double reach) {
        Vec3 from = capsule.from();
        Vec3 way = capsule.to().subtract(from);
        double ox = from.x - x;
        double oz = from.z - z;
        double a = way.x * way.x + way.z * way.z;
        double c = ox * ox + oz * oz - reach * reach;
        double first = 0;
        double second = 1;
        if (a < 1e-9) {
            if (c > 0) {
                return null;
            }
        } else {
            double b = ox * way.x + oz * way.z;
            double under = b * b - a * c;
            if (under < 0) {
                return null;
            }
            first = Math.max(0, (-b - Math.sqrt(under)) / a);
            second = Math.min(1, (-b + Math.sqrt(under)) / a);
            if (first > second) {
                return null;
            }
        }
        double one = from.y + way.y * first;
        double other = from.y + way.y * second;
        return new double[] {Math.min(one, other), Math.max(one, other)};
    }

    private void cell(Column column, double y, List<Capsule> here) {
        double x = column.x + 0.5;
        double z = column.z + 0.5;
        List<Capsule> close = new ArrayList<>();
        boolean whole = false;
        int first = Integer.MAX_VALUE;
        int last = -1;
        for (Capsule capsule : here) {
            double away =
                    BeamMath.toUpright(capsule.from(), capsule.to(), x, y, y + BODY, z)
                            - capsule.radius();
            // Half the block's diagonal: nearer it may touch a part, farther none.
            if (away < 0.71) {
                close.add(capsule);
                first = Math.min(first, capsule.tick());
                last = Math.max(last, capsule.tick());
                whole |= away < -0.71;
            }
        }
        if (close.isEmpty()) {
            return;
        }
        float[] field = new float[(FINE + 1) * (FINE + 1)];
        boolean any = false;
        for (int j = 0; j <= FINE; j++) {
            for (int i = 0; i <= FINE; i++) {
                double least = -1;
                if (!whole) {
                    least = Double.MAX_VALUE;
                    for (Capsule capsule : close) {
                        least =
                                Math.min(
                                        least,
                                        BeamMath.toUpright(
                                                        capsule.from(),
                                                        capsule.to(),
                                                        column.x + (double) i / FINE,
                                                        y,
                                                        y + BODY,
                                                        column.z + (double) j / FINE)
                                                - capsule.radius());
                        if (least < -0.5) {
                            break;
                        }
                    }
                }
                field[j * (FINE + 1) + i] = (float) least;
                any |= least <= 0;
            }
        }
        if (!any) {
            return;
        }
        int covered = 0;
        if (cover.isPresent()) {
            for (int j = 0; j < FINE; j++) {
                for (int i = 0; i < FINE; i++) {
                    if (BeamCover.shelters(
                            level,
                            cover,
                            start,
                            column.x + (i + 0.5) / FINE,
                            y,
                            BODY,
                            column.z + (j + 0.5) / FINE)) {
                        covered |= 1 << (i + j * FINE);
                    }
                }
            }
        }
        if (covered != (1 << FINE * FINE) - 1) {
            cells.add(new Cell(column.x, y, column.z, field, covered, first, last));
        } else {
            sheltered.add(key(column.x, y, column.z));
        }
    }
}
