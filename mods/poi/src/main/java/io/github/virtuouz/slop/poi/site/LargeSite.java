package io.github.virtuouz.slop.poi.site;

import io.github.virtuouz.slop.poi.planner.Recipe;
import io.github.virtuouz.slop.poi.planner.Site;
import io.github.virtuouz.slop.poi.planner.data.Parts;
import io.github.virtuouz.slop.poi.planner.data.Poi;
import io.github.virtuouz.slop.poi.planner.data.SiteRules;
import io.github.virtuouz.slop.poi.planner.plan.Facing;
import io.github.virtuouz.slop.poi.site.SiteFinder.Found;
import io.github.virtuouz.slop.poi.site.SiteFinder.Request;
import io.github.virtuouz.slop.poi.site.SiteFinder.Result;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * Finds room for a place of parts, which is larger than any level spot of land. It compares a
 * handful of positions and heights by how many blocks would have to be cut away or filled in, and
 * takes the first that needs few, or else the one that needs the fewest.
 *
 * <p>It asks for the same coarse grid of columns whichever position it looks at, so that the search
 * stays within {@link SiteFinder#MOST_COLUMNS} however large the place is.
 */
final class LargeSite {
    /** Fewest blocks between two columns. */
    private static final int STEP = 12;

    /** In the Overworld a column takes many times as long as in the Nether, so there are fewer. */
    private static final int ACROSS = 7;

    /** Offsets of the positions from the middle of the chunk. The game builds only so far out. */
    private static final int[][] SPOTS = {
        {0, 0}, {24, 0}, {-24, 0}, {0, 24}, {0, -24}, {24, 24}, {-24, -24}, {24, -24}, {-24, 24}
    };

    /** Blocks from the middle of the start's chunk that are always in reach of the start. */
    private static final int REACH = 8 * 16;

    /** Heights that are tried lie this far apart. */
    private static final int LEVELS = 3;

    /** The share of the blocks that may be moved with which a position is taken at once. */
    private static final double FEW = 0.3;

    /** Free blocks between the lowest cellar and the end of the world, or the sea and the yard. */
    private static final int SPARE = 5;

    /** How deep below the floor open space is filled up. Deeper drops are left with pillars. */
    static final int FILLED = 24;

    /** The free height wanted near the edges, where only the wall stands. */
    private static final int EDGE_HEIGHT = 14;

    /** Blocks in from the edge from where on the place needs all of its height. */
    private static final int INNER = 22;

    /** Where the ground is looked for before the gate, in blocks out from it. */
    private static final int[] BEFORE_GATE = {8, 20, 32, 44};

    /** A position with its best height. */
    private record Spot(int x, int z, int width, int length, int floor, long moved, Facing gate) {}

    private final Request request;
    private final Poi poi;
    private final Parts parts;
    private final Terrain terrain;
    private final int middleX;
    private final int middleZ;
    private final int width;
    private final int length;
    private final int rim;

    /** Blocks between two columns. */
    private final int step;

    private final boolean closed;
    private final int lowest;
    private final int highest;

    private LargeSite(Request request, Poi poi, Parts parts, boolean closed, Terrain terrain) {
        this.request = request;
        this.poi = poi;
        this.parts = parts;
        this.closed = closed;
        this.terrain = terrain;
        middleX = request.chunk().getMiddleBlockX();
        middleZ = request.chunk().getMiddleBlockZ();
        width = poi.size().width().max();
        length = poi.size().length().max();
        rim = parts.land().rim();
        boolean cheap = poi.site().kind().equals("slop_poi:below_ceiling");
        step = cheap ? STEP : Math.max(STEP, Math.max(width, length) / ACROSS);
        int roof = terrain.maxY();
        if (closed) {
            // Under the bedrock of a ceiling, or the land above.
            roof = Math.min(roof, terrain.column(middleX, middleZ).ground()) - SPARE - 2;
        }
        int need = poi.size().height().min() + parts.land().headroom();
        SiteRules rules = poi.site();
        boolean cave = rules.kind().equals("slop_poi:underground");
        lowest =
                Math.max(
                        Math.max(
                                terrain.minY() + parts.depth() + SPARE,
                                cave ? Integer.MIN_VALUE : terrain.seaLevel() + SPARE - 1),
                        rules.minY().orElse(Integer.MIN_VALUE));
        highest = Math.min(roof - need, rules.maxY().orElse(Integer.MAX_VALUE));
    }

    static Result find(Request request, Poi poi, Parts parts, String dimension, Random random) {
        String kind = poi.site().kind();
        boolean closed =
                switch (kind) {
                    case "slop_poi:below_ceiling", "slop_poi:underground" -> true;
                    default -> false;
                };
        if (!closed
                && !kind.equals("slop_poi:surface")
                && !kind.equals("slop_poi:floating_island")) {
            return Result.none("a place of parts can't be built on a site of " + kind, 0);
        }
        Terrain terrain =
                new Terrain(
                        request.generator(),
                        request.heights(),
                        request.random(),
                        SiteFinder.MOST_COLUMNS);
        LargeSite site = new LargeSite(request, poi, parts, closed, terrain);
        List<String> refused = new ArrayList<>();
        try {
            Spot spot = site.best(refused, random);
            if (spot == null) {
                return new Result(Optional.empty(), refused, terrain.asked());
            }
            return new Result(Optional.of(site.found(spot, dimension)), refused, terrain.asked());
        } catch (Terrain.OutOfColumns e) {
            refused.add("the search needed more than " + SiteFinder.MOST_COLUMNS + " columns");
            return new Result(Optional.empty(), refused, terrain.asked());
        }
    }

    /**
     * The land around a place that is put where someone wants it, without judging the position.
     *
     * @param request for the chunk in the middle of the site
     * @param origin the site's corner with the lowest x and z, at the floor's block
     */
    static Relief around(Request request, Recipe recipe, Site site, BlockPos origin) {
        BlockPos middle = origin.offset(site.width() / 2, 0, site.length() / 2);
        Terrain terrain =
                new Terrain(
                        request.generator(),
                        request.heights(),
                        request.random(),
                        SiteFinder.MOST_COLUMNS);
        boolean closed =
                terrain.column(middle.getX(), middle.getZ()).ground()
                        > origin.getY() + site.height();
        LargeSite large =
                new LargeSite(
                        request,
                        recipe.poi(),
                        recipe.assembly().orElseThrow().file(),
                        closed,
                        terrain);
        Spot spot =
                new Spot(
                        origin.getX(),
                        origin.getZ(),
                        site.width(),
                        site.length(),
                        origin.getY(),
                        0,
                        site.entrance());
        return large.relief(spot, middle);
    }

    private Spot best(List<String> refused, Random random) {
        if (lowest > highest) {
            refused.add("the world is too low for it");
            return null;
        }
        List<Spot> spots = new ArrayList<>();
        for (int[] off : SPOTS) {
            Spot spot = spot(middleX + off[0], middleZ + off[1], refused, random);
            if (spot == null) {
                continue;
            }
            if (spot.moved() > parts.land().mostMoved()) {
                refused.add("about " + spot.moved() + " blocks would have to be moved");
                continue;
            }
            if (spot.moved() <= parts.land().mostMoved() * FEW) {
                if (free(spot, refused)) {
                    return spot;
                }
                continue;
            }
            spots.add(spot);
        }
        spots.sort(Comparator.comparingLong(Spot::moved));
        for (Spot spot : spots) {
            if (free(spot, refused)) {
                return spot;
            }
        }
        return null;
    }

    private boolean free(Spot spot, List<String> refused) {
        BoundingBox box =
                new BoundingBox(
                        spot.x() - rim,
                        spot.floor() - parts.depth() - 2,
                        spot.z() - rim,
                        spot.x() + spot.width() + rim - 1,
                        spot.floor() + poi.size().height().min() + parts.land().headroom(),
                        spot.z() + spot.length() + rim - 1);
        if (request.taken().test(box)) {
            refused.add("another structure stands there");
            return false;
        }
        return true;
    }

    /** The best height at a position, and the side that the gate faces; null if there is none. */
    private Spot spot(int atX, int atZ, List<String> refused, Random random) {
        // The larger side counts for both ways the gate can face.
        int half = Math.max(width, length) / 2;
        int out = Relief.widest(rim, closed) + Relief.SEALED;
        if (Math.max(Math.abs(atX - middleX), Math.abs(atZ - middleZ)) + half + out > REACH) {
            refused.add("it would reach further than the game builds");
            return null;
        }
        if (!closed && inWater(atX, atZ, half)) {
            refused.add("too much water");
            return null;
        }
        long least = Long.MAX_VALUE;
        int floor = 0;
        for (int level : levels(atX, atZ, half, random)) {
            long moved = moved(atX, atZ, half, level, least);
            if (moved < least) {
                least = moved;
                floor = level;
            }
        }
        if (least == Long.MAX_VALUE) {
            refused.add("no height that would do");
            return null;
        }
        SiteKind.Footprint middle = new SiteKind.Footprint(atX, atZ, 1, 1, 0, 0, closed);
        if (!SiteFinder.allowedBiome(request, poi.site(), middle, floor)) {
            refused.add("wrong biome");
            return null;
        }
        Facing gate = gate(atX, atZ, floor, random);
        boolean turned = gate == Facing.EAST || gate == Facing.WEST;
        int w = turned ? length : width;
        int l = turned ? width : length;
        return new Spot(atX - w / 2, atZ - l / 2, w, l, floor, least, gate);
    }

    /** The y of the floor's block, for each height that is worth a look. */
    private List<Integer> levels(int atX, int atZ, int half, Random random) {
        List<Integer> levels = new ArrayList<>();
        if (closed) {
            for (int y = lowest; y <= highest; y += LEVELS) {
                levels.add(y);
            }
            return levels;
        }
        List<Integer> ground = new ArrayList<>();
        for (int x = first(atX - half, middleX); x <= atX + half; x += step) {
            for (int z = first(atZ - half, middleZ); z <= atZ + half; z += step) {
                int y = terrain.column(x, z).ground();
                if (y > terrain.minY()) {
                    ground.add(y - 1);
                }
            }
        }
        if (ground.isEmpty()) {
            // Over the void it brings its island along.
            int low = Math.max(lowest, 56);
            levels.add(Math.min(highest, low + random.nextInt(16)));
            return levels;
        }
        ground.sort(null);
        for (int share = 2; share <= 7; share++) {
            int y = ground.get(ground.size() * share / 10);
            levels.add(Math.max(lowest, Math.min(highest, y)));
        }
        return levels.stream().distinct().toList();
    }

    /** Whether more than a third of it would stand in water. */
    private boolean inWater(int atX, int atZ, int half) {
        int all = 0;
        int wet = 0;
        for (int x = first(atX - half, middleX); x <= atX + half; x += step) {
            for (int z = first(atZ - half, middleZ); z <= atZ + half; z += step) {
                Terrain.Column column = terrain.column(x, z);
                all++;
                if (column.at(column.ground()) == Terrain.Cell.WATER) {
                    wet++;
                }
            }
        }
        return 3 * wet > all;
    }

    /** The first column of the common grid at or after a position. */
    private int first(int from, int middle) {
        return middle + Math.ceilDiv(from - middle, step) * step;
    }

    /** About how many blocks have to be moved, or more than {@code enough} once it is more. */
    private long moved(int atX, int atZ, int half, int floor, long enough) {
        long moved = 0;
        int need = poi.size().height().min() + parts.land().headroom() / 2;
        for (int x = first(atX - half - rim, middleX); x <= atX + half + rim; x += step) {
            for (int z = first(atZ - half - rim, middleZ); z <= atZ + half + rim; z += step) {
                int in = half - Math.max(Math.abs(x - atX), Math.abs(z - atZ));
                int high =
                        in >= INNER
                                ? need
                                : in >= 0
                                        ? EDGE_HEIGHT + (need - EDGE_HEIGHT) * in / INNER
                                        : EDGE_HEIGHT * (rim + in) / rim;
                Terrain.Column column = terrain.column(x, z);
                int blocks = 0;
                int top = closed ? floor + high : Math.max(floor, column.top() - 1);
                for (int y = floor + 1; y <= top; y++) {
                    if (column.at(y) != Terrain.Cell.AIR) {
                        blocks++;
                    }
                }
                if (in >= 0 && parts.yard().ground() == Parts.Ground.LEVEL) {
                    int y = floor;
                    while (y > floor - FILLED && column.at(y) != Terrain.Cell.SOLID) {
                        y--;
                    }
                    blocks += floor - y;
                }
                moved += (long) blocks * step * step;
            }
            if (moved > enough) {
                return Long.MAX_VALUE;
            }
        }
        return moved;
    }

    /** The side where one walks up to the gate with the least climbing and digging. */
    private Facing gate(int atX, int atZ, int floor, Random random) {
        Facing best = Facing.SOUTH;
        int least = Integer.MAX_VALUE;
        int first = random.nextInt(4);
        for (int i = 0; i < 4; i++) {
            Facing side = Facing.values()[(first + i) % 4];
            int dx = side == Facing.EAST ? 1 : side == Facing.WEST ? -1 : 0;
            int dz = side == Facing.SOUTH ? 1 : side == Facing.NORTH ? -1 : 0;
            int cost = 0;
            for (int out : BEFORE_GATE) {
                int far = length / 2 + out;
                Terrain.Column column = terrain.column(atX + dx * far, atZ + dz * far);
                int ground = ground(column, floor);
                Terrain.Cell on = column.at(floor + ground);
                if (on == Terrain.Cell.LAVA || on == Terrain.Cell.WATER) {
                    cost += 30;
                }
                cost +=
                        ground == Relief.ROCK || ground == Relief.NOTHING
                                ? 60
                                : Math.max(0, Math.abs(ground - 1) - out / 2);
            }
            if (cost < least) {
                least = cost;
                best = side;
            }
        }
        return best;
    }

    /**
     * The first free y above the ground that is nearest to the floor's height, counted from the
     * floor's block.
     */
    private int ground(Terrain.Column column, int floor) {
        if (!closed) {
            int ground = column.ground();
            return ground <= terrain.minY() ? Relief.NOTHING : ground - floor;
        }
        int up = floor + 1;
        while (up <= highest + 40 && !open(column, up)) {
            up++;
        }
        int down = floor + 1;
        while (down > terrain.minY() && !open(column, down)) {
            down--;
        }
        boolean above = up <= highest + 40;
        boolean below = down > terrain.minY();
        if (!above && !below) {
            return Relief.ROCK;
        }
        // From a free spot, down to what is stood on there.
        int ground = above && (!below || up - floor < floor - down) ? up : down;
        while (ground > terrain.minY() && column.at(ground - 1) != Terrain.Cell.SOLID) {
            ground--;
        }
        return ground <= terrain.minY() ? Relief.NOTHING : ground - floor;
    }

    private static boolean open(Terrain.Column column, int y) {
        return column.at(y) == Terrain.Cell.AIR
                && column.at(y + 1) == Terrain.Cell.AIR
                && column.at(y + 2) == Terrain.Cell.AIR;
    }

    private Found found(Spot spot, String dimension) {
        BlockPos middle =
                new BlockPos(
                        spot.x() + spot.width() / 2,
                        spot.floor() + 1,
                        spot.z() + spot.length() / 2);
        Relief relief = relief(spot, middle);
        int floor = spot.floor();
        List<Integer> ground = List.of();
        if (parts.yard().ground() == Parts.Ground.SLOPE) {
            int[] heights = new int[spot.width() * spot.length()];
            for (int i = 0; i < heights.length; i++) {
                double y = relief.groundAt(i % spot.width(), i / spot.width()) - 1;
                // Never lower than the shore.
                int low = Math.max(-FILLED, terrain.seaLevel() + 1 - floor);
                heights[i] = (int) Math.round(Math.max(low, Math.min(FILLED, y)));
            }
            // The gate's own floor is the place's height 0.
            int gate = beforeGate(spot, heights);
            Arrays.setAll(heights, i -> heights[i] - gate);
            ground = Arrays.stream(heights).boxed().toList();
            floor += gate;
            relief =
                    relief(
                            new Spot(
                                    spot.x(),
                                    spot.z(),
                                    spot.width(),
                                    spot.length(),
                                    floor,
                                    spot.moved(),
                                    spot.gate()),
                            middle);
        }
        Site site =
                new Site(
                        poi.site().kind(),
                        spot.width(),
                        spot.length(),
                        Math.min(
                                poi.size().height().max(),
                                poi.size().height().min() + Math.max(0, highest - floor)),
                        spot.gate(),
                        ground,
                        dimension,
                        SiteFinder.climate(
                                request.generator().getBiomeSource(), request.random(), middle),
                        Map.of());
        return new Found(site, new BlockPos(spot.x(), floor + 1, spot.z()), Optional.of(relief));
    }

    private static int beforeGate(Spot spot, int[] heights) {
        int x = spot.width() / 2;
        int z = spot.length() / 2;
        switch (spot.gate()) {
            case NORTH -> z = 4;
            case SOUTH -> z = spot.length() - 5;
            case WEST -> x = 4;
            case EAST -> x = spot.width() - 5;
        }
        return heights[z * spot.width() + x];
    }

    /** The common grid as far as the land is shaped, counted from the place's corner. */
    private Relief relief(Spot spot, BlockPos middle) {
        int x0 = first(spot.x() - rim - step, middleX);
        int z0 = first(spot.z() - rim - step, middleZ);
        int columns = (spot.x() + spot.width() + rim - x0) / step + 2;
        int rows = (spot.z() + spot.length() + rim - z0) / step + 2;
        List<Integer> ground = new ArrayList<>();
        for (int j = 0; j < rows; j++) {
            for (int i = 0; i < columns; i++) {
                ground.add(ground(terrain.column(x0 + i * step, z0 + j * step), spot.floor()));
            }
        }
        BlockState rock =
                request.generator() instanceof NoiseBasedChunkGenerator noise
                        ? noise.generatorSettings().value().defaultBlock()
                        : Blocks.STONE.defaultBlockState();
        BlockState soil = soil(rock, middle);
        return new Relief(
                // The deltas are of basalt all the way down.
                soil.is(Blocks.BLACKSTONE) ? Blocks.BASALT.defaultBlockState() : rock,
                soil,
                closed,
                (closed
                                ? highest + poi.size().height().min() + parts.land().headroom()
                                : terrain.maxY() - 1)
                        - spot.floor(),
                rim,
                parts.land().headroom(),
                step,
                x0 - spot.x(),
                z0 - spot.z(),
                columns,
                ground);
    }

    /** What the land's surface is likely made of. The generator doesn't tell without a chunk. */
    private BlockState soil(BlockState rock, BlockPos middle) {
        Holder<Biome> biome =
                request.generator()
                        .getBiomeSource()
                        .getNoiseBiome(
                                middle.getX() >> 2,
                                middle.getY() >> 2,
                                middle.getZ() >> 2,
                                request.random().sampler());
        if (rock.is(Blocks.NETHERRACK)) {
            return biome.is(Biomes.BASALT_DELTAS)
                    ? Blocks.BLACKSTONE.defaultBlockState()
                    : biome.is(Biomes.SOUL_SAND_VALLEY)
                            ? Blocks.SOUL_SOIL.defaultBlockState()
                            : biome.is(Biomes.CRIMSON_FOREST)
                                    ? Blocks.CRIMSON_NYLIUM.defaultBlockState()
                                    : biome.is(Biomes.WARPED_FOREST)
                                            ? Blocks.WARPED_NYLIUM.defaultBlockState()
                                            : rock;
        }
        if (closed || !rock.is(Blocks.STONE)) {
            return rock;
        }
        if (biome.is(Biomes.DESERT) || biome.is(BiomeTags.IS_BEACH)) {
            return Blocks.SAND.defaultBlockState();
        }
        if (biome.is(BiomeTags.IS_BADLANDS)) {
            return Blocks.TERRACOTTA.defaultBlockState();
        }
        return Blocks.GRASS_BLOCK.defaultBlockState();
    }
}
