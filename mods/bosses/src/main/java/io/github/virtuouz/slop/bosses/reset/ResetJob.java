package io.github.virtuouz.slop.bosses.reset;

import com.google.gson.JsonParser;
import io.github.virtuouz.slop.bosses.placed.PlacedBlocks;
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
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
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
    private final ResetMode mode;
    private final List<String> staysNames;
    private final BlockSet stays;
    private final List<ArenaPlace.Test> belongs = new ArrayList<>();
    private final List<ArenaPlace.Test> belongingEntities = new ArrayList<>();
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
    private long containers;
    private long stacks;
    private int notLoaded;
    private int ticks;
    private long totalNanos;
    private long maxTickNanos;
    private int stackQuota;

    ResetJob(
            ServerLevel level,
            ArenaArea area,
            ResetMode mode,
            List<String> staysNames,
            LongLinkedOpenHashSet targets,
            int notLoaded,
            Sweep sweep,
            boolean dry) {
        this.level = level;
        this.area = area;
        this.mode = mode;
        this.staysNames = staysNames;
        this.stays = BlockSet.parse(staysNames, "always_stays");
        this.targets = targets;
        this.notLoaded = notLoaded;
        this.sweep = sweep;
        this.dry = dry;
        stays.checkTags("always_stays");
        for (ArenaArea.BlockRule rule : area.belongs) {
            rule.blocks().checkTags(area.id() + ".belongs");
            belongs.add(rule.where() == null ? null : rule.where().in(level));
        }
        for (ArenaArea.EntityRule rule : area.belongingEntities) {
            belongingEntities.add(rule.where() == null ? null : rule.where().in(level));
        }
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
        stackQuota = maxStacks;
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
        if (stays.matches(state)) {
            return false;
        }
        if (pass == 0 && !dry && sweep.last().filter(state::is).isPresent()) {
            return false;
        }
        if (PlacedBlocks.isPlaced(chunk, pos)) {
            return true;
        }
        if (mode != ResetMode.EVERYTHING) {
            return false;
        }
        for (int i = 0; i < area.belongs.size(); i++) {
            ArenaPlace.Test where = belongs.get(i);
            if (area.belongs.get(i).blocks().matches(state)
                    && (where == null || where.contains(pos.getX(), pos.getY(), pos.getZ()))) {
                return false;
            }
        }
        return true;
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
            if (stays.matches(otherState)) {
                return true;
            }
        }
        if (dry) {
            count(state);
            countContents(pos);
            return true;
        }
        // A double chest goes at once, so both are emptied first.
        if (!empty(pos, state) || other != null && !empty(other, otherState)) {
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

    private void countContents(BlockPos pos) {
        BlockEntity found = level.getBlockEntity(pos);
        long held = 0;
        if (found instanceof Container container) {
            for (int slot = 0; slot < container.getContainerSize(); slot++) {
                held += container.getItem(slot).isEmpty() ? 0 : 1;
            }
            // Keeps them, and drops as one.
            if (found instanceof ShulkerBoxBlockEntity) {
                held = Math.min(held, 1);
            }
            containers++;
        } else if (found instanceof LecternBlockEntity lectern) {
            held = lectern.getBook().isEmpty() ? 0 : 1;
            containers++;
        } else if (found instanceof CampfireBlockEntity campfire) {
            held = campfire.getItems().stream().filter(stack -> !stack.isEmpty()).count();
            containers++;
        }
        stacks += held;
    }

    /**
     * Drops what a block holds, as far as this tick's share goes. What has dropped is no longer in
     * the block, so it can't drop twice.
     */
    private boolean empty(BlockPos pos, BlockState state) {
        BlockEntity found = level.getBlockEntity(pos);
        if (found == null) {
            return true;
        }
        Vec3 at = Vec3.atCenterOf(pos);
        boolean holds = false;
        if (found instanceof ShulkerBoxBlockEntity box) {
            if (!box.isEmpty()) {
                if (stackQuota == 0) {
                    return false;
                }
                Block.getDrops(state, level, pos, box).forEach(stack -> drop(at, stack));
                box.clearContent();
                holds = true;
            }
        } else if (found instanceof Container container) {
            for (int slot = 0; slot < container.getContainerSize(); slot++) {
                if (!container.getItem(slot).isEmpty()) {
                    if (stackQuota == 0) {
                        container.setChanged();
                        return false;
                    }
                    drop(at, container.removeItemNoUpdate(slot));
                    holds = true;
                }
            }
        } else if (found instanceof LecternBlockEntity lectern) {
            if (!lectern.getBook().isEmpty()) {
                if (stackQuota == 0) {
                    return false;
                }
                drop(at, lectern.getBook().copy());
                lectern.clearContent();
                LecternBlock.resetBookState(null, level, pos, level.getBlockState(pos), false);
                holds = true;
            }
        } else if (found instanceof CampfireBlockEntity campfire) {
            List<ItemStack> items = campfire.getItems();
            for (int slot = 0; slot < items.size(); slot++) {
                if (!items.get(slot).isEmpty()) {
                    if (stackQuota == 0) {
                        return false;
                    }
                    drop(at, items.set(slot, ItemStack.EMPTY));
                    holds = true;
                }
            }
        }
        if (holds) {
            found.setChanged();
            containers++;
        }
        return true;
    }

    private void drop(Vec3 at, ItemStack stack) {
        if (!stack.isEmpty()) {
            ItemEntity item = new ItemEntity(level, at.x, at.y, at.z, stack, 0, 0, 0);
            item.setDefaultPickUpDelay();
            level.addFreshEntity(item);
            stackQuota--;
            stacks++;
        }
    }

    private boolean belongs(Entity entity) {
        BlockPos pos = entity.blockPosition();
        for (int i = 0; i < area.belongingEntities.size(); i++) {
            ArenaPlace.Test where = belongingEntities.get(i);
            if (area.belongingEntities.get(i).entity() == entity.getType()
                    && (where == null || where.contains(pos.getX(), pos.getY(), pos.getZ()))) {
                return true;
            }
        }
        return false;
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
                                    && area.removesEntities.contains(entity.getType())
                                    && pos.getX() >= tile.x() - beside
                                    && pos.getX() < tile.x() + TILE + beside
                                    && pos.getZ() >= tile.z() - beside
                                    && pos.getZ() < tile.z() + TILE + beside
                                    && area.contains(pos.getX(), pos.getY(), pos.getZ())
                                    && targets.contains(ChunkPos.asLong(pos))
                                    && !belongs(entity);
                        });
        for (Entity entity : found) {
            if (dry) {
                countContents(entity);
            } else if (!empty(entity)) {
                return false;
            } else {
                entity.ejectPassengers();
                entity.discard();
            }
            entities.merge(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()), 1L, Long::sum);
        }
        return true;
    }

    private void countContents(Entity entity) {
        if (entity instanceof Container container) {
            containers++;
            for (int slot = 0; slot < container.getContainerSize(); slot++) {
                stacks += container.getItem(slot).isEmpty() ? 0 : 1;
            }
        } else if (entity instanceof ArmorStand stand) {
            for (EquipmentSlot slot : EquipmentSlot.values()) {
                stacks += stand.getItemBySlot(slot).isEmpty() ? 0 : 1;
            }
        } else if (entity instanceof ItemFrame frame && !frame.getItem().isEmpty()) {
            stacks++;
        }
    }

    private boolean empty(Entity entity) {
        if (entity instanceof Container container) {
            for (int slot = 0; slot < container.getContainerSize(); slot++) {
                if (!container.getItem(slot).isEmpty()) {
                    if (stackQuota == 0) {
                        return false;
                    }
                    drop(entity.position(), container.removeItemNoUpdate(slot));
                }
            }
            containers++;
        } else if (entity instanceof ArmorStand stand) {
            for (EquipmentSlot slot : EquipmentSlot.values()) {
                ItemStack worn = stand.getItemBySlot(slot);
                if (!worn.isEmpty()) {
                    if (stackQuota == 0) {
                        return false;
                    }
                    stand.setItemSlot(slot, ItemStack.EMPTY);
                    drop(entity.position(), worn);
                }
            }
        } else if (entity instanceof ItemFrame frame && !frame.getItem().isEmpty()) {
            if (stackQuota == 0) {
                return false;
            }
            ItemStack shown = frame.getItem().copy();
            frame.setItem(ItemStack.EMPTY);
            drop(entity.position(), shown);
        }
        return true;
    }

    ResetReport report() {
        return new ResetReport(
                area.id(),
                mode,
                new TreeMap<>(blocks),
                new TreeMap<>(entities),
                containers,
                stacks,
                targets.size(),
                notLoaded,
                givenUp.size(),
                ticks,
                totalNanos,
                maxTickNanos);
    }

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putString("area", area.id().toString());
        tag.putString("rules", area.json());
        tag.putString("mode", mode.getSerializedName());
        ListTag names = new ListTag();
        staysNames.forEach(name -> names.add(StringTag.valueOf(name)));
        tag.put("stays", names);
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
        tag.putLong("containers", containers);
        tag.putLong("stacks", stacks);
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
        ArenaArea area =
                ArenaArea.parse(
                        ResourceLocation.parse(tag.getString("area")),
                        JsonParser.parseString(tag.getString("rules")));
        ResetMode mode = null;
        for (ResetMode value : ResetMode.values()) {
            if (value.getSerializedName().equals(tag.getString("mode"))) {
                mode = value;
            }
        }
        if (mode == null || mode == ResetMode.OFF) {
            throw new IllegalStateException("unknown mode " + tag.getString("mode"));
        }
        List<Vec3> path = new ArrayList<>();
        for (Tag entry : tag.getList("path", Tag.TAG_COMPOUND)) {
            CompoundTag at = (CompoundTag) entry;
            path.add(new Vec3(at.getDouble("x"), at.getDouble("y"), at.getDouble("z")));
        }
        ResetJob job =
                new ResetJob(
                        level,
                        area,
                        mode,
                        tag.getList("stays", Tag.TAG_STRING).stream()
                                .map(Tag::getAsString)
                                .toList(),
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
        job.containers = tag.getLong("containers");
        job.stacks = tag.getLong("stacks");
        job.ticks = tag.getInt("ticks");
        return job;
    }
}
