package io.github.virtuouz.slop.bosses.shatter;

import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.net.ShakeMessage;
import io.github.virtuouz.slop.bosses.placed.PlacedBlocks;
import io.github.virtuouz.slop.bosses.reset.ArenaReset;
import io.github.virtuouz.slop.bosses.reset.ArenaRules;
import io.github.virtuouz.slop.bosses.reset.Contents;
import io.github.virtuouz.slop.bosses.reset.PathNotices;
import io.github.virtuouz.slop.bosses.shatter.BreakMessages.Piece;
import io.github.virtuouz.slop.bosses.shatter.Tiles.Tile;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;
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

    // While the game saves it.
    private final Set<ChunkPos> unsaved = new HashSet<>();
    private boolean chunksSaved;
    @Nullable private CompletableFuture<Void> flushing;
    private int saves;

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
            before.chunks.release();
            before.stage = Stage.GONE;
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

    /** Whether some of it is missing, or will be. */
    boolean isOpen() {
        return !dry && stage != Stage.SAVING && stage != Stage.GONE;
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

    /** On the ground that stays, for what must not fall into the void. */
    private Vec3 safe(Vec3 was) {
        Vec3 at = shape.safe(was);
        int y =
                level.getHeight(
                        Heightmap.Types.MOTION_BLOCKING,
                        (int) Math.floor(at.x),
                        (int) Math.floor(at.z));
        return new Vec3(at.x, y + 0.1, at.z);
    }

    // Each tick.

    void tick(long deadline) {
        long start = ArenaReset.nanos();
        int before = ticks;
        switch (stage) {
            case WARNING -> warning(deadline);
            case BREAKING -> breaking(deadline);
            case RESTORING -> restoring(deadline);
            case SAVING -> saving();
            default -> {}
        }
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
        if (loaded && !counted()) {
            ticks++;
            read(deadline);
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
        if (age < shape.warningTicks()) {
            return;
        }
        if (dry) {
            if (counted()) {
                callOff();
            }
        } else if (loaded && writing != null && writing.isDone()) {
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
                                stage == Stage.WARNING ? -1 : since));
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
                }
            }
        }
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

    /** The entities of a chunk that come back. */
    private List<Entity> entities(ChunkPos in) {
        AABB box =
                new AABB(
                        in.getMinBlockX(),
                        shape.minY(),
                        in.getMinBlockZ(),
                        in.getMaxBlockX() + 1,
                        shape.maxY() + 1,
                        in.getMaxBlockZ() + 1);
        return level.getEntities(
                (Entity) null,
                box,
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
        CompoundTag held = things.save(id);
        // The land last: with it, all of it counts. It isn't changed any more from here on.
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
        Part part =
                new Part(
                        level,
                        tag.getUUID("part"),
                        BreakShape.parse(
                                ResourceLocation.parse(tag.getString("id")),
                                tag.getString("shape")),
                        ArenaRules.load(level, tag.getCompound("rules")),
                        tag.getBoolean("clears_built"),
                        new Vec3(tag.getDouble("x"), tag.getDouble("y"), tag.getDouble("z")),
                        others,
                        false);
        var known = level.holderLookup(Registries.BLOCK);
        part.land = Land.load(tag, known);
        CompoundTag held = vault.read(Vault.THINGS);
        if (!held.getUUID("part").equals(part.id)) {
            throw new IllegalStateException("the two files don't belong together");
        }
        part.things = Things.load(held, known);
        part.chunk = part.chunks.all().size();
        part.order();
        part.stage = Stage.BROKEN;
        return part;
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
        for (ChunkPos at : chunks.all()) {
            collect(level.getChunk(at.x, at.z), now);
        }
        if (!now.equals(things)) {
            try {
                // Here and now: a chunk could be saved without its chest at any later moment.
                vault.write(Vault.THINGS, now.save(id));
            } catch (IOException e) {
                SlopBosses.LOGGER.error("{} stays as it is", shape.id(), e);
                callOff();
                return;
            }
            things = now;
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
                found.ejectPassengers();
                found.discard();
            }
        }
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

    private void sound(SoundEvent event, float volume, float pitch) {
        level.playSound(null, blow.x, blow.y, blow.z, event, SoundSource.HOSTILE, volume, pitch);
    }

    private void breaking(long deadline) {
        ticks++;
        // The wave waits for the work, so that what players are shown is where it really is.
        if (cursor >= tiles.size() || tiles.get(cursor).away() > since * shape.breakSpeed() / 20) {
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
        fly(false);
        if (ticks % 8 == 0) {
            sound(SoundEvents.GENERIC_EXPLODE.value(), 6, 0.5F + 0.1F * (ticks % 3));
            ShakeMessage.send(level, blow, 160, 0.5F, 12);
        }
        if (cursor >= tiles.size()) {
            enter(Stage.BROKEN);
            chunks.release();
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
        // A tower is drawn as a whole.
        boolean seen = !tile.falls() && near(tile);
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
                if (land.get(at) == state) {
                    if (seen) {
                        piece(at, state);
                    }
                } else if (!contents.empty(at, state)) {
                    return false;
                } else if (!rules.goes(in, at, state)) {
                    // Built since the warning, and not ours to delete.
                    asItem(at, state);
                }
                put(at, AIR);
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
        changed++;
    }

    private void asItem(BlockPos pos, BlockState state) {
        Block.getDrops(state, level, pos, level.getBlockEntity(pos))
                .forEach(stack -> contents.drop(Vec3.atCenterOf(pos), stack));
    }

    // Blocks that fly, for the eye only.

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

    /** Some of the surface, and a few from within. */
    private void piece(BlockPos pos, BlockState state) {
        boolean surface = land.get(pos.above()).isAir();
        int dice = (int) (pos.asLong() * 0x9E3779B97F4A7C15L >>> 40) & 255;
        if (dice < (surface ? 36 : 2)) {
            pieces.add(new Piece(pos, state));
        }
    }

    private void fly(boolean rising) {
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
                BreakMessages.send(
                        player, new BreakMessages.Pieces(shape.line(blow), rising, close));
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
            case BREAKING, BROKEN -> {
                over();
                left.clear();
                tiles = back;
                tiles.forEach(tile -> left.addTo(tile.chunk().toLong(), 1));
                enter(Stage.RESTORING);
            }
            default -> {}
        }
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
        fly(true);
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
        if (!BreakMarks.has(in, id)) {
            // As it was, or already mended.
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
        if (!contents.empty(pos, now)) {
            return false;
        }
        if (!goes) {
            asItem(pos, now);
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
            lift(living);
        }
    }

    private void lift(LivingEntity living) {
        Entity stuck = living.getRootVehicle();
        if (free(stuck, stuck.getBoundingBox())) {
            if (living instanceof ServerPlayer player
                    && !player.isFallFlying()
                    && !player.getAbilities().flying
                    && free(player, player.getBoundingBox().move(0, -1.5, 0))) {
                player.resetFallDistance();
                player.addEffect(
                        new MobEffectInstance(MobEffects.SLOW_FALLING, 60, 0, true, false));
            }
            return;
        }
        for (int y = stuck.getBlockY() + 1; y <= level.getMaxBuildHeight() + 1; y++) {
            if (free(stuck, stuck.getBoundingBox().move(0, y - stuck.getY(), 0))) {
                stuck.teleportTo(stuck.getX(), y, stuck.getZ());
                stuck.setDeltaMovement(Vec3.ZERO);
                stuck.hurtMarked = true;
                stuck.resetFallDistance();
                living.resetFallDistance();
                break;
            }
        }
    }

    private boolean free(Entity entity, AABB box) {
        return !level.getBlockCollisions(entity, box.deflate(1.0E-4)).iterator().hasNext();
    }

    /**
     * The last of a chunk, in one tick: what holds something, and the mark goes. So the chunk is
     * never saved with a chest and with the mark that would bring the chest once more.
     */
    private void finish(ChunkPos at) {
        LevelChunk in = level.getChunk(at.x, at.z);
        if (BreakMarks.has(in, id)) {
            things.blocks()
                    .forEach((pos, held) -> {
                        if (pos.getX() >> 4 != at.x || pos.getZ() >> 4 != at.z) {
                            return;
                        }
                        contents.allow(Integer.MAX_VALUE);
                        clear(in, pos, in.getBlockState(pos), true);
                        put(pos, held.state());
                        BlockEntity entity = level.getBlockEntity(pos);
                        if (entity != null) {
                            entity.loadWithComponents(held.data(), level.registryAccess());
                            entity.setChanged();
                            level.sendBlockUpdated(
                                    pos, held.state(), held.state(), Block.UPDATE_CLIENTS);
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
        for (CompoundTag held : things.entities().values()) {
            ListTag place = held.getList("Pos", Tag.TAG_DOUBLE);
            if ((int) Math.floor(place.getDouble(0)) >> 4 == at.x
                    && (int) Math.floor(place.getDouble(2)) >> 4 == at.z
                    && level.getEntity(held.getUUID("UUID")) == null) {
                Entity entity = EntityType.loadEntityRecursive(held.copy(), level, one -> one);
                if (entity != null) {
                    level.addFreshEntity(entity);
                }
            }
        }
    }

    private void restored() {
        enter(Stage.SAVING);
        unsaved.addAll(chunks.all());
        for (ServerPlayer player : level.players()) {
            if (mine(player.blockPosition())) {
                lift(player);
            }
        }
        IslandBreaks.whole(level, shape.id());
    }

    // Until the disk knows.

    private void saving() {
        if (flushing != null) {
            if (flushing.isCompletedExceptionally()) {
                // The files stay, and the next time the world is saved it is tried again.
                flushing = null;
            } else if (flushing.isDone()) {
                drop();
            }
            return;
        }
        if (chunksSaved) {
            return;
        }
        unsaved.removeIf(at -> {
            LevelChunk in = level.getChunkSource().getChunkNow(at.x, at.z);
            return in == null || !in.isUnsaved();
        });
        if (unsaved.isEmpty()) {
            chunksSaved = true;
            chunks.release();
        }
    }

    /** The game has just saved the world. */
    void saved() {
        if (stage != Stage.SAVING || flushing != null) {
            return;
        }
        saving();
        // A chunk that changes all the time was saved by the second time, too.
        if (chunksSaved || ++saves > 1) {
            chunks.release();
            flushing = SavedToDisk.flush(level);
        }
    }

    /** The world was saved for good, as the server stops. */
    void stopped() {
        if (stage == Stage.SAVING || stage == Stage.WARNING) {
            drop();
        }
        settle();
    }

    /** Waits for whatever is being written or deleted. */
    void settle() {
        if (writing != null) {
            writing.handle((done, failed) -> null).join();
        }
    }

    /** The warning was for nothing: it stays as it is. */
    private void callOff() {
        if (again && !dry) {
            over();
            unsaved.addAll(chunks.all());
            stage = Stage.SAVING;
        } else {
            drop();
        }
    }

    /** Forgets it, files and all: it is whole, and the disk knows. */
    private void drop() {
        chunks.release();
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
        settle();
        over();
        chunks.release();
    }
}
