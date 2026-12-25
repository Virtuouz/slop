package io.github.virtuouz.slop.bosses.beam;

import io.github.virtuouz.slop.bosses.beam.BeamShape.Capsule;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.SectionPos;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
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
    // Columns are gathered roughly: from capsules this far apart, and this much wider than they
    // are, which makes up for it.
    private static final double DRIFT = 2;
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
    private final List<Capsule> capsules;
    private final Vec3 near;
    // For each capsule, how far the beam has moved and widened until then.
    private final double[] moved;
    // It opens little by little: the first capsule is not as wide as those that follow.
    private final double widest;
    private final ArrayDeque<Column> left = new ArrayDeque<>();
    private final List<Cell> cells = new ArrayList<>();
    private final Set<Long> sheltered = new HashSet<>();
    private final Map<Long, Boolean> sheltering = new HashMap<>();

    /**
     * @param near what is closest to this is worked out first
     */
    public BeamFootprint(
            LevelReader level, Optional<TagKey<Block>> cover, List<Capsule> capsules, Vec3 near) {
        this.level = level;
        this.cover = cover;
        this.capsules = capsules;
        this.near = near;
        moved = new double[capsules.size()];
        for (int i = 1; i < moved.length; i++) {
            moved[i] = moved[i - 1] + apart(capsules.get(i - 1), capsules.get(i));
        }
        widest = capsules.stream().mapToDouble(Capsule::radius).max().orElse(0);
        LongSet columns = new LongOpenHashSet();
        Capsule taken = null;
        for (Capsule capsule : capsules) {
            // Ones next to each other cover nearly the same columns.
            if (taken == null || apart(taken, capsule) > DRIFT) {
                taken = capsule;
                columnsOf(capsule, columns);
            }
        }
        columns.longStream()
                .mapToObj(c -> new Column(ChunkPos.getX(c), ChunkPos.getZ(c)))
                .sorted(Comparator.comparingDouble(c -> away(c, near)))
                .forEach(left::add);
    }

    private static double apart(Capsule a, Capsule b) {
        return Math.max(a.from().distanceTo(b.from()), a.to().distanceTo(b.to()))
                + Math.abs(a.radius() - b.radius());
    }

    private static void columnsOf(Capsule capsule, LongSet columns) {
        Vec3 from = capsule.from();
        Vec3 to = capsule.to();
        double reach = capsule.radius() + SLACK;
        double wayX = to.x - from.x;
        double wayZ = to.z - from.z;
        double length = Math.max(1e-9, wayX * wayX + wayZ * wayZ);
        int highX = (int) Math.floor(Math.max(from.x, to.x) + reach);
        int highZ = (int) Math.floor(Math.max(from.z, to.z) + reach);
        for (int x = (int) Math.floor(Math.min(from.x, to.x) - reach); x <= highX; x++) {
            for (int z = (int) Math.floor(Math.min(from.z, to.z) - reach); z <= highZ; z++) {
                double dx = x + 0.5 - from.x;
                double dz = z + 0.5 - from.z;
                double along = Math.clamp((dx * wayX + dz * wayZ) / length, 0, 1);
                double offX = dx - wayX * along;
                double offZ = dz - wayZ * along;
                if (offX * offX + offZ * offZ <= reach * reach) {
                    columns.add(ChunkPos.asLong(x, z));
                }
            }
        }
    }

    public boolean done() {
        return left.isEmpty();
    }

    /** Everything closer to where it began than this is worked out. */
    public double reached() {
        return left.isEmpty() ? Double.MAX_VALUE : away(left.peek(), near);
    }

    private static double away(Column column, Vec3 near) {
        return Math.hypot(column.x + 0.5 - near.x, column.z + 0.5 - near.z);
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
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(column.x, 0, column.z);
        ChunkAccess chunk = level.getChunk(column.x >> 4, column.z >> 4, ChunkStatus.FULL, false);
        if (chunk == null) {
            return;
        }
        // Nothing to stand on is higher, and over the void there is nothing at all.
        int highest = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, column.x & 15, column.z & 15);
        if (highest < level.getMinBuildHeight()) {
            return;
        }
        // The capsules that come near this column, and between which heights.
        List<Integer> here = new ArrayList<>();
        double low = Double.MAX_VALUE;
        double high = -Double.MAX_VALUE;
        double passes = 0;
        double passesAt = Double.NaN;
        for (int i = 0; i < capsules.size(); i++) {
            // It passes by for as long as it hasn't moved this close.
            if (passes - (moved[i] - passesAt) > 0) {
                continue;
            }
            Capsule capsule = capsules.get(i);
            double[] heights = heights(capsule, x, z, capsule.radius() + 0.75);
            if (heights != null) {
                here.add(i);
                low = Math.min(low, heights[0]);
                high = Math.max(high, heights[1]);
            } else {
                passes = flat(capsule, x, z) - capsule.radius() - 0.75;
                passesAt = moved[i];
            }
        }
        if (here.isEmpty()) {
            return;
        }
        int bottom = Math.max(level.getMinBuildHeight(), (int) Math.floor(low - widest - BODY) - 1);
        int top = Math.min(highest, (int) Math.ceil(high + widest));
        for (int y = bottom; y <= top; y++) {
            if (chunk.getSection(chunk.getSectionIndex(y)).hasOnlyAir()) {
                y |= 15;
                continue;
            }
            double surface = surface(chunk, pos.setY(y));
            if (!Double.isNaN(surface)) {
                cell(column, surface, here);
            }
        }
    }

    /** The top of what one can stand on in this block, if there is room above it. */
    private double surface(ChunkAccess chunk, BlockPos.MutableBlockPos pos) {
        var state = chunk.getBlockState(pos);
        if (state.isAir()) {
            return Double.NaN;
        }
        var shape = state.getCollisionShape(level, pos);
        double top;
        if (!shape.isEmpty()) {
            top = shape.max(Axis.Y);
        } else if (!state.getFluidState().isEmpty()) {
            top = state.getFluidState().getHeight(level, pos);
        } else {
            return Double.NaN;
        }
        int y = pos.getY();
        if (top >= 1) {
            var above = chunk.getBlockState(pos.setY(y + 1));
            boolean full = above.isCollisionShapeFullBlock(level, pos);
            boolean fluid = shape.isEmpty() && !above.getFluidState().isEmpty();
            pos.setY(y);
            if (full || fluid) {
                return Double.NaN;
            }
        }
        return y + top;
    }

    /** How far the segment is from x and z, whatever the height. */
    private static double flat(Capsule capsule, double x, double z) {
        Vec3 from = capsule.from();
        Vec3 to = capsule.to();
        return BeamMath.toPoint(from.with(Axis.Y, 0), to.with(Axis.Y, 0), x, 0, z);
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

    /**
     * Whether any of the 16 cubes near the way to the light holds a block that shelters. Almost
     * none do, and following the light block by block for every spot would take far too long.
     */
    private boolean mayShelter(Vec3 on, Capsule capsule) {
        Vec3 way = capsule.light(on).subtract(on);
        double length = way.length();
        double step = 8;
        for (double at = 0; at <= length; at += step) {
            Vec3 there = on.add(way.scale(at / length));
            if (there.y > level.getMaxBuildHeight() + step) {
                return false;
            }
            // Half a step and a body's height around it.
            for (int corner = 0; corner < 8; corner++) {
                int x = SectionPos.blockToSectionCoord(there.x + ((corner & 1) == 0 ? -7 : 7));
                int y = SectionPos.blockToSectionCoord(there.y + ((corner & 2) == 0 ? -7 : 7));
                int z = SectionPos.blockToSectionCoord(there.z + ((corner & 4) == 0 ? -7 : 7));
                if (sheltering.computeIfAbsent(SectionPos.asLong(x, y, z), key -> holds(x, y, z))) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean holds(int x, int y, int z) {
        if (y < level.getMinSection() || y >= level.getMaxSection()) {
            return false;
        }
        ChunkAccess chunk = level.getChunk(x, z, ChunkStatus.FULL, false);
        return chunk != null
                && chunk.getSection(chunk.getSectionIndexFromSectionY(y))
                        .maybeHas(state -> state.is(cover.orElseThrow()));
    }

    private void cell(Column column, double y, List<Integer> here) {
        double x = column.x + 0.5;
        double z = column.z + 0.5;
        List<Capsule> close = new ArrayList<>();
        boolean whole = false;
        int first = Integer.MAX_VALUE;
        int last = -1;
        double known = 0;
        double knownAt = Double.NaN;
        for (int i : here) {
            Capsule capsule = capsules.get(i);
            // From one to the next it comes no closer than the beam has moved: most need no look.
            double since = moved[i] - knownAt;
            if (known - since >= 0.71) {
                continue;
            }
            if (known + since < -0.71) {
                last = Math.max(last, capsule.tick());
                continue;
            }
            double away =
                    BeamMath.toUpright(capsule.from(), capsule.to(), x, y, y + BODY, z)
                            - capsule.radius();
            known = away;
            knownAt = moved[i];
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
        int covered =
                cover.isPresent() && mayShelter(new Vec3(x, y, z), close.getFirst())
                        ? covered(column, y, close.getFirst())
                        : 0;
        if (covered != (1 << FINE * FINE) - 1) {
            cells.add(new Cell(column.x, y, column.z, field, covered, first, last));
        } else {
            sheltered.add(key(column.x, y, column.z));
        }
    }

    /** Which squares of its grid are sheltered. */
    private int covered(Column column, double y, Capsule capsule) {
        // A shadow is as wide as a block: where no corner has any, at most a tip of one lies in
        // between, and to call that struck puts nobody at risk.
        int most = FINE - 1;
        if (!shelters(column, y, capsule, 0, 0)
                && !shelters(column, y, capsule, most, 0)
                && !shelters(column, y, capsule, 0, most)
                && !shelters(column, y, capsule, most, most)) {
            return 0;
        }
        int covered = 0;
        for (int j = 0; j < FINE; j++) {
            for (int i = 0; i < FINE; i++) {
                if (shelters(column, y, capsule, i, j)) {
                    covered |= 1 << (i + j * FINE);
                }
            }
        }
        return covered;
    }

    private boolean shelters(Column column, double y, Capsule capsule, int i, int j) {
        return BeamCover.shelters(
                level,
                cover,
                capsule::light,
                column.x + (i + 0.5) / FINE,
                y,
                BODY,
                column.z + (j + 0.5) / FINE);
    }
}
