package io.github.virtuouz.slop.bosses.reset;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.LongSupplier;
import java.util.function.UnaryOperator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.piston.PistonHeadBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * One walk through an area, piece by piece: a preview only counts, a reset removes. The pieces are
 * squares of 4 by 4 columns, ordered along the sweep.
 *
 * <p>Nothing here waits to be done later: items leave a container only when they drop, and what is
 * already gone is simply not found again. So going over a piece twice does no harm, which is what
 * makes a restart safe.
 */
final class ResetJob {
    private static final int TILE = 4;

    /** Without neighbor updates, so that nothing drops, falls or breaks in answer. */
    private static final int REMOVE =
            Block.UPDATE_CLIENTS
                    | Block.UPDATE_KNOWN_SHAPE
                    | Block.UPDATE_SUPPRESS_DROPS
                    | Block.UPDATE_MOVE_BY_PISTON;

    /** How long players can be in the dimension before an unloaded chunk is given up. */
    private static final int GIVE_UP_TICKS = 20 * 60;

    /** Tells the nanoseconds that a tick's share of the work is measured by. */
    static LongSupplier clock = System::nanoTime;

    private record Tile(int x, int z, double along, double away) {
        long chunk() {
            return ChunkPos.asLong(x >> 4, z >> 4);
        }
    }

    private final ServerLevel level;
    private final ArenaArea area;
    private final ArenaRules rules;
    private final boolean dry;
    private final Sweep sweep;
    private final LongLinkedOpenHashSet targets;
    private final List<Tile> tiles = new ArrayList<>();

    // The second pass catches what moved into pieces the first had left, and what goes last.
    private int pass;
    private int cursor;
    private final IntArrayList deferred = new IntArrayList();
    private int current = -1;
    private int layer;
    private int cell;
    private boolean entitiesDone;
    private int waited;
    private boolean waiting;
    private boolean finished;

    private final Map<ResourceLocation, Long> blocks = new TreeMap<>();
    private final Map<ResourceLocation, Long> entities = new TreeMap<>();
    private final LongOpenHashSet givenUp = new LongOpenHashSet();
    private final Contents contents;
    private int notLoaded;
    private int ticks;
    private long totalNanos;
    private long maxTickNanos;

    ResetJob(
            ServerLevel level,
            ArenaRules rules,
            LongLinkedOpenHashSet targets,
            int notLoaded,
            Sweep sweep,
            boolean dry) {
        this.level = level;
        this.rules = rules;
        area = rules.area();
        contents = new Contents(level, UnaryOperator.identity());
        this.targets = targets;
        this.notLoaded = notLoaded;
        this.sweep = sweep;
        this.dry = dry;
        for (long chunk : targets) {
            tilesOf(new ChunkPos(chunk));
        }
        tiles.sort(
                Comparator.comparingDouble(Tile::along)
                        .thenComparingDouble(Tile::away)
                        .thenComparingInt(Tile::x)
                        .thenComparingInt(Tile::z));
    }

    private void tilesOf(ChunkPos chunk) {
        for (int x = chunk.getMinBlockX(); x <= chunk.getMaxBlockX(); x += TILE) {
            for (int z = chunk.getMinBlockZ(); z <= chunk.getMaxBlockZ(); z += TILE) {
                if (area.covers(
                        Math.clamp(area.centerX, x, x + TILE - 1),
                        Math.clamp(area.centerZ, z, z + TILE - 1))) {
                    double[] place = sweep.place(x + TILE / 2.0, z + TILE / 2.0);
                    tiles.add(new Tile(x, z, place[0], place[1]));
                }
            }
        }
    }

    /** Whether blocks and entities of a chunk are there. Nothing is loaded by asking. */
    static boolean ready(ServerLevel level, long chunk) {
        return level.getChunkSource().getChunkNow(ChunkPos.getX(chunk), ChunkPos.getZ(chunk))
                        != null
                && level.areEntitiesLoaded(chunk);
    }

    ServerLevel level() {
        return level;
    }

    boolean finished() {
        return finished;
    }

    /** Whether fluids in the reset's way should stay where they are for now. */
    boolean holdsFluids(BlockPos pos) {
        return !dry
                && !finished
                && !waiting
                && area.contains(pos.getX(), pos.getY(), pos.getZ())
                && targets.contains(ChunkPos.asLong(pos));
    }

    void tick(double millis, int maxStacks) {
        long start = clock.getAsLong();
        long deadline = start + (long) (millis * 1_000_000);
        contents.allow(maxStacks);
        ticks++;
        waiting = false;
        PathNotices.afterwards(level, () -> walk(deadline));
        long took = clock.getAsLong() - start;
        totalNanos += took;
        maxTickNanos = Math.max(maxTickNanos, took);
    }

    private void walk(long deadline) {
        while (!finished && clock.getAsLong() < deadline) {
            if (current < 0 && !next()) {
                break;
            }
            Tile tile = tiles.get(current);
            if (!ready(level, tile.chunk())) {
                deferred.add(current);
                current = -1;
            } else if (work(tile, deadline)) {
                current = -1;
            } else {
                break;
            }
        }
    }

    private void begin(int tile) {
        current = tile;
        layer = Math.min(area.maxY, level.getMaxBuildHeight() - 1);
        cell = 0;
        entitiesDone = false;
    }

    /** Takes the next piece. False if there is nothing to do in this tick. */
    private boolean next() {
        if (cursor < tiles.size()) {
            double front =
                    sweep.blocksPerSecond() == 0
                            ? Double.MAX_VALUE
                            : ticks * sweep.blocksPerSecond() / 20;
            if (tiles.get(cursor).along() > front) {
                return false;
            }
            begin(cursor++);
            return true;
        }
        if (!deferred.isEmpty()) {
            for (int i = 0; i < deferred.size(); i++) {
                if (ready(level, tiles.get(deferred.getInt(i)).chunk())) {
                    waited = 0;
                    begin(deferred.removeInt(i));
                    return true;
                }
            }
            waiting = true;
            // Nobody there: after a restart, or when all have left, it waits for them.
            if (!level.players().isEmpty() && ++waited >= GIVE_UP_TICKS) {
                deferred.forEach(i -> givenUp.add(tiles.get(i).chunk()));
                deferred.clear();
            }
            return false;
        }
        if (pass == 0 && !dry) {
            pass = 1;
            cursor = 0;
        } else {
            finished = true;
        }
        return false;
    }

    /** False if the piece isn't done: out of time, or enough items dropped for one tick. */
    private boolean work(Tile tile, long deadline) {
        LevelChunk chunk = level.getChunk(tile.x() >> 4, tile.z() >> 4);
        if (!entitiesDone) {
            if (!removeEntities(tile)) {
                return false;
            }
            entitiesDone = true;
        }
        int bottom = Math.max(area.minY, level.getMinBuildHeight());
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        while (layer >= bottom) {
            LevelChunkSection section = chunk.getSection(level.getSectionIndex(layer));
            if (section.hasOnlyAir()) {
                layer = (layer & ~15) - 1;
                cell = 0;
                continue;
            }
            while (cell < TILE * TILE) {
                pos.set(tile.x() + cell % TILE, layer, tile.z() + cell / TILE);
                BlockState state = chunk.getBlockState(pos);
                if (!state.isAir() && area.covers(pos.getX(), pos.getZ())) {
                    if (!clear(chunk, pos.immutable(), state)) {
                        return false;
                    }
                    if (clock.getAsLong() >= deadline) {
                        cell++;
                        return false;
                    }
                }
                cell++;
            }
            cell = 0;
            layer--;
            if (clock.getAsLong() >= deadline) {
                return false;
            }
        }
        return true;
    }

    private boolean goes(LevelChunk chunk, BlockPos pos, BlockState state) {
        if (pass == 0 && !dry && sweep.last().filter(state::is).isPresent()) {
            return false;
        }
        return rules.goes(chunk, pos, state);
    }

    /** The other half of a door, bed, tall plant, double chest or extended piston, or null. */
    private BlockPos otherHalf(BlockPos pos, BlockState state) {
        Block block = state.getBlock();
        Direction way = null;
        if (state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) {
            way =
                    state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.LOWER
                            ? Direction.UP
                            : Direction.DOWN;
        } else if (block instanceof ChestBlock
                && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
            way = ChestBlock.getConnectedDirection(state);
        } else if (block instanceof BedBlock) {
            way = BedBlock.getConnectedDirection(state);
        } else if (block instanceof PistonHeadBlock) {
            way = state.getValue(PistonHeadBlock.FACING).getOpposite();
        } else if (block instanceof PistonBaseBlock && state.getValue(PistonBaseBlock.EXTENDED)) {
            way = state.getValue(PistonBaseBlock.FACING);
        }
        if (way == null) {
            return null;
        }
        BlockPos other = pos.relative(way);
        // Its chunk may not be loaded; the caller keeps both halves then.
        if (!ready(level, ChunkPos.asLong(other))) {
            return other;
        }
        BlockState there = level.getBlockState(other);
        boolean half =
                block instanceof PistonHeadBlock
                        ? there.getBlock() instanceof PistonBaseBlock
                        : block instanceof PistonBaseBlock
                                ? there.getBlock() instanceof PistonHeadBlock
                                : there.is(block);
        return half ? other : null;
    }

    /** Removes or counts one block. False if its contents have to wait for the next tick. */
    private boolean clear(LevelChunk chunk, BlockPos pos, BlockState state) {
        if (!goes(chunk, pos, state)) {
            return true;
        }
        BlockPos other = otherHalf(pos, state);
        BlockState otherState = null;
        if (other != null) {
            // Both or neither, and never one outside the area.
            if (!area.contains(other.getX(), other.getY(), other.getZ())
                    || !targets.contains(ChunkPos.asLong(other))
                    || !ready(level, ChunkPos.asLong(other))) {
                return true;
            }
            otherState = level.getBlockState(other);
            if (rules.stays(otherState)) {
                return true;
            }
        }
        if (dry) {
            count(state);
            contents.count(pos);
            return true;
        }
        // A double chest goes at once, so both are emptied first.
        if (!contents.empty(pos, state) || other != null && !contents.empty(other, otherState)) {
            return false;
        }
        if (other == null) {
            remove(pos, state);
        } else if (state.getBlock() instanceof PistonHeadBlock) {
            // A head that goes first would break its piston into an item.
            remove(other, otherState);
            remove(pos, state);
        } else {
            remove(pos, state);
            remove(other, otherState);
        }
        return true;
    }

    private void remove(BlockPos pos, BlockState state) {
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), REMOVE);
        count(state);
    }

    private void count(BlockState state) {
        blocks.merge(BuiltInRegistries.BLOCK.getKey(state.getBlock()), 1L, Long::sum);
    }

    /** Before the blocks, or what hangs on them would break into items. */
    private boolean removeEntities(Tile tile) {
        // A reset looks one column further, for what hangs on this piece from beside it.
        int beside = dry ? 0 : 1;
        AABB around =
                new AABB(
                        tile.x() - beside,
                        area.minY,
                        tile.z() - beside,
                        tile.x() + TILE + beside,
                        area.maxY + 1,
                        tile.z() + TILE + beside);
        List<Entity> found =
                level.getEntities(
                        (Entity) null,
                        around,
                        entity -> {
                            BlockPos pos = entity.blockPosition();
                            return !entity.isRemoved()
                                    && rules.goes(entity)
                                    && pos.getX() >= tile.x() - beside
                                    && pos.getX() < tile.x() + TILE + beside
                                    && pos.getZ() >= tile.z() - beside
                                    && pos.getZ() < tile.z() + TILE + beside
                                    && area.contains(pos.getX(), pos.getY(), pos.getZ())
                                    && targets.contains(ChunkPos.asLong(pos));
                        });
        for (Entity entity : found) {
            if (dry) {
                contents.count(entity);
            } else if (!contents.empty(entity)) {
                return false;
            } else {
                entity.ejectPassengers();
                entity.discard();
            }
            entities.merge(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()), 1L, Long::sum);
        }
        return true;
    }

    ResetReport report() {
        return new ResetReport(
                area.id(),
                rules.mode(),
                new TreeMap<>(blocks),
                new TreeMap<>(entities),
                contents.containers,
                contents.stacks,
                targets.size(),
                notLoaded,
                givenUp.size(),
                ticks,
                totalNanos,
                maxTickNanos);
    }

    CompoundTag save() {
        CompoundTag tag = rules.save();
        tag.putLongArray("chunks", targets.toLongArray());
        ListTag path = new ListTag();
        for (Vec3 point : sweep.path()) {
            CompoundTag at = new CompoundTag();
            at.putDouble("x", point.x);
            at.putDouble("y", point.y);
            at.putDouble("z", point.z);
            path.add(at);
        }
        tag.put("path", path);
        tag.putDouble("speed", sweep.blocksPerSecond());
        sweep.last().ifPresent(last -> tag.putString("last", last.location().toString()));
        tag.putInt("pass", pass);
        // A piece that is half done is done again.
        tag.putInt("cursor", cursor);
        IntArrayList left = new IntArrayList(deferred);
        if (current >= 0) {
            left.add(current);
        }
        tag.putIntArray("deferred", left.toIntArray());
        tag.put("blocks", save(blocks));
        tag.put("entities", save(entities));
        tag.putLongArray("given_up", new LongArrayList(givenUp).toLongArray());
        tag.putLong("containers", contents.containers);
        tag.putLong("stacks", contents.stacks);
        tag.putInt("not_loaded", notLoaded);
        tag.putInt("ticks", ticks);
        return tag;
    }

    private static CompoundTag save(Map<ResourceLocation, Long> counts) {
        CompoundTag tag = new CompoundTag();
        counts.forEach((id, count) -> tag.putLong(id.toString(), count));
        return tag;
    }

    private static void load(CompoundTag tag, Map<ResourceLocation, Long> counts) {
        tag.getAllKeys().forEach(key -> counts.put(ResourceLocation.parse(key), tag.getLong(key)));
    }

    /**
     * @throws RuntimeException if the saved rules can no longer be read, such as after a block's
     *     mod was removed
     */
    static ResetJob load(ServerLevel level, CompoundTag tag) {
        ArenaRules rules = ArenaRules.load(level, tag);
        if (rules.off()) {
            throw new IllegalStateException("a reset with mode off");
        }
        List<Vec3> path = new ArrayList<>();
        for (Tag entry : tag.getList("path", Tag.TAG_COMPOUND)) {
            CompoundTag at = (CompoundTag) entry;
            path.add(new Vec3(at.getDouble("x"), at.getDouble("y"), at.getDouble("z")));
        }
        ResetJob job =
                new ResetJob(
                        level,
                        rules,
                        new LongLinkedOpenHashSet(tag.getLongArray("chunks")),
                        tag.getInt("not_loaded"),
                        new Sweep(
                                path,
                                tag.getDouble("speed"),
                                Optional.of(tag.getString("last"))
                                        .filter(name -> !name.isEmpty())
                                        .map(ResourceLocation::parse)
                                        .map(name -> TagKey.create(Registries.BLOCK, name))),
                        false);
        job.pass = tag.getInt("pass");
        job.cursor = tag.getInt("cursor");
        job.deferred.addElements(0, tag.getIntArray("deferred"));
        load(tag.getCompound("blocks"), job.blocks);
        load(tag.getCompound("entities"), job.entities);
        for (long chunk : tag.getLongArray("given_up")) {
            job.givenUp.add(chunk);
        }
        job.contents.containers = tag.getLong("containers");
        job.contents.stacks = tag.getLong("stacks");
        job.ticks = tag.getInt("ticks");
        return job;
    }
}
