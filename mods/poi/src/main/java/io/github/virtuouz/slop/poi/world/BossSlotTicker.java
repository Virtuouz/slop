package io.github.virtuouz.slop.poi.world;

import io.github.virtuouz.slop.poi.SlopPoi;
import io.github.virtuouz.slop.poi.planner.data.Weighted;
import io.github.virtuouz.slop.poi.planner.plan.Box;
import io.github.virtuouz.slop.poi.planner.plan.Marker;
import io.github.virtuouz.slop.poi.planner.plan.Plan;
import io.github.virtuouz.slop.poi.planner.plan.Room;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructureStart;

/**
 * Fills the boss slots of places when a player comes near one. A slot is filled once: it is noted
 * as taken, and that is written to disk, before the boss is asked for. So a crash loses a boss
 * rather than bringing it twice.
 *
 * <p>Without a provider, and while one says not now, ordinary guards stand there instead. They come
 * once.
 */
public final class BossSlotTicker {
    /** How near a player has to come, in blocks. */
    static final int RANGE = 24;

    private static final int EVERY = 20;
    private static final int GUARDS = 3;

    /** How often a provider that throws is asked before the slot counts as declined. */
    private static final int TRIES = 5;

    /** The first pause after a failure, in ticks; each one after is four times as long. */
    private static final int PAUSE = 200;

    private record Wait(long until, int failures) {}

    /** Not saved: after a restart every open slot is simply asked again. */
    private static final Map<GlobalPos, Wait> WAITING = new HashMap<>();

    private static final boolean CORE = CoreBossSlots.present();

    private BossSlotTicker() {}

    static void register() {
        ServerTickEvents.END_SERVER_TICK.register(BossSlotTicker::tick);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> WAITING.clear());
    }

    private static void tick(MinecraftServer server) {
        if (server.getTickCount() % EVERY != 0) {
            return;
        }
        for (ServerLevel level : server.getAllLevels()) {
            if (level.getDifficulty() == Difficulty.PEACEFUL) {
                continue;
            }
            for (ServerPlayer player : level.players()) {
                if (!player.isSpectator()) {
                    near(level, player.blockPosition());
                }
            }
        }
    }

    /** Looks at the places in the loaded chunks around a player. */
    static void near(ServerLevel level, BlockPos player) {
        ChunkPos middle = new ChunkPos(player);
        int chunks = (RANGE + 15) / 16;
        Set<StructureStart> starts = new HashSet<>();
        for (int x = middle.x - chunks; x <= middle.x + chunks; x++) {
            for (int z = middle.z - chunks; z <= middle.z + chunks; z++) {
                if (level.getChunkSource().getChunkNow(x, z) != null) {
                    starts.addAll(
                            level.structureManager()
                                    .startsForStructure(
                                            new ChunkPos(x, z),
                                            structure -> structure instanceof PoiStructure));
                }
            }
        }
        for (StructureStart start : starts) {
            if (start.getPieces().get(0) instanceof PlanPiece piece && piece.place() != null) {
                place(level, piece.place().saved(), player);
            }
        }
    }

    private static void place(ServerLevel level, SavedPlace place, BlockPos player) {
        Plan plan = place.plan();
        for (Marker marker : plan.markers()) {
            if (marker.kind() != Marker.Kind.BOSS) {
                continue;
            }
            BlockPos pos =
                    place.origin().offset(marker.pos().x(), marker.pos().y(), marker.pos().z());
            if (pos.distSqr(player) <= RANGE * RANGE && level.isPositionEntityTicking(pos)) {
                slot(level, place, marker, pos, level.getGameTime());
            }
        }
    }

    /**
     * Fills one slot if it is open and not waiting.
     *
     * @param now the game time, which the pauses count in
     */
    static void slot(ServerLevel level, SavedPlace place, Marker marker, BlockPos pos, long now) {
        SlotMemory memory = SlotMemory.of(level);
        long key = pos.asLong();
        GlobalPos at = GlobalPos.of(level.dimension(), pos);
        Wait wait = WAITING.get(at);
        if (memory.taken(key) || wait != null && now < wait.until) {
            return;
        }
        ResourceLocation id = ResourceLocation.tryParse(marker.id());
        // Taken before anyone is asked, so that nothing asks a second time.
        memory.take(key);
        if (!CORE || id == null || !CoreBossSlots.Present.provided(id)) {
            guards(level, place, pos, memory);
            return;
        }
        Room room =
                place.plan().rooms().stream()
                        .filter(r -> r.spot() == marker.spot())
                        .findFirst()
                        .orElseThrow();
        BossAnswer answer =
                CoreBossSlots.Present.fill(
                        id,
                        level,
                        pos,
                        Direction.byName(marker.facing().name().toLowerCase(java.util.Locale.ROOT)),
                        bounds(place.origin(), room.box()),
                        ResourceLocation.parse(place.plan().poi()));
        switch (answer) {
            case FILLED -> {
                WAITING.remove(at);
                // Written only now, not at every ask: it writes all changed data of the world. A
                // boss still never comes twice. The slot has been taken in memory since before the
                // ask, so whatever saves the world meanwhile saves that too. And chunks are saved
                // by this thread, so none with the boss reaches the disk before this line has
                // written the slot (a write that is done when it returns). A crash before that
                // loses the boss with its chunk.
                level.getDataStorage().save();
            }
            case DECLINED -> {
                WAITING.remove(at);
                guards(level, place, pos, memory);
            }
            case NOT_NOW -> {
                memory.release(key);
                WAITING.put(at, new Wait(now + PAUSE, 0));
                guards(level, place, pos, memory);
            }
            case FAILED -> {
                int failures = wait == null ? 1 : wait.failures + 1;
                if (failures < TRIES) {
                    memory.release(key);
                    long pause = (long) PAUSE << 2 * (failures - 1);
                    WAITING.put(at, new Wait(now + pause, failures));
                } else {
                    SlopPoi.LOGGER.warn(
                            "Gave up on the boss {} at {} after {} failures", id, pos, failures);
                    WAITING.remove(at);
                    guards(level, place, pos, memory);
                }
            }
        }
    }

    private static BoundingBox bounds(BlockPos origin, Box box) {
        BlockPos from = origin.offset(box.from().x(), box.from().y(), box.from().z());
        return BoundingBox.fromCorners(
                from, from.offset(box.width() - 1, box.height() - 1, box.length() - 1));
    }

    /** A few of the history's mobs around the slot, if it has any, and only the first time. */
    private static void guards(
            ServerLevel level, SavedPlace place, BlockPos pos, SlotMemory memory) {
        List<Weighted> mobs = place.history().mobs();
        if (!memory.guard(pos.asLong()) || mobs.isEmpty()) {
            return;
        }
        Random random = new Random(place.plan().seed() ^ pos.asLong());
        List<BlockPos> spots = new ArrayList<>();
        for (BlockPos spot : BlockPos.withinManhattan(pos, 2, 0, 2)) {
            spots.add(spot.immutable());
        }
        int left = GUARDS;
        for (int i = 0; i < spots.size() && left > 0; i++) {
            BlockPos spot = spots.get(i);
            EntityType<?> type =
                    BuiltInRegistries.ENTITY_TYPE
                            .getOptional(ResourceLocation.parse(Weighted.pick(mobs, random)))
                            .orElse(null);
            if (type == null
                    || !level.noCollision(
                            type.getSpawnAABB(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5))
                    || level.getBlockState(spot.below()).getCollisionShape(level, spot).isEmpty()) {
                continue;
            }
            if (type.create(level) instanceof Mob mob) {
                mob.moveTo(
                        spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, random.nextInt(360), 0);
                mob.setPersistenceRequired();
                mob.finalizeSpawn(
                        level, level.getCurrentDifficultyAt(spot), MobSpawnType.STRUCTURE, null);
                level.addFreshEntityWithPassengers(mob);
                left--;
            }
        }
    }
}
