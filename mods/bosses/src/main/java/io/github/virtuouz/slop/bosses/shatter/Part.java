package io.github.virtuouz.slop.bosses.shatter;

import io.github.virtuouz.slop.bosses.ExitPortal;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.net.ShakeMessage;
import io.github.virtuouz.slop.bosses.reset.ArenaReset;
import io.github.virtuouz.slop.bosses.reset.ArenaRules;
import io.github.virtuouz.slop.bosses.reset.Contents;
import io.github.virtuouz.slop.bosses.reset.PathNotices;
import io.github.virtuouz.slop.bosses.shatter.BreakMessages.Piece;
import io.github.virtuouz.slop.bosses.shatter.Things.Held;
import io.github.virtuouz.slop.bosses.shatter.Tiles.Tile;
import io.github.virtuouz.slop.core.api.placed.PlacedBlocks;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.vehicle.ContainerEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Fallable;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * One part of a dimension's arena, from the warning until it has grown back and is safely saved.
 *
 * <p>What stands there is written to files of its own before the first block goes. A chunk carries
 * a mark from the moment of the blow until it is whole again, and the game saves that mark together
 * with the chunk's blocks. So whatever a crash leaves on the disk, each chunk itself says whether
 * it still has to be mended, and one that doesn't is left alone.
 *
 * <p>Whatever players take out of it in between is taken off the list, and no chunk is saved before
 * that is on the disk. The files go once the disk has been read again and lacks nothing.
 */
final class Part {
    enum Stage {
        /** Players are warned, and what stands there is written down. */
        WARNING,
        BREAKING,
        BROKEN,
        RESTORING,
        /** Whole again. The files stay until the game has saved that. */
        SAVING,
        GONE
    }

    // How far around one spot those are spread who are brought there.
    private static final int SPREAD = 4;
    // At so many places round the middle ground is looked for.
    private static final int TURNS = 8;

    private static final BlockState AIR = Blocks.AIR.defaultBlockState();

    /** Without neighbor updates, so that nothing drops, falls or breaks in answer. */
    private static final int SILENTLY =
            Block.UPDATE_CLIENTS
                    | Block.UPDATE_KNOWN_SHAPE
                    | Block.UPDATE_SUPPRESS_DROPS
                    | Block.UPDATE_MOVE_BY_PISTON;

    // How often players' games hear where the wave is. Between, they go on by themselves.
    private static final int TELL_AGAIN = 5;
    // Blocks fly near players only.
    private static final double PIECES_NEAR = 72;
    private static final int PIECES_PER_TICK = 40;
    // How long before its place is filled a piece sets out to it.
    private static final int RISE_TICKS = 24;

    private final ServerLevel level;
    private final Vault vault;
    private final UUID id;
    private final BreakShape shape;
    private final ArenaRules rules;
    private final boolean clearsBuilt;
    private final Vec3 blow;
    private final List<BreakShape> others;
    private final List<Tower> towers;
    private final HeldChunks chunks;
    private final Contents contents;

    /** Whether it is a preview, which looks, marks the ground and changes nothing. */
    private final boolean dry;

    /** What comes back at a place instead of what was written down first. */
    private record Change(BlockState was, BlockState state, boolean placed) {}

    /** What the disk has to be told before a chunk, or its entities, are saved. */
    private record Note(ChunkPos chunk, boolean entities) {}

    /** Somebody's animal over missing ground, held there until it can be put somewhere. */
    private record Stray(Entity entity, Vec3 at) {}

    private Stage stage = Stage.WARNING;
    private Land land = new Land();
    private Things things = new Things();
    private final Set<UUID> told = new HashSet<>();
    private int age;

    // While it is read.
    private int chunk;
    private int section;
    @Nullable private CompletableFuture<Void> writing;
    // It had only just grown back when it was to break again, and the disk may not know that yet.
    private boolean again;
    // With whom it goes, if not alone, and whether it could now.
    @Nullable private JointBreak joint;
    private boolean ready;
    // That earlier time, as long as the files are still its own.
    @Nullable private Part earlier;

    // While it goes or comes back.
    private List<Tile> tiles = List.of();
    // Both orders of them, made beside the writing: that takes too long for a tick.
    private List<Tile> outward = List.of();
    private List<Tile> back = List.of();
    private int cursor;
    private int announced;
    private int layer;
    private int cell;
    private int pass;
    private int since;
    private final Long2IntOpenHashMap left = new Long2IntOpenHashMap();
    private final List<Piece> pieces = new ArrayList<>();
    private final Set<Tower> fallen = new HashSet<>();

    // What has changed since the ground was written down, for a file of its own.
    private UUID run = UUID.randomUUID();
    private final Set<BlockPos> touched = new HashSet<>();
    private final Map<BlockPos, Change> changes = new HashMap<>();
    private final Set<UUID> gone = new HashSet<>();
    private final Map<UUID, ChunkPos> seen = new HashMap<>();
    // Saved with the player who rides it, and not in any chunk.
    private final Set<UUID> carried = new HashSet<>();
    private boolean unwritten;
    // Nothing that is saved later may bring the disk to it.
    private boolean urgent;
    // Names of blocks that somebody has said not to wait for.
    private final Set<String> givenUp = new HashSet<>();
    private final Set<Note> notes = new HashSet<>();
    private final Set<Note> beingWritten = new HashSet<>();
    @Nullable private CompletableFuture<Void> noting;
    private long notBefore;
    private int written;
    private int waitedFor;
    private long longestWait;
    // Whether what happens to blocks and entities now is its own doing.
    private boolean working;
    private final List<Entity> stale = new ArrayList<>();

    // Animals and others that don't fall with the ground.
    private final HeldChunks landing;
    private final List<Stray> strays = new ArrayList<>();
    private final Set<UUID> rescued = new HashSet<>();
    private final Set<UUID> justRescued = new HashSet<>();
    private final Set<ChunkPos> cameFrom = new HashSet<>();

    // While the game saves it.
    @Nullable private CompletableFuture<Boolean> checking;
    // Something could be neither put back nor written elsewhere.
    private boolean lacking;

    private long changed;
    private int ticks;
    private long longest;
    private long total;

    Part(
            ServerLevel level,
            BreakShape shape,
            ArenaRules rules,
            boolean clearsBuilt,
            Vec3 blow,
            List<BreakShape> others,
            @Nullable Part before,
            boolean dry) {
        // With the same name, so that what is saved now also mends a chunk that the disk still has
        // as it was the last time.
        this(
                level,
                before == null ? UUID.randomUUID() : before.id,
                shape,
                rules,
                clearsBuilt,
                blow,
                others,
                dry);
        if (before != null) {
            again = true;
            earlier = before;
        }
    }

    private Part(
            ServerLevel level,
            UUID id,
            BreakShape shape,
            ArenaRules rules,
            boolean clearsBuilt,
            Vec3 blow,
            List<BreakShape> others,
            boolean dry) {
        this.level = level;
        this.id = id;
        this.shape = shape;
        this.rules = rules;
        this.clearsBuilt = clearsBuilt;
        this.blow = blow;
        this.others = List.copyOf(others);
        towers = Tower.in(level, shape);
        this.dry = dry;
        vault = Vault.of(level, shape.id());
        chunks = new HeldChunks(level, shape.chunks());
        landing = new HeldChunks(level, landing(shape));
        contents = new Contents(level, this::safe);
    }

    // What others ask.

    Stage stage() {
        return stage;
    }

    BreakShape shape() {
        return shape;
    }

    boolean dry() {
        return dry;
    }

    /** Doesn't break by itself any more, but with others. */
    void join(JointBreak with) {
        joint = with;
    }

    /** Whether its wave is still running and hasn't come this far. */
    boolean isBehind(int ticks) {
        return stage == Stage.WARNING || stage == Stage.BREAKING && since < ticks;
    }

    /** Whether it is written down and only waits for the blow, or has fallen already. */
    boolean isReady() {
        return stage == Stage.WARNING ? ready : isOpen();
    }

    /** Whether ground of it is missing, from the blow until it has grown back. */
    boolean isMissing() {
        return isOpen() && stage != Stage.WARNING;
    }

    /** Whether some of it is missing, or will be. */
    boolean isOpen() {
        return !dry && stage != Stage.SAVING && stage != Stage.GONE;
    }

    /** Whether its files are needed for longer, as not all of it could be put back. */
    boolean isKept() {
        return lacking || !land.strange().isEmpty();
    }

    /** Whether the ground there has gone and isn't back yet. */
    boolean lacks(BlockPos pos) {
        return !dry
                && stage != Stage.WARNING
                && mine(pos)
                && (isOpen() || lacks(new ChunkPos(pos)));
    }

    /** What the chunk itself says, or the disk while it isn't loaded. */
    private boolean lacks(ChunkPos at) {
        LevelChunk in = level.getChunkSource().getChunkNow(at.x, at.z);
        if (in != null) {
            return BreakMarks.has(in, id);
        }
        try {
            return BreakMarks.has(SavedToDisk.chunk(level, at), id);
        } catch (RuntimeException e) {
            // Whatever is wrong with it, the files are still needed.
            SlopBosses.LOGGER.error("Can't read chunk {}", at, e);
            return true;
        }
    }

    /** Whether the wave has run through all of it. */
    boolean isBroken() {
        return stage == Stage.BROKEN;
    }

    boolean counted() {
        return chunk >= chunks.all().size();
    }

    IslandBreaks.Report report() {
        return new IslandBreaks.Report(
                shape.id(),
                stage.name().toLowerCase(Locale.ROOT),
                land.blocks(),
                things.blocks().size(),
                things.entities().size(),
                changed,
                ticks,
                total,
                longest);
    }

    /** Whether a fluid there should stay as it is while the ground grows around it. */
    boolean holdsFluids(BlockPos pos) {
        return (stage == Stage.RESTORING || stage == Stage.BREAKING) && mine(pos);
    }

    /** Not what lies in a part that had gone before this one: that one brings it back. */
    private boolean mine(int x, int y, int z) {
        if (!shape.contains(x, y, z)) {
            return false;
        }
        for (BreakShape other : others) {
            if (other.contains(x, y, z)) {
                return false;
            }
        }
        return true;
    }

    private boolean mine(BlockPos pos) {
        return mine(pos.getX(), pos.getY(), pos.getZ());
    }

    private static List<ChunkPos> landing(BreakShape shape) {
        Set<ChunkPos> found = new LinkedHashSet<>();
        for (ChunkPos chunk : shape.chunks()) {
            Vec3 at = shape.safe(Vec3.atLowerCornerOf(chunk.getMiddleBlockPosition(0)));
            for (int x = -SPREAD; x <= SPREAD; x += SPREAD) {
                for (int z = -SPREAD; z <= SPREAD; z += SPREAD) {
                    found.add(new ChunkPos(BlockPos.containing(at.add(x, 0, z))));
                }
            }
        }
        return List.copyOf(found);
    }

    /** On the ground that stays, for what must not fall into the void. */
    Vec3 safe(Vec3 was) {
        return safe(was, 0);
    }

    /**
     * @param number a place of its own for each, as too many in one hurt each other
     */
    private Vec3 safe(Vec3 was, int number) {
        Vec3 at = shape.safe(was);
        Optional<Vec3> found = ground(at, number);
        // Elsewhere round the middle, if somebody has dug all of that away.
        for (int turned = 1; turned < TURNS && found.isEmpty(); turned++) {
            Vec3 way = at.subtract(shape.center()).yRot((float) (2 * Math.PI * turned / TURNS));
            found = ground(shape.center().add(way), number);
        }
        return found.or(() -> ground(shape.center(), number)).orElse(at.add(0, 64, 0));
    }

    private Optional<Vec3> ground(Vec3 at, int number) {
        List<Vec3> found = new ArrayList<>();
        for (int away = 0; away <= SPREAD; away++) {
            for (int dx = -away; dx <= away; dx++) {
                for (int dz = -away; dz <= away; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != away) {
                        continue;
                    }
                    int x = (int) Math.floor(at.x) + dx;
                    int z = (int) Math.floor(at.z) + dz;
                    // For a chunk that isn't loaded the height would be that of the void.
                    level.getChunk(x >> 4, z >> 4);
                    int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
                    if (y > level.getMinBuildHeight()
                            && !mine(x, y - 1, z)
                            && !ExitPortal.isNear(level, x + 0.5, z + 0.5)) {
                        found.add(new Vec3(x + 0.5, y + 0.1, z + 0.5));
                        if (found.size() > number) {
                            return Optional.of(found.getLast());
                        }
                    }
                }
            }
        }
        return found.isEmpty() ? Optional.empty() : Optional.of(found.get(number % found.size()));
    }

    // Each tick.

    void tick(long deadline) {
        long start = ArenaReset.nanos();
        int before = ticks;
        working = true;
        try {
            stale.forEach(this::remove);
            stale.clear();
            gather();
            switch (stage) {
                case WARNING -> warning(deadline);
                case BREAKING -> breaking(deadline);
                case RESTORING -> restoring(deadline);
                case SAVING -> saving();
                default -> {}
            }
        } finally {
            working = false;
        }
        hurry();
        if (ticks > before) {
            long took = ArenaReset.nanos() - start;
            total += took;
            longest = Math.max(longest, took);
        }
    }

    private void enter(Stage next) {
        if (stage == Stage.BREAKING || stage == Stage.RESTORING) {
            SlopBosses.LOGGER.info(
                    "{} of {} done: {} of {} blocks in {} ticks, {} ms in all, longest tick {} ms",
                    stage,
                    shape.id(),
                    changed,
                    land.blocks(),
                    ticks,
                    total / 1_000_000,
                    longest / 1_000_000.0);
        }
        stage = next;
        if (next == Stage.BREAKING || next == Stage.RESTORING) {
            changed = 0;
            ticks = 0;
            total = 0;
            longest = 0;
            since = 0;
            fallen.clear();
            cursor = 0;
            announced = 0;
            pass = 0;
            begin();
        }
    }

    // The warning.

    private void warning(long deadline) {
        tell();
        boolean loaded = chunks.hold();
        loaded &= dry || landing.hold();
        if (loaded && !counted()) {
            ticks++;
            try {
                read(deadline);
            } catch (RuntimeException e) {
                // What can't be written down can't be put back.
                SlopBosses.LOGGER.error("{} stays as it is", shape.id(), e);
                callOff();
                return;
            }
            if (counted() && !dry) {
                write();
            }
        }
        if (age % 20 == 0) {
            double share = Math.min(1, age / (double) shape.warningTicks());
            sound(
                    SoundEvents.DEEPSLATE_BREAK,
                    (float) (2 + 4 * share),
                    (float) (0.5 + 0.1 * share));
            ShakeMessage.send(level, blow, 160, (float) (0.05 + 0.3 * share), 24);
        }
        age++;
        ready = loaded && writing != null && writing.isDone();
        if (joint != null
                ? ready && !joint.hasStruck() && !writing.isCompletedExceptionally()
                : age < shape.warningTicks()) {
            return;
        }
        if (dry) {
            if (counted()) {
                callOff();
            }
        } else if (ready) {
            // However long the disk takes, nothing breaks before it is written.
            if (writing.isCompletedExceptionally()) {
                SlopBosses.LOGGER.error(
                        "{} stays as it is: what stands there can't be written down", shape.id());
                callOff();
            } else {
                strike();
            }
        }
    }

    /** Tells whoever hasn't heard of it, such as somebody who has just come. */
    private void tell() {
        told.removeIf(player -> !(level.getEntity(player) instanceof ServerPlayer));
        for (ServerPlayer player : level.players()) {
            if (told.add(player.getUUID())) {
                BreakMessages.send(
                        player,
                        new BreakMessages.Warning(
                                id,
                                shape.id(),
                                shape.json(),
                                blow,
                                age,
                                shape.warningTicks(),
                                stage == Stage.WARNING ? -1 : since,
                                towers));
            }
        }
    }

    private void read(long deadline) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        while (!counted() && ArenaReset.nanos() < deadline) {
            ChunkPos at = chunks.all().get(chunk);
            LevelChunk from = level.getChunk(at.x, at.z);
            if (section == 0) {
                collect(from, things);
            }
            if (section >= from.getSectionsCount()) {
                section = 0;
                chunk++;
                continue;
            }
            LevelChunkSection blocks = from.getSection(section);
            int bottom = level.getSectionYFromSectionIndex(section) << 4;
            section++;
            if (blocks.hasOnlyAir()) {
                continue;
            }
            for (int i = 0; i < 4096; i++) {
                BlockState state = blocks.getBlockState(i & 15, i >> 8, i >> 4 & 15);
                if (state.isAir()) {
                    continue;
                }
                pos.set(
                        at.getMinBlockX() + (i & 15),
                        bottom + (i >> 8),
                        at.getMinBlockZ() + (i >> 4 & 15));
                if (mine(pos) && !goesForGood(from, pos, state)) {
                    land.set(pos, state, PlacedBlocks.isPlaced(from, pos));
                    if (isBare(from, pos, state)) {
                        things.add(pos, state);
                    }
                }
            }
        }
    }

    /**
     * Such as the second half of something from another mod. It has to come back with the first.
     */
    private static boolean isBare(LevelChunk in, BlockPos pos, BlockState state) {
        return state.hasBlockEntity() && in.getBlockEntity(pos) == null;
    }

    /** What players built during a fight. It goes as with a reset, and doesn't come back. */
    private boolean goesForGood(LevelChunk in, BlockPos pos, BlockState state) {
        return clearsBuilt && rules.goes(in, pos, state);
    }

    private void collect(LevelChunk from, Things into) {
        for (BlockEntity entity : List.copyOf(from.getBlockEntities().values())) {
            BlockPos pos = entity.getBlockPos();
            if (mine(pos) && !goesForGood(from, pos, from.getBlockState(pos))) {
                into.add(entity, level.registryAccess());
            }
        }
        entities(from.getPos()).forEach(into::add);
    }

    private AABB chunkBox(ChunkPos of) {
        return new AABB(
                of.getMinBlockX(),
                shape.minY(),
                of.getMinBlockZ(),
                of.getMaxBlockX() + 1,
                shape.maxY() + 1,
                of.getMaxBlockZ() + 1);
    }

    /** The entities of a chunk that come back. */
    private List<Entity> entities(ChunkPos in) {
        return level.getEntities(
                (Entity) null,
                chunkBox(in),
                entity ->
                        rules.concerns(entity)
                                && !(entity instanceof FallingBlockEntity)
                                && !(entity instanceof PrimedTnt)
                                && !entity.isRemoved()
                                && entity.chunkPosition().equals(in)
                                && mine(entity.blockPosition())
                                && !(clearsBuilt && rules.goes(entity)));
    }

    private void write() {
        CompoundTag tag = new CompoundTag();
        tag.putUUID("part", id);
        tag.putString("id", shape.id().toString());
        tag.putString("shape", shape.json());
        tag.put("rules", rules.save());
        tag.putBoolean("clears_built", clearsBuilt);
        tag.putDouble("x", blow.x);
        tag.putDouble("y", blow.y);
        tag.putDouble("z", blow.z);
        ListTag before = new ListTag();
        for (BreakShape other : others) {
            CompoundTag saved = new CompoundTag();
            saved.putString("id", other.id().toString());
            saved.putString("shape", other.json());
            before.add(saved);
        }
        tag.put("others", before);
        tag.putUUID("run", run);
        // Until there is a file of changes to this one.
        tag.put("changes", changes());
        Upgrade.stamp(tag);
        CompoundTag held = held(things, false);
        // The land last: with it, all of it counts. It isn't changed before that is done.
        writing =
                CompletableFuture.runAsync(
                        () -> {
                            order();
                            try {
                                land.save(tag);
                                vault.write(Vault.THINGS, held);
                                vault.write(Vault.LAND, tag);
                            } catch (IOException e) {
                                SlopBosses.LOGGER.error("Can't write {}", vault.folder(), e);
                                throw new UncheckedIOException(e);
                            }
                        },
                        Util.ioPool());
    }

    private CompoundTag held(Things what, boolean struck) {
        CompoundTag tag = what.save(id);
        tag.putBoolean("struck", struck);
        // Then the disk may still lack what went the last time.
        tag.putBoolean("again", again);
        Upgrade.stamp(tag);
        return tag;
    }

    private void note(ChunkPos at, boolean entities) {
        notes.add(new Note(at, entities));
        unwritten = true;
    }

    /** What was being written beside the game has got to the disk, or not. */
    private void noted() {
        if (noting == null) {
            return;
        }
        try {
            noting.join();
        } catch (RuntimeException e) {
            SlopBosses.LOGGER.error("Can't write {}", vault.folder(), e);
            notes.addAll(beingWritten);
            unwritten = true;
            notBefore = level.getGameTime() + 100;
        }
        beingWritten.clear();
        noting = null;
    }

    /** Beside the game, for all that has changed so far. */
    private void startWriting() {
        if (noting != null || !unwritten || level.getGameTime() < notBefore) {
            return;
        }
        if (earlier != null) {
            earlier.noted();
        }
        CompoundTag tag = changes();
        beingWritten.addAll(notes);
        notes.clear();
        unwritten = false;
        written++;
        noting =
                CompletableFuture.runAsync(
                        () -> {
                            try {
                                vault.write(Vault.CHANGES, tag);
                            } catch (IOException e) {
                                throw new UncheckedIOException(e);
                            }
                        },
                        Util.ioPool());
    }

    /** Tries again each tick, if it didn't work before. */
    private void hurry() {
        if (stage == Stage.WARNING) {
            boolean failed = writing != null && writing.isCompletedExceptionally();
            if (earlier != null && (writing == null || failed)) {
                earlier.hurry();
                return;
            }
            if (writing == null || !writing.isDone()) {
                return;
            }
        }
        if (stage != Stage.GONE && urgent) {
            if (noting != null && noting.isDone()) {
                noted();
            }
            startWriting();
            urgent = unwritten || noting != null;
        }
    }

    /** Here and now. False if it can't be written. */
    private boolean writeChanges() {
        long start = System.nanoTime();
        noted();
        if (!unwritten) {
            return true;
        }
        if (earlier != null) {
            // Its last change may still be on the way to the same file.
            earlier.noted();
        }
        try {
            vault.write(Vault.CHANGES, changes());
        } catch (IOException e) {
            SlopBosses.LOGGER.error("Can't write {}", vault.folder(), e);
            return false;
        } finally {
            waitedFor++;
            longestWait = Math.max(longestWait, System.nanoTime() - start);
        }
        notes.clear();
        unwritten = false;
        return true;
    }

    private CompoundTag changes() {
        CompoundTag tag = new CompoundTag();
        tag.putUUID("run", run);
        tag.putBoolean("struck", stage != Stage.WARNING);
        ListTag names = new ListTag();
        givenUp.forEach(name -> names.add(StringTag.valueOf(name)));
        tag.put("given_up", names);
        ListTag blocks = new ListTag();
        changes.forEach((pos, change) -> {
            CompoundTag saved = new CompoundTag();
            saved.putLong("at", pos.asLong());
            saved.put("was", NbtUtils.writeBlockState(change.was));
            saved.put("state", NbtUtils.writeBlockState(change.state));
            saved.putBoolean("placed", change.placed);
            blocks.add(saved);
        });
        tag.put("blocks", blocks);
        ListTag removed = new ListTag();
        gone.forEach(entity -> removed.add(NbtUtils.createUUID(entity)));
        tag.put("gone", removed);
        ListTag moved = new ListTag();
        seen.forEach((entity, at) -> {
            CompoundTag saved = new CompoundTag();
            saved.putUUID("entity", entity);
            saved.putLong("chunk", at.toLong());
            moved.add(saved);
        });
        tag.put("seen", moved);
        ListTag ridden = new ListTag();
        carried.forEach(entity -> ridden.add(NbtUtils.createUUID(entity)));
        tag.put("carried", ridden);
        Upgrade.stamp(tag);
        return tag;
    }

    /**
     * @param struck whether the blow has fallen. What is known of entities from before it is about
     *     those that it took, and not about those that came back
     */
    private void readChanges(CompoundTag first, boolean struck) throws IOException {
        CompoundTag tag = vault.holds(Vault.CHANGES) ? vault.read(Vault.CHANGES) : first;
        if (!tag.getUUID("run").equals(run)) {
            // Of an earlier break.
            tag = first;
        }
        int version = Upgrade.version(tag);
        var known = level.holderLookup(Registries.BLOCK);
        for (Tag entry : tag.getList("blocks", Tag.TAG_COMPOUND)) {
            CompoundTag saved = (CompoundTag) entry;
            BlockPos pos = BlockPos.of(saved.getLong("at"));
            CompoundTag state = Upgrade.state(saved.getCompound("state"), version);
            if (!Upgrade.known(state)) {
                land.strange(new ChunkPos(pos), state.getString("Name"));
            }
            BlockState then = NbtUtils.readBlockState(known, state);
            boolean placed = saved.getBoolean("placed");
            CompoundTag was = Upgrade.state(saved.getCompound("was"), version);
            land.change(pos, then, placed);
            changes.put(pos, new Change(NbtUtils.readBlockState(known, was), then, placed));
        }
        if (!struck || tag.getBoolean("struck")) {
            for (Tag entry : tag.getList("gone", Tag.TAG_INT_ARRAY)) {
                gone.add(NbtUtils.loadUUID(entry));
            }
            things.entities().keySet().removeAll(gone);
            for (Tag entry : tag.getList("seen", Tag.TAG_COMPOUND)) {
                CompoundTag saved = (CompoundTag) entry;
                seen.put(saved.getUUID("entity"), new ChunkPos(saved.getLong("chunk")));
            }
            for (Tag entry : tag.getList("carried", Tag.TAG_INT_ARRAY)) {
                carried.add(NbtUtils.loadUUID(entry));
            }
        }
        for (Tag name : tag.getList("given_up", Tag.TAG_STRING)) {
            givenUp.add(name.getAsString());
        }
        if (givenUp.containsAll(land.unknown())) {
            land.giveUp();
        }
    }

    private void change(BlockPos pos, BlockState state, boolean placed) {
        Change before = changes.get(pos);
        BlockState was = before == null ? land.get(pos) : before.was;
        land.change(pos, state, placed);
        changes.put(pos.immutable(), new Change(was, state, placed));
        note(new ChunkPos(pos), false);
    }

    private void order() {
        outward = Tiles.breaking(shape.line(blow), shape, chunks.all(), towers);
        back = Tiles.mending(shape, chunks.all(), towers);
    }

    /**
     * @throws IOException if a file can't be read
     * @throws RuntimeException if what it says makes no sense
     */
    static Part load(ServerLevel level, Vault vault) throws IOException {
        CompoundTag tag = vault.read(Vault.LAND);
        List<BreakShape> others = new ArrayList<>();
        for (Tag entry : tag.getList("others", Tag.TAG_COMPOUND)) {
            CompoundTag saved = (CompoundTag) entry;
            others.add(
                    BreakShape.parse(
                            ResourceLocation.parse(saved.getString("id")),
                            saved.getString("shape")));
        }
        BreakShape shape =
                BreakShape.parse(
                        ResourceLocation.parse(tag.getString("id")), tag.getString("shape"));
        ArenaRules rules;
        try {
            rules = ArenaRules.load(level, tag.getCompound("rules"));
        } catch (RuntimeException e) {
            // Such as when they name a block whose mod is gone. That mustn't keep the island
            // broken.
            SlopBosses.LOGGER.warn("{} goes by today's rules of its arena", shape.id(), e);
            rules = ArenaRules.now(level, shape.area());
        }
        Part part =
                new Part(
                        level,
                        tag.getUUID("part"),
                        shape,
                        rules,
                        tag.getBoolean("clears_built"),
                        new Vec3(tag.getDouble("x"), tag.getDouble("y"), tag.getDouble("z")),
                        others,
                        false);
        var known = level.holderLookup(Registries.BLOCK);
        part.land = Land.load(tag, known, Upgrade.version(tag));
        part.run = tag.getUUID("run");
        CompoundTag held = vault.read(Vault.THINGS);
        if (!held.getUUID("part").equals(part.id)) {
            throw new IllegalStateException("the two files don't belong together");
        }
        part.things = Things.load(held, known, Upgrade.version(held), part.land);
        part.readChanges(tag.getCompound("changes"), held.getBoolean("struck"));
        part.chunk = part.chunks.all().size();
        part.stage = Stage.BROKEN;
        if (!held.getBoolean("struck") && !held.getBoolean("again")) {
            // It stopped during the warning.
            part.drop();
            return part;
        }
        if (part.chunks.all().stream().noneMatch(part::lacks)
                && part.things.entities().keySet().stream().allMatch(part::exists)) {
            part.drop();
            return part;
        }
        part.order();
        for (ChunkPos at : part.chunks.all()) {
            LevelChunk in = level.getChunkSource().getChunkNow(at.x, at.z);
            if (in != null) {
                part.loaded(in);
            }
        }
        return part;
    }

    // What happens to it meanwhile that isn't its own doing.

    /** A chunk has come from the disk. After a crash the wave may not have got to all of it. */
    void loaded(LevelChunk in) {
        if (!dry && isOpen() && stage != Stage.WARNING && BreakMarks.has(in, id)) {
            mendList(in);
            land.compare(in);
        }
    }

    /**
     * The list was written and then the server crashed, before the chunk was saved without what
     * somebody had mined. So nobody has it, and it still stands there.
     */
    private void mendList(LevelChunk in) {
        for (var entry : List.copyOf(changes.entrySet())) {
            BlockPos pos = entry.getKey();
            BlockState now = in.getBlockState(pos);
            if (new ChunkPos(pos).equals(in.getPos())
                    && !now.isAir()
                    && now == entry.getValue().was
                    && now != entry.getValue().state
                    && !things.blocks().containsKey(pos)) {
                change(pos, now, PlacedBlocks.isPlaced(in, pos));
            }
        }
    }

    /** What is mined or burns before the wave takes it doesn't come back. */
    void blockChanged(BlockPos pos, BlockState now) {
        if (dry || working || !isOpen() || !mine(pos)) {
            return;
        }
        if (stage == Stage.WARNING) {
            // Looked at when the blow falls: until then the list is being written.
            touched.add(pos.immutable());
        } else if (land.stands(pos) && !things.blocks().containsKey(pos)) {
            LevelChunk in = level.getChunkAt(pos);
            if (BreakMarks.has(in, id)) {
                standsNow(in, pos, now);
            }
        }
    }

    private void standsNow(LevelChunk in, BlockPos pos, BlockState now) {
        boolean stays = !now.isAir() && !now.hasBlockEntity() && !goesForGood(in, pos, now);
        change(pos, stays ? now : AIR, stays && PlacedBlocks.isPlaced(in, pos));
    }

    /** The disk had one that is on the list too: only the one on the list counts. */
    void entityLoaded(Entity entity) {
        CompoundTag held = isListed(entity);
        if (held != null && lacks(Things.chunk(held)) && !isBack(entity.getUUID())) {
            stale.add(entity);
        } else if (!dry
                && stage != Stage.WARNING
                && Rescue.cared(entity)
                && isMissing(entity.blockPosition())) {
            // It was rescued, and the disk didn't know that yet.
            strays.add(new Stray(entity, entity.position()));
        }
    }

    /** Whether the disk has it since it came back, even if its old chunk was saved before that. */
    private boolean isBack(UUID entity) {
        return seen.containsKey(entity) || carried.contains(entity);
    }

    private boolean isMissing(BlockPos pos) {
        return mine(pos) && lacks(new ChunkPos(pos));
    }

    /** One that was back is gone for good, and may not come back once more after a crash. */
    void entityRemoved(Entity entity) {
        if (working) {
            return;
        }
        if (earlier != null) {
            // The files may still be those of the last time, and this list not made yet.
            earlier.entityRemoved(entity);
        }
        CompoundTag held = isListed(entity);
        if (held != null && !lacks(Things.chunk(held))) {
            ChunkPos from = where(entity.getUUID());
            things.entities().remove(entity.getUUID());
            gone.add(entity.getUUID());
            carried.remove(entity.getUUID());
            note(from, true);
            note(entity.chunkPosition(), true);
            // Neither of them may be saved again before the server stops.
            urgent = true;
        }
    }

    @Nullable
    private CompoundTag isListed(Entity entity) {
        return dry || stage == Stage.WARNING && earlier == null
                ? null
                : things.entities().get(entity.getUUID());
    }

    /**
     * False if the chunk may not be saved yet: the disk must know first what was taken from it.
     *
     * @param now whether there is no later time for it
     */
    boolean beforeSave(ChunkPos at, boolean now) {
        if (noting != null && noting.isDone()) {
            noted();
        }
        Note asked = new Note(at, false);
        if (stage == Stage.GONE || !notes.contains(asked) && !beingWritten.contains(asked)) {
            return true;
        }
        if (now) {
            return writeChanges();
        }
        startWriting();
        return false;
    }

    /** The same for these entities. One that has moved is found again. */
    boolean beforeSave(ChunkPos at, List<Entity> entities) {
        if (stage == Stage.GONE) {
            return true;
        }
        boolean found = false;
        for (Entity root : entities) {
            for (Entity entity : root.getSelfAndPassengers().toList()) {
                if (hasReturned(entity)
                        && (carried.remove(entity.getUUID())
                                | !at.equals(seen.put(entity.getUUID(), at)))) {
                    note(at, true);
                    found = true;
                }
            }
        }
        if (found) {
            // The others are saved right after this, so they don't each need a file.
            for (UUID name : things.entities().keySet()) {
                Entity entity = level.getEntity(name);
                if (entity != null && !isBack(name) && hasReturned(entity)) {
                    seen.put(name, entity.chunkPosition());
                }
            }
        }
        if (earlier != null && !hasFiles()) {
            return earlier.beforeSave(at, entities);
        }
        Note asked = new Note(at, true);
        return !notes.contains(asked) && !beingWritten.contains(asked) || writeChanges();
    }

    private boolean hasReturned(Entity entity) {
        CompoundTag held = isListed(entity);
        return held != null && !lacks(Things.chunk(held));
    }

    /** What a player rides alone is saved with them. */
    void beforeSave(ServerPlayer player) {
        Entity root = player.getRootVehicle();
        if (stage == Stage.GONE || root == player || !root.hasExactlyOnePlayerPassenger()) {
            return;
        }
        boolean found = false;
        for (Entity entity : root.getSelfAndPassengers().toList()) {
            found |= hasReturned(entity) && carried.add(entity.getUUID());
        }
        unwritten |= found;
        if (earlier != null && !hasFiles()) {
            earlier.beforeSave(player);
        } else if (found && !writeChanges()) {
            urgent = true;
        }
    }

    /** Whether the files are this part's own, and no longer those of the time before. */
    private boolean hasFiles() {
        return writing != null && writing.handle((done, failed) -> failed == null).join();
    }

    /** The chunk that the disk should have it in. */
    private ChunkPos where(UUID entity) {
        ChunkPos moved = seen.get(entity);
        return moved != null ? moved : Things.chunk(things.entities().get(entity));
    }

    private boolean exists(UUID entity) {
        if (level.getEntity(entity) != null || carried.contains(entity)) {
            return true;
        }
        try {
            return SavedToDisk.entities(level, where(entity)).contains(entity);
        } catch (RuntimeException e) {
            // Then the game can't read it either.
            SlopBosses.LOGGER.error("Can't read the entities of {}", where(entity), e);
            return false;
        }
    }

    /** Without dropping anything. What it holds is on the list. */
    private void remove(Entity entity) {
        if (entity instanceof ContainerEntity container) {
            // Before the rest, or looking into it would fill it.
            container.setLootTable(null);
        }
        if (entity instanceof Container container) {
            // The game drops what is in these however they go.
            container.clearContent();
        }
        if (entity instanceof Leashable leashable) {
            // The same goes for its lead, which comes back with it.
            leashable.dropLeash(true, false);
        }
        entity.ejectPassengers();
        entity.discard();
    }

    // The blow.

    /**
     * Everything that holds something goes in this one tick, and every chunk gets its mark. What a
     * chest held is taken as it is now, so nothing that was taken out during the warning comes
     * back.
     */
    private void strike() {
        long start = ArenaReset.nanos();
        Things now = new Things();
        try {
            for (ChunkPos at : chunks.all()) {
                collect(level.getChunk(at.x, at.z), now);
            }
        } catch (RuntimeException e) {
            SlopBosses.LOGGER.error("{} stays as it is", shape.id(), e);
            callOff();
            return;
        }
        touched.addAll(things.blocks().keySet());
        for (BlockPos pos : touched) {
            LevelChunk in = level.getChunkAt(pos);
            BlockState state = in.getBlockState(pos);
            boolean stays = !state.isAir() && !goesForGood(in, pos, state);
            if (stays && isBare(in, pos, state)) {
                now.add(pos, state);
            }
            if (land.get(pos) != (stays ? state : AIR)) {
                change(pos, stays ? state : AIR, stays && PlacedBlocks.isPlaced(in, pos));
            }
        }
        touched.clear();
        // Here and now: a chunk could be saved without its chest at any later moment.
        boolean written = !unwritten || writeChanges();
        try {
            if (written) {
                vault.write(Vault.THINGS, held(now, true));
            }
        } catch (IOException e) {
            SlopBosses.LOGGER.error("Can't write {}", vault.folder(), e);
            written = false;
        }
        if (!written) {
            SlopBosses.LOGGER.error("{} stays as it is", shape.id());
            callOff();
            return;
        }
        things = now;
        // That was about those that are taken now.
        seen.clear();
        carried.clear();
        gone.clear();
        if (earlier != null) {
            earlier.noted();
            earlier = null;
        }
        for (ChunkPos at : chunks.all()) {
            rescue(chunkBox(at));
        }
        for (ChunkPos at : chunks.all()) {
            BreakMarks.set(level.getChunk(at.x, at.z), id, true);
        }
        for (BlockPos pos : things.blocks().keySet()) {
            level.removeBlockEntity(pos);
            level.setBlock(pos, AIR, SILENTLY);
        }
        for (UUID entity : things.entities().keySet()) {
            Entity found = level.getEntity(entity);
            if (found != null) {
                level.sendParticles(
                        ParticleTypes.EXPLOSION,
                        found.getX(),
                        found.getY() + 1,
                        found.getZ(),
                        3,
                        0.6,
                        0.6,
                        0.6,
                        0);
                remove(found);
            }
        }
        saveRescued(justRescued);
        tiles = outward;
        sound(SoundEvents.GENERIC_EXPLODE.value(), 10, 0.5F);
        sound(SoundEvents.LIGHTNING_BOLT_THUNDER, 10, 0.5F);
        ShakeMessage.send(level, blow, 240, 1, 50);
        enter(Stage.BREAKING);
        told.clear();
        tell();
        SlopBosses.LOGGER.info(
                "The blow on {} took {} ms",
                shape.id(),
                (ArenaReset.nanos() - start) / 1_000_000.0);
    }

    /** Pets, villagers and whatever has a name don't fall with the ground. */
    private void rescue(AABB box) {
        for (Entity entity :
                level.getEntities(
                        (Entity) null,
                        box,
                        entity -> Rescue.cared(entity) && mine(entity.blockPosition()))) {
            rescue(entity);
        }
    }

    private void rescue(Entity entity) {
        entity.stopRiding();
        cameFrom.add(entity.chunkPosition());
        Rescue.put(entity, safe(entity.position(), rescued.size()));
        rescued.add(entity.getUUID());
        justRescued.add(entity.getUUID());
    }

    /**
     * Entities are saved chunk by chunk. If the ones they came from were saved first, a crash would
     * lose them, so this saves where they are now, waits for the disk, and then where they were.
     * Without the wait a chunk that is still to be written could go first.
     */
    private void saveRescued(Set<UUID> which) {
        if (which.isEmpty()) {
            return;
        }
        Set<ChunkPos> order = new LinkedHashSet<>();
        for (UUID name : which) {
            Entity entity = level.getEntity(name);
            if (entity != null) {
                order.add(entity.chunkPosition());
            }
        }
        order.forEach(at -> SavedToDisk.save(level, at));
        SavedToDisk.waitForEntities(level);
        cameFrom.stream()
                .filter(at -> !order.contains(at))
                .forEach(at -> SavedToDisk.save(level, at));
        justRescued.clear();
    }

    /** Brings those to safety who have come from the disk over missing ground. */
    private void gather() {
        if (strays.isEmpty()) {
            return;
        }
        strays.removeIf(
                stray -> stray.entity.isRemoved() || !isMissing(BlockPos.containing(stray.at)));
        if (landing.hold()) {
            strays.stream().map(Stray::entity).forEach(this::rescue);
            strays.clear();
            saveRescued(justRescued);
        } else {
            strays.forEach(stray -> Rescue.put(stray.entity, stray.at));
        }
        if (strays.isEmpty() && stage != Stage.BREAKING) {
            landing.release();
        }
    }

    private void sound(SoundEvent event, float volume, float pitch) {
        level.playSound(null, blow.x, blow.y, blow.z, event, SoundSource.HOSTILE, volume, pitch);
    }

    private void breaking(long deadline) {
        ticks++;
        // The wave waits for the work, so that what players are shown is where it really is.
        boolean done = cursor >= tiles.size();
        if ((done || tiles.get(cursor).away() > since * shape.breakSpeed() / 20)
                && (joint == null || !joint.isBehind(since))) {
            since++;
        }
        if (ticks % TELL_AGAIN == 0) {
            told.clear();
        }
        tell();
        contents.allow(ArenaReset.maxStacksPerTick());
        double front = since * shape.breakSpeed() / 20;
        PathNotices.afterwards(
                level,
                () -> {
                    while (cursor < tiles.size() && tiles.get(cursor).away() <= front) {
                        topple(tiles.get(cursor));
                        if (!breakTile(tiles.get(cursor), deadline)) {
                            return;
                        }
                        cursor++;
                        begin();
                    }
                });
        saveRescued(justRescued);
        if (ticks % 8 == 0) {
            sound(SoundEvents.GENERIC_EXPLODE.value(), 6, 0.5F + 0.1F * (ticks % 3));
            ShakeMessage.send(level, blow, 160, 0.5F, 12);
        }
        if (cursor >= tiles.size()) {
            enter(Stage.BROKEN);
            if (!changes.isEmpty()) {
                SlopBosses.LOGGER.info(
                        "{} changes noted, in {} files beside the game and {} for which it waited, at"
                                + " most {} ms",
                        changes.size(),
                        written,
                        waitedFor,
                        longestWait / 1_000_000.0);
            }
            // They have walked on since.
            saveRescued(rescued);
            chunks.release();
            landing.release();
            over();
        }
    }

    /** Players' games draw a tower that falls. They still have its blocks when they hear of it. */
    private void topple(Tile tile) {
        if (tile.falls() && fallen.add(tile.tower())) {
            Tower tower = tile.tower();
            // Away from the middle, where players are.
            Vec3 from = shape.center();
            for (ServerPlayer player : level.players()) {
                BreakMessages.send(player, new BreakMessages.Topple(tower, from));
            }
            level.playSound(
                    null,
                    tower.x(),
                    tower.height(),
                    tower.z(),
                    SoundEvents.WARDEN_SONIC_BOOM,
                    SoundSource.HOSTILE,
                    6,
                    0.5F);
        }
    }

    private void begin() {
        if (cursor < tiles.size()) {
            Tile tile = tiles.get(cursor);
            layer = stage == Stage.RESTORING ? bottom(tile) : top(tile);
        }
        cell = 0;
    }

    private int bottom(Tile tile) {
        return Math.max(tile.minY(), bottom());
    }

    private int top(Tile tile) {
        return Math.min(tile.maxY(), top());
    }

    private int bottom() {
        return Math.max(shape.minY(), level.getMinBuildHeight());
    }

    private int top() {
        return Math.min(shape.maxY(), level.getMaxBuildHeight() - 1);
    }

    /** False if it isn't done: out of time, or enough items dropped for one tick. */
    private boolean breakTile(Tile tile, long deadline) {
        LevelChunk in = level.getChunk(tile.x() >> 4, tile.z() >> 4);
        if (layer == top(tile) && cell == 0) {
            // Whoever has walked there since the blow.
            rescue(tile.box());
        }
        if (clearsBuilt && layer == top(tile) && cell == 0) {
            for (Entity entity :
                    level.getEntities(
                            (Entity) null,
                            tile.box(),
                            entity -> rules.goes(entity) && mine(entity.blockPosition()))) {
                if (!contents.empty(entity)) {
                    return false;
                }
                entity.ejectPassengers();
                entity.discard();
            }
        }
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (; layer >= bottom(tile); layer--) {
            LevelChunkSection blocks = in.getSection(level.getSectionIndex(layer));
            if (blocks.hasOnlyAir()) {
                layer &= ~15;
                cell = 0;
                continue;
            }
            for (; cell < Tiles.SIZE * Tiles.SIZE; cell++) {
                pos.set(tile.x() + cell % Tiles.SIZE, layer, tile.z() + cell / Tiles.SIZE);
                BlockState state =
                        blocks.getBlockState(pos.getX() & 15, layer & 15, pos.getZ() & 15);
                if (state.isAir() || !tile.has(pos.getX(), layer, pos.getZ()) || !mine(pos)) {
                    continue;
                }
                BlockPos at = pos.immutable();
                if (land.get(at) != state && !drop(at, state, !rules.goes(in, at, state))) {
                    // Built since the blow, and not ours to delete.
                    return false;
                }
                put(at, AIR);
                Land.Section was = land.section(at.getX(), layer, at.getZ());
                if (was != null) {
                    was.take(Land.cell(at.getX(), layer, at.getZ()), true);
                }
            }
            cell = 0;
            if (ArenaReset.nanos() >= deadline) {
                layer--;
                return layer < bottom(tile);
            }
        }
        return true;
    }

    private void put(BlockPos pos, BlockState state) {
        if (level.getBlockState(pos).hasBlockEntity()) {
            level.removeBlockEntity(pos);
        }
        level.setBlock(pos, state, SILENTLY);
        if (state.getBlock() instanceof Fallable) {
            // It would fall at once if what is below comes later, or if it stood on nothing.
            level.getBlockTicks().clearArea(new BoundingBox(pos));
        }
        changed++;
    }

    /**
     * Drops what a block holds, and if asked for, the block too.
     *
     * @return false if some of it has to wait for the next tick
     */
    private boolean drop(BlockPos pos, BlockState state, boolean itself) {
        // One that isn't empty drops with all that is in it.
        boolean box =
                level.getBlockEntity(pos) instanceof ShulkerBoxBlockEntity it && !it.isEmpty();
        if (!contents.empty(pos, state)) {
            return false;
        }
        if (itself && !box) {
            Block.getDrops(state, level, pos, level.getBlockEntity(pos))
                    .forEach(stack -> contents.drop(Vec3.atCenterOf(pos), stack));
        }
        return true;
    }

    // Blocks that come back, for the eye only.

    private boolean near(Tile tile) {
        for (ServerPlayer player : level.players()) {
            double dx = tile.x() + 2 - player.getX();
            double dz = tile.z() + 2 - player.getZ();
            if (dx * dx + dz * dz < PIECES_NEAR * PIECES_NEAR) {
                return true;
            }
        }
        return false;
    }

    private void fly() {
        if (pieces.isEmpty()) {
            return;
        }
        for (ServerPlayer player : level.players()) {
            List<Piece> close =
                    pieces.stream()
                            .filter(piece ->
                                    piece.pos().distToCenterSqr(player.position())
                                            < PIECES_NEAR * PIECES_NEAR)
                            .toList();
            if (close.size() > PIECES_PER_TICK) {
                // Evenly from all of them, not only from where the wave began this tick.
                List<Piece> some = new ArrayList<>();
                for (int i = 0; i < PIECES_PER_TICK; i++) {
                    some.add(close.get(i * close.size() / PIECES_PER_TICK));
                }
                close = some;
            }
            if (!close.isEmpty()) {
                BreakMessages.send(player, new BreakMessages.Pieces(close));
            }
        }
        pieces.clear();
    }

    private void over() {
        for (ServerPlayer player : level.players()) {
            BreakMessages.send(player, new BreakMessages.Over(id));
        }
        told.clear();
    }

    // Back again.

    /** Brings it back, whatever it is doing now. */
    void restore() {
        switch (stage) {
            // Nothing has gone yet.
            case WARNING -> callOff();
            case BREAKING, BROKEN -> mend();
            default -> {}
        }
    }

    private void mend() {
        over();
        saveRescued(rescued);
        landing.release();
        left.clear();
        tiles = back;
        tiles.forEach(tile -> left.addTo(tile.chunk().toLong(), 1));
        enter(Stage.RESTORING);
    }

    /** Blocks that nobody knows, by name, or nothing. */
    Set<String> unknown() {
        return land.unknown();
    }

    int waitingChunks() {
        return land.strange().size();
    }

    /**
     * Brings back all but the blocks that nobody knows, and doesn't wait for them any longer.
     *
     * @return where a copy of its files is now
     * @throws IOException if they can't be copied, and then nothing has changed
     */
    Path giveUp() throws IOException {
        noted();
        Path copy = vault.backup();
        Set<String> before = Set.copyOf(givenUp);
        givenUp.addAll(land.unknown());
        unwritten = true;
        if (!writeChanges()) {
            givenUp.retainAll(before);
            throw new IOException("Can't write " + vault.folder());
        }
        SlopBosses.LOGGER.warn(
                "Gave up on {} in {} of {}. Its files are copied to {}",
                land.unknown(),
                land.strange(),
                shape.id(),
                copy);
        land.giveUp();
        lacking = false;
        if (stage == Stage.SAVING) {
            mend();
        }
        return copy;
    }

    private void restoring(long deadline) {
        if (!chunks.hold()) {
            return;
        }
        ticks++;
        double first = tiles.isEmpty() ? 0 : tiles.getFirst().away();
        if (cursor >= tiles.size()
                || tiles.get(cursor).away() > first + since * shape.restoreSpeed() / 20) {
            since++;
        }
        contents.allow(ArenaReset.maxStacksPerTick());
        double front = pass > 0 ? Double.MAX_VALUE : first + since * shape.restoreSpeed() / 20;
        announce(front + RISE_TICKS * shape.restoreSpeed() / 20);
        PathNotices.afterwards(
                level,
                () -> {
                    while (stage == Stage.RESTORING && ArenaReset.nanos() < deadline) {
                        if (cursor >= tiles.size()) {
                            if (pass == 1) {
                                restored();
                                return;
                            }
                            // Once more, for what has flowed or fallen into it meanwhile.
                            pass = 1;
                            cursor = 0;
                            begin();
                            continue;
                        }
                        Tile tile = tiles.get(cursor);
                        if (tile.away() > front) {
                            return;
                        }
                        boolean done = restoreTile(tile, deadline);
                        lift(tile);
                        if (!done) {
                            return;
                        }
                        if (pass == 1 && left.addTo(tile.chunk().toLong(), -1) == 1) {
                            finish(tile.chunk());
                        }
                        cursor++;
                        begin();
                    }
                });
        fly();
        if (ticks % 10 == 0 && pass == 0) {
            Vec3 at = shape.center();
            level.playSound(
                    null,
                    at.x,
                    blow.y,
                    at.z,
                    SoundEvents.DEEPSLATE_PLACE,
                    SoundSource.HOSTILE,
                    6,
                    0.5F);
        }
    }

    /** Pieces set out a moment before their places are filled. */
    private void announce(double front) {
        while (pass == 0 && announced < tiles.size() && tiles.get(announced).away() <= front) {
            Tile tile = tiles.get(announced++);
            if (tile.falls()
                    || !near(tile)
                    || land.isStrange(tile.chunk())
                    || !BreakMarks.has(level.getChunk(tile.x() >> 4, tile.z() >> 4), id)) {
                continue;
            }
            for (int i = 0; i < 2; i++) {
                int dice =
                        (int)
                                        ((tile.x() * 341873128712L
                                                        + tile.z() * 132897987541L
                                                        + i * 7919L)
                                                >>> 7)
                                & 15;
                int x = tile.x() + dice % 4;
                int z = tile.z() + dice / 4;
                for (int y = top(); y >= bottom(); y--) {
                    Land.Section in = land.section(x, y, z);
                    if (in == null) {
                        y &= ~15;
                    } else if (tile.has(x, y, z) && !in.get(Land.cell(x, y, z)).isAir()) {
                        pieces.add(new Piece(new BlockPos(x, y, z), in.get(Land.cell(x, y, z))));
                        break;
                    }
                }
            }
        }
    }

    /** From the bottom up. False if it isn't done. */
    private boolean restoreTile(Tile tile, long deadline) {
        LevelChunk in = level.getChunk(tile.x() >> 4, tile.z() >> 4);
        if (!BreakMarks.has(in, id) || land.isStrange(tile.chunk())) {
            // As it was, or already mended, or some of its blocks are unknown now.
            return true;
        }
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (; layer <= top(tile); layer++) {
            LevelChunkSection blocks = in.getSection(level.getSectionIndex(layer));
            Land.Section was = land.section(tile.x(), layer, tile.z());
            if (was == null && blocks.hasOnlyAir()) {
                layer |= 15;
                cell = 0;
                continue;
            }
            for (; cell < Tiles.SIZE * Tiles.SIZE; cell++) {
                int x = tile.x() + cell % Tiles.SIZE;
                int z = tile.z() + cell / Tiles.SIZE;
                BlockState now = blocks.getBlockState(x & 15, layer & 15, z & 15);
                BlockState then = was == null ? AIR : was.get(Land.cell(x, layer, z));
                if (now == then && !now.hasBlockEntity()
                        || !tile.has(x, layer, z)
                        || !mine(pos.set(x, layer, z))) {
                    continue;
                }
                BlockPos at = pos.immutable();
                boolean held = things.blocks().containsKey(at);
                if (held || then.hasBlockEntity()) {
                    // Those come when the chunk is done, or not at all if somebody has taken them.
                    then = AIR;
                }
                if (!clear(in, at, now, held || !then.isAir())) {
                    return false;
                }
                if (!then.isAir()) {
                    put(at, then);
                    was.take(Land.cell(x, layer, z), false);
                }
            }
            cell = 0;
            if (ArenaReset.nanos() >= deadline) {
                layer++;
                return layer > top(tile);
            }
        }
        return true;
    }

    /**
     * Takes away what stands there now, as a reset would.
     *
     * @param inTheWay whether something else belongs in its place
     * @return false if what it holds has to wait for the next tick
     */
    private boolean clear(LevelChunk in, BlockPos pos, BlockState now, boolean inTheWay) {
        if (now.isAir()) {
            return true;
        }
        boolean goes = rules.goes(in, pos, now);
        if (!goes && !inTheWay) {
            return true;
        }
        if (!drop(pos, now, !goes)) {
            return false;
        }
        put(pos, AIR);
        return true;
    }

    /**
     * Whoever would be stuck in what has come back stands on top of it instead, and whoever stood
     * on something that is gone now comes down gently.
     */
    private void lift(Tile tile) {
        AABB box = tile.box().setMinY(shape.minY()).setMaxY(level.getMaxBuildHeight() + 64);
        for (LivingEntity living :
                level.getEntitiesOfClass(
                        LivingEntity.class, box, one -> !one.isSpectator() && !one.noPhysics)) {
            Rescue.lift(living);
        }
    }

    /**
     * The last of a chunk, in one tick: what holds something, and the mark goes. So the chunk is
     * never saved with a chest and with the mark that would bring the chest once more.
     */
    private void finish(ChunkPos at) {
        if (land.isStrange(at)) {
            return;
        }
        LevelChunk in = level.getChunk(at.x, at.z);
        boolean lacked = BreakMarks.has(in, id);
        if (lacked) {
            things.blocks()
                    .forEach((pos, held) -> {
                        if (pos.getX() >> 4 == at.x && pos.getZ() >> 4 == at.z) {
                            try {
                                putBack(in, pos, held);
                            } catch (RuntimeException e) {
                                aside(held.data(), held.state() + " at " + pos.toShortString(), e);
                            }
                        }
                    });
            for (BlockPos pos : land.placedIn(at)) {
                if (!in.getBlockState(pos).isAir()) {
                    PlacedBlocks.set(in, pos, true);
                }
            }
            BreakMarks.set(in, id, false);
            contents.allow(ArenaReset.maxStacksPerTick());
        }
        // Entities are saved apart from their chunk, so each is asked for by its own name.
        for (CompoundTag held : List.copyOf(things.entities().values())) {
            if (Things.chunk(held).equals(at)) {
                try {
                    putBack(held, lacked);
                } catch (RuntimeException e) {
                    forget(held, e);
                }
            }
        }
    }

    private void putBack(LevelChunk in, BlockPos pos, Held held) {
        contents.allow(Integer.MAX_VALUE);
        clear(in, pos, in.getBlockState(pos), true);
        put(pos, held.state());
        if (held.data().isEmpty() || held.state().isAir()) {
            // Air if somebody gave up on it.
            return;
        }
        BlockEntity entity = level.getBlockEntity(pos);
        if (entity == null) {
            throw new IllegalStateException("it doesn't hold anything any more");
        }
        entity.loadWithComponents(held.data(), level.registryAccess());
        entity.setChanged();
        level.sendBlockUpdated(pos, held.state(), held.state(), Block.UPDATE_CLIENTS);
    }

    private void putBack(CompoundTag held, boolean lacked) {
        UUID name = held.getUUID("UUID");
        if (lacked && !isBack(name)) {
            // Whatever the world or the disk still has of it is from before the blow.
            Entity old = level.getEntity(name);
            if (old != null) {
                remove(old);
            }
        } else if (exists(name)) {
            return;
        }
        Entity entity = EntityType.loadEntityRecursive(held.copy(), level, one -> one);
        if (entity == null) {
            throw new IllegalStateException("there is no such entity any more");
        }
        level.addFreshEntity(entity);
    }

    private void forget(CompoundTag held, RuntimeException why) {
        aside(held, held.getString("id"), why);
        note(where(held.getUUID("UUID")), true);
        things.entities().remove(held.getUUID("UUID"));
        gone.add(held.getUUID("UUID"));
    }

    /** One thing that won't come back must not keep the rest from it, now and at every start. */
    private void aside(CompoundTag held, String what, RuntimeException why) {
        try {
            vault.aside(held);
            SlopBosses.LOGGER.error(
                    "Can't put back {}. What is known of it is in slop_bosses_kept", what, why);
        } catch (IOException e) {
            lacking = true;
            // The log may be all that is left of it.
            SlopBosses.LOGGER.error("Can't put back {}, and can't write it: {}", what, held, why);
        }
    }

    private void restored() {
        enter(Stage.SAVING);
        chunks.release();
        if (isKept()) {
            SlopBosses.LOGGER.error(
                    "{} isn't whole: a mod is missing whose blocks stood in {}. They come back when"
                            + " the server starts with it, so please keep {}. If it is gone for"
                            + " good: /slop_bosses island give_up",
                    shape.id(),
                    land.strange(),
                    vault.folder());
        }
        for (ServerPlayer player : level.players()) {
            if (mine(player.blockPosition())) {
                Rescue.lift(player);
            }
        }
        IslandBreaks.whole(level, shape.id());
    }

    // Until the disk knows.

    private void saving() {
        if (checking == null || !checking.isDone()) {
            return;
        }
        boolean safe = false;
        try {
            safe = checking.join();
        } catch (RuntimeException e) {
            SlopBosses.LOGGER.warn("Can't read back what was saved of {}", shape.id(), e);
        }
        checking = null;
        if (safe) {
            drop();
        }
    }

    /**
     * The game says that it has saved the world. That can be half true: it leaves out chunks that
     * it has only just saved, and only logs it when the disk is full. So the disk is asked. If it
     * lacks anything, the files stay until the next time.
     */
    void saved() {
        if (stage != Stage.SAVING
                || checking != null
                || isKept()
                || level.noSave
                || !level.getServer().isRunning()) {
            return;
        }
        Map<UUID, ChunkPos> expected = new HashMap<>();
        for (UUID name : things.entities().keySet()) {
            Entity entity = level.getEntity(name);
            boolean ridden =
                    entity == null || entity.getRootVehicle().hasExactlyOnePlayerPassenger();
            if (!carried.contains(name) || !ridden) {
                expected.put(name, entity == null ? where(name) : entity.chunkPosition());
            }
        }
        checking =
                SavedToDisk.flush(level)
                        .thenApplyAsync(
                                flushed ->
                                        chunks.all().stream()
                                                        .noneMatch(at ->
                                                                BreakMarks.has(
                                                                        SavedToDisk.chunk(
                                                                                level, at),
                                                                        id))
                                                && expected.entrySet().stream()
                                                        .allMatch(entry ->
                                                                SavedToDisk.entities(
                                                                                level,
                                                                                entry.getValue())
                                                                        .contains(entry.getKey())),
                                Util.ioPool())
                        // What was read may have come from what is still to be written.
                        .thenCompose(whole ->
                                whole
                                        ? SavedToDisk.flush(level).thenApply(flushed -> true)
                                        : CompletableFuture.completedFuture(false));
    }

    /** The world can still be read, but not for much longer. */
    void stopping() {
        if (checking != null) {
            checking.handle((done, failed) -> null).join();
        }
    }

    /** Its files stay. The next start finds out whether they are still needed. */
    void stopped() {
        settle();
        if (stage == Stage.WARNING && earlier != null && !hasFiles()) {
            earlier.writeChanges();
        } else if (stage != Stage.GONE && (stage != Stage.WARNING || earlier != null)) {
            // Not all that it knows had to be on the disk before a chunk was saved.
            writeChanges();
        }
    }

    /** Waits for whatever is being written or deleted. */
    void settle() {
        if (writing != null) {
            writing.handle((done, failed) -> null).join();
        }
        if (stage != Stage.GONE) {
            noted();
        }
    }

    /** The warning was for nothing: it stays as it is. */
    private void callOff() {
        if (joint != null) {
            joint.callOff();
        }
        if (stage != Stage.WARNING) {
            // The others have taken it along.
            return;
        }
        if (again && !dry) {
            if (earlier != null) {
                earlier.noted();
            }
            over();
            chunks.release();
            landing.release();
            if (earlier != null && !hasFiles()) {
                takeBack(earlier);
            }
            earlier = null;
            stage = Stage.SAVING;
            // If that fails, it is tried again before anything is saved that needs it.
            writeChanges();
        } else {
            drop();
        }
    }

    /** The files are still those of the time before, so what they say counts. */
    private void takeBack(Part before) {
        before.noted();
        run = before.run;
        land = before.land;
        things = before.things;
        changes.clear();
        changes.putAll(before.changes);
        gone.clear();
        gone.addAll(before.gone);
        seen.clear();
        seen.putAll(before.seen);
        carried.clear();
        carried.addAll(before.carried);
        urgent = before.urgent;
        notes.clear();
        notes.addAll(before.notes);
        unwritten = before.unwritten;
        givenUp.addAll(before.givenUp);
    }

    /** Whether the disk knows all there is to know, so that another break can follow. */
    boolean isWritten() {
        return writeChanges();
    }

    /** Whether this one goes on with what the other had. */
    boolean follows(Part other) {
        return earlier == other;
    }

    /** Forgets it, files and all: it is whole, and the disk knows. */
    private void drop() {
        noted();
        chunks.release();
        landing.release();
        over();
        stage = Stage.GONE;
        if (dry) {
            return;
        }
        // Not before they are written, or they would come back.
        writing =
                (writing == null ? CompletableFuture.<Void>completedFuture(null) : writing)
                        .handleAsync(
                                (done, failed) -> {
                                    try {
                                        vault.delete();
                                    } catch (IOException e) {
                                        // Found at the next start, with nothing to mend.
                                        SlopBosses.LOGGER.warn(
                                                "Can't delete {}", vault.folder(), e);
                                    }
                                    return null;
                                },
                                Util.ioPool());
    }

    /** Whether nothing of it is left to do, not even a file to delete. */
    boolean isGone() {
        return stage == Stage.GONE && (writing == null || writing.isDone());
    }

    void unmark(ChunkPos at) {
        BreakMarks.set(level.getChunk(at.x, at.z), id, false);
    }

    /** For tests: as if the server had stopped at this moment. */
    void forget() {
        stopping();
        stopped();
        over();
        chunks.release();
        landing.release();
    }
}
