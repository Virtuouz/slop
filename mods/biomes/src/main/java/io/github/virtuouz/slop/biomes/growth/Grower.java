package io.github.virtuouz.slop.biomes.growth;

import io.github.virtuouz.slop.biomes.data.Stand;
import io.github.virtuouz.slop.biomes.growth.Spots.Spot;
import io.github.virtuouz.slop.biomes.growth.shape.Cells;
import io.github.virtuouz.slop.biomes.growth.shape.Dice;
import io.github.virtuouz.slop.biomes.growth.shape.Land;
import io.github.virtuouz.slop.biomes.growth.shape.Shapes;
import io.github.virtuouz.slop.biomes.world.OwnBiome;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.IntPredicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jetbrains.annotations.Nullable;

/**
 * Places the things of our biomes in one level, chunk by chunk.
 *
 * <p>Whether something stands somewhere follows from the seed, the biomes and the {@link BareLand},
 * and never from blocks that another chunk may have written. A thing of up to 16 blocks to each
 * side is written by the chunk it stands in, which may write into its neighbors. A larger one is
 * written by that chunk and its eight neighbors, each its own part. They all see the land where it
 * stands, so all of them work out the same thing or leave it out.
 */
public final class Grower {
    /** Implemented by every {@link ServerLevel}. */
    public interface Carrier {
        Grower slopBiomes$grower();
    }

    /** The trunk of a large thing keeps so far from the edge of its chunk. */
    static final int CORE = 6;

    /** The land of a biome thins out over so many blocks at its edge. */
    private static final int EDGE = 10;

    /** A trunk doesn't stand over a hole deeper than this. */
    private static final int HOLE = 5;

    private static final int REMEMBERED = 1024;

    private final long seed;
    private final ChunkGenerator generator;
    private final RandomState state;
    private final LevelHeightAccessor heights;
    private final boolean ceiling;
    private final Map<Holder<Biome>, List<Spots>> lands = new LinkedHashMap<>();
    private final Writer.Known known = new Writer.Known();
    private final boolean larges;

    /**
     * What a large thing looks like, for the other chunks that write it. They may be on any thread.
     */
    private record Made(Spot spot, @Nullable Cells cells, int y) {}

    private final Made[] made = new Made[REMEMBERED];
    private final HeightGuess.Memory tops = new HeightGuess.Memory();

    public Grower(ServerLevel level) {
        this(
                level.getSeed(),
                level.getChunkSource().getGenerator(),
                level.getChunkSource().randomState(),
                level,
                level.dimensionType().hasCeiling());
    }

    public Grower(
            long level,
            ChunkGenerator generator,
            RandomState state,
            LevelHeightAccessor heights,
            boolean ceiling) {
        seed = Dice.mix(level);
        this.generator = generator;
        this.state = state;
        this.heights = heights;
        this.ceiling = ceiling;
        boolean some = false;
        for (Holder<Biome> biome : generator.getBiomeSource().possibleBiomes()) {
            OwnBiome own = OwnBiome.of(biome.value()).orElse(null);
            if (own == null || own.things().isEmpty()) {
                continue;
            }
            List<Spots> spots = new ArrayList<>();
            // What needs the most room comes first and chooses its place first.
            List<Kind> kinds = new ArrayList<>(own.things());
            kinds.sort(Comparator.comparing(Kind::room).reversed().thenComparing(Kind::id));
            for (Kind kind : kinds) {
                spots.add(new Spots(kind, seed, own.id().toString().hashCode()));
                known.add(kind.palette());
                some |= kind.large();
            }
            lands.put(biome, List.copyOf(spots));
        }
        larges = some;
    }

    public static Grower of(ServerLevel level) {
        return ((Carrier) level).slopBiomes$grower();
    }

    /** Whether there is anything to do in this level at all. */
    public boolean idle() {
        return lands.isEmpty();
    }

    public boolean ceiling() {
        return ceiling;
    }

    /** Grows what stands in this chunk, and its part of what is large around it. */
    public void grow(WorldGenLevel world, ChunkPos chunk) {
        Region region = new Region(world, chunk.x, chunk.z, 1);
        Set<Holder<Biome>> here = biomes(world, chunk);
        if (!here.isEmpty()) {
            small(world, region, chunk, here);
        }
        if (larges) {
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) {
                    large(world, region, chunk, new ChunkPos(chunk.x + x, chunk.z + z));
                }
            }
        }
    }

    private void small(
            WorldGenLevel world, Region region, ChunkPos chunk, Set<Holder<Biome>> here) {
        List<Spot> found = new ArrayList<>();
        for (Holder<Biome> biome : here) {
            for (Spots spots : lands.get(biome)) {
                if (!spots.kind().large()) {
                    each(
                            spots,
                            chunk,
                            spot -> {
                                BlockPos foot = foot(region, spot);
                                if (foot != null
                                        && biome(world, foot).equals(biome)
                                        && stays(spot, biome)
                                        && !yields(spot, biome)) {
                                    found.add(spot);
                                }
                            });
                }
            }
        }
        if (found.isEmpty()) {
            return;
        }
        Buildings buildings = Buildings.around(world, chunk);
        Writer writer = new Writer(world, region, region::has, known);
        for (Spot spot : found) {
            BlockPos foot = foot(region, spot);
            if (!suits(region, spot.kind().stand(), foot, null) || !firm(world, region, foot)) {
                continue;
            }
            Land land = region.around(foot, null);
            Cells cells = Shapes.make(spot.kind().thing(), spot.seed(), land);
            BoundingBox box = bounds(cells, land, foot);
            if (box != null
                    && !buildings.touch(box)
                    && (spot.kind().thing().trunk().isEmpty() || region.fitsTree(foot, cells))) {
                if (spot.kind().thing().pool().isPresent()) {
                    keepFeet(cells, spot);
                }
                writer.write(cells, spot.kind(), spot.seed(), foot);
            }
        }
    }

    /**
     * Without a note the home chunk is older than what grows here now, and some of the nine may be
     * done already. With one, none of them had grown when it was made, as they need its land for
     * that. So all nine write their part, or none.
     */
    private void large(WorldGenLevel world, Region region, ChunkPos chunk, ChunkPos home) {
        if (BareLand.of(world.getChunk(home.x, home.z)) == null) {
            return;
        }
        for (Holder<Biome> biome : biomes(world, home)) {
            for (Spots spots : lands.get(biome)) {
                if (spots.kind().large()) {
                    each(
                            spots,
                            home,
                            spot -> {
                                Made thing = made(world, region, spot, biome, home);
                                if (thing.cells != null) {
                                    BlockPos foot = new BlockPos(spot.x(), thing.y, spot.z());
                                    // The neighbor on this side writes it, as it sees both land and
                                    // foot.
                                    Writer.Where mine =
                                            (x, z) ->
                                                    writes(home.x, chunk.x, x)
                                                            && writes(home.z, chunk.z, z);
                                    new Writer(world, region, mine, known)
                                            .write(thing.cells, spot.kind(), spot.seed(), foot);
                                }
                            });
                }
            }
        }
    }

    private static boolean writes(int home, int chunk, int target) {
        return home + Math.clamp(target - home, -1, 1) == chunk;
    }

    private Made made(
            WorldGenLevel world, Region region, Spot spot, Holder<Biome> biome, ChunkPos home) {
        int slot = (int) (spot.seed() & REMEMBERED - 1);
        Made before = made[slot];
        if (before != null && before.spot.equals(spot)) {
            return before;
        }
        Made now = make(world, region, spot, biome, home);
        made[slot] = now;
        return now;
    }

    /** Only asks what all nine chunks around it can see alike. */
    private Made make(
            WorldGenLevel world, Region region, Spot spot, Holder<Biome> biome, ChunkPos home) {
        Made nothing = new Made(spot, null, 0);
        BlockPos foot = foot(region, spot);
        if (foot == null
                || !surface(spot.x(), spot.z(), foot.getY()).equals(biome)
                || !stays(spot, biome)
                || yields(spot, biome)
                || !suits(region, spot.kind().stand(), foot, home)) {
            return nothing;
        }
        HeightGuess guess = new HeightGuess(tops, generator, heights, state, ceiling);
        Land land = region.around(foot, guess);
        Cells cells = Shapes.make(spot.kind().thing(), spot.seed(), land);
        BoundingBox box = bounds(cells, land, foot);
        if (box == null || Buildings.seenByAll(world, home).touch(box)) {
            return nothing;
        }
        return new Made(spot, cells, foot.getY());
    }

    /**
     * Puts a thing into land that is there, for those who write one.
     *
     * @return whether there was room
     */
    public static boolean place(ServerLevel level, Kind kind, BlockPos foot, long seed) {
        Region region = new Region(level, foot.getX() >> 4, foot.getZ() >> 4, 2);
        BareLand land = region.at(foot.getX(), foot.getZ());
        int room = land.room(foot.getX(), foot.getY(), foot.getZ());
        if (room < 0) {
            return false;
        }
        BlockPos ground = foot.atY(land.floor(room) + 1);
        Land around = region.around(ground, null);
        Cells cells = Shapes.make(kind.thing(), seed, around);
        if (bounds(cells, around, ground) == null
                || kind.thing().trunk().isPresent() && !region.fitsTree(ground, cells)) {
            return false;
        }
        Writer.Known known = new Writer.Known();
        known.add(kind.palette());
        new Writer(level, region, region::has, known).write(cells, kind, seed, ground);
        return true;
    }

    private static void each(Spots spots, ChunkPos chunk, Consumer<Spot> found) {
        spots.each(
                chunk.getMinBlockX(),
                chunk.getMinBlockZ(),
                chunk.getMaxBlockX(),
                chunk.getMaxBlockZ(),
                found);
    }

    /** The first block above the ground. Null where there is no ground. */
    private static @Nullable BlockPos foot(Region region, Spot spot) {
        BareLand land = region.at(spot.x(), spot.z());
        int rooms = land == null ? 0 : land.rooms(spot.x(), spot.z());
        if (rooms == 0) {
            return null;
        }
        int room = land.nth(spot.x(), spot.z(), (int) (spot.seed() >>> 40) % rooms);
        return new BlockPos(spot.x(), land.floor(room) + 1, spot.z());
    }

    /** Those of ours that this chunk has things for. */
    private Set<Holder<Biome>> biomes(WorldGenLevel world, ChunkPos chunk) {
        Set<Holder<Biome>> found = new LinkedHashSet<>();
        for (LevelChunkSection section : world.getChunk(chunk.x, chunk.z).getSections()) {
            section.getBiomes()
                    .getAll(biome -> {
                        if (lands.containsKey(biome)) {
                            found.add(biome);
                        }
                    });
        }
        return found;
    }

    private static Holder<Biome> biome(WorldGenLevel world, BlockPos pos) {
        return world.getChunk(pos)
                .getNoiseBiome(
                        QuartPos.fromBlock(pos.getX()),
                        QuartPos.fromBlock(pos.getY()),
                        QuartPos.fromBlock(pos.getZ()));
    }

    /** What the map says, also for land that nobody can look at yet. */
    private Holder<Biome> surface(int x, int z, int y) {
        return generator
                .getBiomeSource()
                .getNoiseBiome(
                        QuartPos.fromBlock(x),
                        QuartPos.fromBlock(y),
                        QuartPos.fromBlock(z),
                        state.sampler());
    }

    /** High above everything, where the game's map has the biome of the surface. */
    private int top() {
        return heights.getMaxBuildHeight() - 1;
    }

    /** At the edge of a land fewer and fewer stand, so that it doesn't end like a wall. */
    private boolean stays(Spot spot, Holder<Biome> biome) {
        // Only check for a height limit at the center if the sides would rule it out.
        return enoughSides(
                        spot.chance(),
                        side -> {
                            int x = spot.x() + (side == 0 ? EDGE : side == 1 ? -EDGE : 0);
                            int z = spot.z() + (side == 2 ? EDGE : side == 3 ? -EDGE : 0);
                            return surface(x, z, top()).equals(biome);
                        })
                || !surface(spot.x(), spot.z(), top()).equals(biome);
    }

    /** Stop sampling the map as soon as the remaining sides can't change the result. */
    static boolean enoughSides(double chance, IntPredicate same) {
        int matches = 0;
        for (int side = 0; side < 4; side++) {
            if (chance < (1 + matches) / 5.0) {
                return true;
            }
            if (same.test(side)) {
                matches++;
            }
        }
        return chance < (1 + matches) / 5.0;
    }

    /**
     * Leaves the land around a pool as it is where something else may have its feet. Otherwise it
     * would matter which of the two came first.
     */
    private void keepFeet(Cells cells, Spot pool) {
        int far = pool.kind().reach();
        for (var land : lands.entrySet()) {
            for (Spots spots : land.getValue()) {
                double foot = spots.kind().footing();
                if (foot == 0) {
                    continue;
                }
                int wide = far + (int) Math.ceil(foot);
                spots.each(
                        pool.x() - wide,
                        pool.z() - wide,
                        pool.x() + wide,
                        pool.z() + wide,
                        other -> {
                            // A tree ruled out by spacing cannot stand on the bank.
                            if (!other.equals(pool) && !yields(other, land.getKey())) {
                                cells.keepLand(other.x() - pool.x(), other.z() - pool.z(), foot);
                            }
                        });
            }
        }
    }

    /** Whether something larger is too near, or what it has to be beside is missing. */
    private boolean yields(Spot spot, Holder<Biome> biome) {
        Kind kind = spot.kind();
        List<Spots> all = lands.get(biome);
        int own = 0;
        while (all.get(own).kind() != kind) {
            own++;
        }
        if (kind.stand().beside().isPresent() && !beside(all, kind.stand().beside().get(), spot)) {
            return true;
        }
        if (kind.room() == 0) {
            return false;
        }
        for (int i = 0; i < own; i++) {
            Kind other = all.get(i).kind();
            double least = kind.room() + other.room();
            if (other.room() > 0 && near(all.get(i), spot, least)) {
                return true;
            }
        }
        return false;
    }

    private static boolean near(Spots spots, Spot spot, double least) {
        boolean[] found = new boolean[1];
        int far = (int) Math.ceil(least);
        spots.each(
                spot.x() - far,
                spot.z() - far,
                spot.x() + far,
                spot.z() + far,
                other -> found[0] |= other.far(spot) < least);
        return found[0];
    }

    private static boolean beside(List<Spots> all, Stand.Beside beside, Spot spot) {
        for (Spots spots : all) {
            if (spots.kind().id().equals(beside.thing())) {
                double far = spots.kind().room() + beside.within();
                if (near(spots, spot, far)) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * @param only if not null, water outside of this chunk doesn't count, as not everyone sees it.
     *     The slope is only looked at near by, less than {@link #CORE} away.
     */
    private static boolean suits(
            Region region, Stand stand, BlockPos foot, @Nullable ChunkPos only) {
        int x = foot.getX();
        int z = foot.getZ();
        int lowest = 0;
        int highest = 0;
        for (int dx = -2; dx <= 2; dx += 2) {
            for (int dz = -2; dz <= 2; dz += 2) {
                int floor = region.floor(x + dx, foot.getY(), z + dz);
                int rise = floor == Land.NONE ? -99 : floor + 1 - foot.getY();
                lowest = Math.min(lowest, rise);
                highest = Math.max(highest, rise);
            }
        }
        int slope = highest - lowest;
        return slope >= stand.slope().min()
                && slope <= stand.slope().max()
                && foot.getY() >= stand.height().min()
                && foot.getY() <= stand.height().max()
                && water(region, stand, foot, only);
    }

    private static boolean water(
            Region region, Stand stand, BlockPos foot, @Nullable ChunkPos only) {
        int depth = region.depth(foot.getX(), foot.getY(), foot.getZ());
        if (depth > stand.water().map(Stand.Water::depth).orElse(0.0)) {
            return false;
        }
        int within = stand.water().map(water -> (int) water.within()).orElse(0);
        if (within == 0 || depth > 0) {
            return true;
        }
        for (int dx = -within; dx <= within; dx++) {
            for (int dz = -within; dz <= within; dz++) {
                int x = foot.getX() + dx;
                int z = foot.getZ() + dz;
                if (dx * dx + dz * dz <= within * within
                        && (only == null || only.equals(new ChunkPos(x >> 4, z >> 4)))
                        && region.depth(x, foot.getY(), z) > 0) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Last of all, whether the ground is still as it was: a lake or a path may be there by now. */
    private static boolean firm(WorldGenLevel world, Region region, BlockPos foot) {
        if (region.touched(foot.getX(), foot.getY(), foot.getZ())) {
            // Only something of ours that happened to be first.
            return true;
        }
        BlockState ground = world.getBlockState(foot.below());
        return BareLand.solid(ground)
                && !ground.is(Blocks.DIRT_PATH)
                && !ground.is(BlockTags.FEATURES_CANNOT_REPLACE)
                && !ground.is(BlockTags.PLANKS)
                && !ground.is(BlockTags.STAIRS)
                && !ground.is(BlockTags.SLABS);
    }

    /** Includes the feet that Writer extends into the ground. Null over a hole. */
    private static @Nullable BoundingBox bounds(@Nullable Cells cells, Land land, BlockPos foot) {
        if (cells == null) {
            return null;
        }
        int[] ends = new int[6];
        boolean[] hole = new boolean[1];
        cells.each((x, y, z, cell) -> {
            if (Cells.foot(cell)) {
                int floor = land.at(x, z);
                hole[0] |= floor == Land.NONE || y - floor > HOLE + 1;
                ends[1] = Math.min(ends[1], floor - 1);
            }
            ends[0] = Math.min(ends[0], x);
            ends[1] = Math.min(ends[1], y);
            ends[2] = Math.min(ends[2], z);
            ends[3] = Math.max(ends[3], x);
            ends[4] = Math.max(ends[4], y);
            ends[5] = Math.max(ends[5], z);
        });
        if (hole[0]) {
            return null;
        }
        return new BoundingBox(
                foot.getX() + ends[0],
                foot.getY() + ends[1],
                foot.getZ() + ends[2],
                foot.getX() + ends[3],
                foot.getY() + ends[4],
                foot.getZ() + ends[5]);
    }
}
