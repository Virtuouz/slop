package io.github.virtuouz.slop.poi.world;

import com.mojang.authlib.GameProfile;
import io.github.virtuouz.slop.poi.SlopPoi;
import io.github.virtuouz.slop.poi.planner.Planner;
import io.github.virtuouz.slop.poi.planner.Recipe;
import io.github.virtuouz.slop.poi.planner.Review;
import io.github.virtuouz.slop.poi.planner.data.Trial;
import io.github.virtuouz.slop.poi.planner.plan.Box;
import io.github.virtuouz.slop.poi.planner.plan.Marker;
import io.github.virtuouz.slop.poi.planner.plan.Opening;
import io.github.virtuouz.slop.poi.planner.plan.Plan;
import io.github.virtuouz.slop.poi.planner.plan.Room;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.LockSupport;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.DisconnectionDetails;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.ChatVisiblity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.TrialSpawnerBlock;
import net.minecraft.world.level.block.entity.TrialSpawnerBlockEntity;
import net.minecraft.world.level.block.entity.trialspawner.TrialSpawnerState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.phys.AABB;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** The dungeons as built: what a chunk of them costs, and a trial from its first mob to its pay. */
public final class DungeonGameTest implements FabricGameTest {
    private static final Set<String> DUNGEONS =
            Set.of(
                    "slop_places:weavers_prospect",
                    "slop_places:poisoned_cistern",
                    "slop_places:choir_below");
    private static final Logger LOGGER = LoggerFactory.getLogger("slop_places_test");

    private static KeysGameTest.Built build(ServerLevel level, String poi, long seed, BlockPos at) {
        Recipe recipe = SlopPoi.catalog().recipes().get(poi);
        long start = System.nanoTime();
        Plan plan =
                Planner.standard()
                        .plan(recipe, Review.site(recipe, seed, Integer.MAX_VALUE), seed)
                        .plan()
                        .orElseThrow();
        long planned = System.nanoTime();
        SavedPlace place =
                new SavedPlace(
                        at,
                        plan,
                        recipe.styles().get(plan.theme().style()),
                        recipe.histories().get(plan.theme().history()));
        Prepared prepared = Prepared.of(place);
        long ready = System.nanoTime();
        List<Long> chunks = new ArrayList<>();
        ChunkPos.rangeClosed(
                        new ChunkPos(at.offset(-2, 0, -2)), new ChunkPos(at.offset(130, 0, 130)))
                .forEach(chunk -> {
                    level.setChunkForced(chunk.x, chunk.z, true);
                    level.getChunk(chunk.x, chunk.z);
                    BoundingBox area =
                            new BoundingBox(
                                    chunk.getMinBlockX(),
                                    level.getMinBuildHeight(),
                                    chunk.getMinBlockZ(),
                                    chunk.getMaxBlockX(),
                                    level.getMaxBuildHeight() - 1,
                                    chunk.getMaxBlockZ());
                    long before = System.nanoTime();
                    PoiWorld.BUILDER.build(prepared, new WorldCanvas(level, area, place));
                    chunks.add((System.nanoTime() - before) / 1000);
                });
        chunks.sort(null);
        LOGGER.info(
                "{}: {} rooms, planned in {} ms, prepared in {} ms, {} chunks, a chunk {} us in the"
                        + " middle and {} us at most",
                poi,
                plan.rooms().size(),
                (planned - start) / 1_000_000,
                (ready - planned) / 1_000_000,
                chunks.size(),
                chunks.get(chunks.size() / 2),
                chunks.get(chunks.size() - 1));
        return new KeysGameTest.Built(plan, at);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 4000, batch = "slopPlacesDungeonSmall")
    public void theNestIsFoughtAndPays(GameTestHelper helper) {
        trial(helper, "slop_places:weavers_prospect", new BlockPos(7000, 80, 7000));
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 4000, batch = "slopPlacesDungeonMiddle")
    public void theWheelIsFoughtAndPays(GameTestHelper helper) {
        trial(helper, "slop_places:poisoned_cistern", new BlockPos(7500, 80, 7000));
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 4000, batch = "slopPlacesDungeonLarge")
    public void theChoirIsFoughtAndPays(GameTestHelper helper) {
        trial(helper, "slop_places:choir_below", new BlockPos(8000, 80, 8000));
    }

    /** What planning and building cost while the world is made, part by part, in microseconds. */
    private static Map<String, List<Long>> listen() {
        Map<String, List<Long>> cost = new ConcurrentHashMap<>();
        ThreadLocal<Long> since = new ThreadLocal<>();
        BiConsumer<String, Boolean> hook =
                (part, begins) -> {
                    if (begins) {
                        since.set(System.nanoTime());
                    } else {
                        cost.computeIfAbsent(
                                        part,
                                        key -> Collections.synchronizedList(new ArrayList<>()))
                                .add((System.nanoTime() - since.get()) / 1000);
                    }
                };
        FabricLoader.getInstance().getObjectShare().put("slop_core:perf", hook);
        return cost;
    }

    /**
     * The dungeons where the world has them: cost, size in the save, and the same when read back.
     */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 24000, batch = "slopPlacesDungeonNature")
    public void dungeonsComeWithTheWorld(GameTestHelper helper) {
        ServerLevel level = helper.getLevel().getServer().getLevel(Level.NETHER);
        Object before = FabricLoader.getInstance().getObjectShare().get("slop_core:perf");
        Map<String, List<Long>> cost = listen();
        List<FamilyGameTest.Found> all = new ArrayList<>();
        for (String set : List.of("slop_poi:places", "slop_places:landmarks")) {
            FamilyGameTest.natural(level, set)
                    .forEach((family, found) -> {
                        if (DUNGEONS.contains(family)) {
                            LOGGER.info("{} at {} spots", family, found.size());
                            found.stream().limit(3).forEach(all::add);
                        }
                    });
        }
        LOGGER.info("Before any dungeon was built: {}", summary(cost));
        List<String> wrong = new ArrayList<>();
        for (FamilyGameTest.Found one : all) {
            cost.clear();
            PlanPiece piece = (PlanPiece) one.start().getPieces().get(0);
            BoundingBox box = one.start().getBoundingBox();
            long start = System.nanoTime();
            int chunks = 0;
            for (int x = box.minX() >> 4; x <= box.maxX() >> 4; x++) {
                for (int z = box.minZ() >> 4; z <= box.maxZ() >> 4; z++) {
                    level.getChunk(x, z);
                    chunks++;
                }
            }
            CompoundTag saved =
                    one.start()
                            .createTag(
                                    StructurePieceSerializationContext.fromLevel(level),
                                    one.start().getChunkPos());
            LOGGER.info(
                    "{} at {}: {} rooms, {} chunks made in {} ms, {}, {} KB in the save",
                    one.family(),
                    box.getCenter().toShortString(),
                    piece.saved().plan().rooms().size(),
                    chunks,
                    (System.nanoTime() - start) / 1_000_000,
                    summary(cost),
                    saved.sizeInBytes() / 1024);
            leaks(level, piece.saved(), one.family(), wrong);
            hatch(level, piece.saved(), one.family(), wrong);
            // What a half-built dungeon goes on from after a restart.
            StructureStart back =
                    StructureStart.loadStaticStart(
                            StructurePieceSerializationContext.fromLevel(level),
                            saved,
                            level.getSeed());
            if (!((PlanPiece) back.getPieces().get(0))
                    .saved()
                    .plan()
                    .equals(piece.saved().plan())) {
                wrong.add(one.family() + " comes back from the save with another plan");
            }
        }
        if (before != null) {
            FabricLoader.getInstance().getObjectShare().put("slop_core:perf", before);
        }
        helper.assertTrue(!all.isEmpty(), "no dungeon at any spot");
        helper.assertTrue(wrong.isEmpty(), String.join("; ", wrong));
        helper.succeed();
    }

    /** The ladder of the way out goes up without a gap to a hatch with air over it. */
    private static void hatch(
            ServerLevel level, SavedPlace place, String family, List<String> wrong) {
        place.plan().openings().stream()
                .filter(opening -> opening.kind().equals(Opening.WAY_OUT))
                .forEach(opening -> {
                    var from = opening.box().from();
                    BlockPos pos = place.origin().offset(from.x(), from.y(), from.z());
                    int rungs = 0;
                    while (level.getBlockState(pos).is(Blocks.LADDER)) {
                        pos = pos.above();
                        rungs++;
                    }
                    boolean shut = level.getBlockState(pos).is(Blocks.IRON_TRAPDOOR);
                    boolean clear = level.getBlockState(pos.above()).getFluidState().isEmpty();
                    LOGGER.info(
                            "{}: way out of {} rungs, hatch {} at {}, {} over it",
                            family,
                            rungs,
                            shut,
                            pos.toShortString(),
                            level.getBlockState(pos.above()).getBlock());
                    if (!shut || !clear) {
                        wrong.add(family + " has no way out at " + pos.toShortString());
                    }
                });
    }

    private static String summary(Map<String, List<Long>> cost) {
        List<String> parts = new ArrayList<>();
        cost.forEach((part, times) -> {
            List<Long> sorted = new ArrayList<>(times);
            sorted.sort(null);
            parts.add(
                    "%s %d times, %d us in the middle, %d us at most"
                            .formatted(
                                    part,
                                    sorted.size(),
                                    sorted.get(sorted.size() / 2),
                                    sorted.get(sorted.size() - 1)));
        });
        return String.join("; ", parts);
    }

    /** What is alive there, those who belong to the place apart from others. */
    private static Map<String, Integer> kinds(ServerLevel level, AABB box) {
        Map<String, Integer> kinds = new TreeMap<>();
        for (Mob mob : level.getEntitiesOfClass(Mob.class, box, Mob::isAlive)) {
            String id = BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).getPath();
            kinds.merge(Watch.of(mob).isEmpty() ? id : id + " of the place", 1, Integer::sum);
        }
        return kinds;
    }

    /** How long ticks took, and how many mobs there were, since the last time it was asked. */
    private static final class Ticks {
        /** What a tick has on a real server, in nanoseconds. */
        private static final long TICK = 50_000_000;

        /** Two ticks' time, in microseconds. */
        private static final long SLOW = 100_000;

        private final ServerLevel level;
        private final List<Long> times = new ArrayList<>();
        private final List<Long> gaps = new ArrayList<>();
        private BoundingBox around;
        private volatile long began;
        private int mobs;
        private int before;
        private volatile boolean over;
        private volatile boolean ticking;

        Ticks(ServerLevel level, BoundingBox around) {
            this.level = level;
            this.around = around;
            watch(Thread.currentThread());
            ServerTickEvents.START_SERVER_TICK.register(server -> {
                long now = System.nanoTime();
                // Chunks are also worked on between two ticks.
                if (began > 0) {
                    gaps.add((now - began) / 1000);
                    // The test server doesn't wait, and no chunk would be made in time.
                    while (!over && now < began + TICK) {
                        LockSupport.parkNanos(began + TICK - now);
                        now = System.nanoTime();
                    }
                }
                began = now;
                ticking = true;
            });
            ServerTickEvents.END_SERVER_TICK.register(server -> {
                if (!over && began > 0) {
                    ticking = false;
                    long took = (System.nanoTime() - began) / 1000;
                    int there = alive();
                    if (took > SLOW) {
                        LOGGER.info(
                                "PLAYERS tick {} took {} us, {} mobs before and {} after it",
                                times.size(),
                                took,
                                before,
                                there);
                    }
                    times.add(took);
                    before = there;
                    mobs = Math.max(mobs, there);
                }
            });
        }

        /** What a tick that hangs is busy with, looked at from outside. */
        private void watch(Thread server) {
            Thread watcher =
                    new Thread(
                            () -> {
                                while (!over) {
                                    LockSupport.parkNanos(10 * TICK);
                                    if (ticking && System.nanoTime() - began > 10 * TICK) {
                                        StringBuilder text = new StringBuilder();
                                        for (StackTraceElement at : server.getStackTrace()) {
                                            text.append("\n    ").append(at);
                                        }
                                        LOGGER.info("PLAYERS a tick hangs in{}", text);
                                    }
                                }
                            },
                            "slow ticks");
            watcher.setDaemon(true);
            watcher.start();
        }

        private long chunks(boolean loaded) {
            return ChunkPos.rangeClosed(
                            new ChunkPos(around.minX() >> 4, around.minZ() >> 4),
                            new ChunkPos(around.maxX() >> 4, around.maxZ() >> 4))
                    .filter(at -> !loaded || level.hasChunk(at.x, at.z))
                    .count();
        }

        int alive() {
            return level.getEntitiesOfClass(Mob.class, AABB.of(around), Mob::isAlive).size();
        }

        String sum() {
            List<Long> sorted = new ArrayList<>(times);
            sorted.sort(null);
            String text =
                    "%d ticks, %d us in the middle, %d us for 95 of 100, worst %d us, %d us at most from tick to tick, at most %d mobs, %d of %d chunks there"
                            .formatted(
                                    sorted.size(),
                                    sorted.get(sorted.size() / 2),
                                    sorted.get(sorted.size() * 95 / 100),
                                    sorted.get(sorted.size() - 1),
                                    Collections.max(gaps),
                                    mobs,
                                    chunks(true),
                                    chunks(false));
            times.clear();
            gaps.clear();
            mobs = 0;
            return text;
        }
    }

    private static final int STAY = 900;

    /** How much ground there has to be over every ceiling. */
    private static final int COVER = 4;

    /** Whether stairs, a ladder or a room above open the ceiling at this column. */
    private static boolean planned(SavedPlace place, Box room, int x, int z) {
        int atX = room.from().x() + x;
        int atZ = room.from().z() + z;
        int y = room.from().y() + room.height();
        List<Box> open = new ArrayList<>();
        place.plan().stairs().forEach(stairs -> open.add(stairs.box()));
        place.plan().openings().forEach(opening -> open.add(opening.box()));
        place.plan().doors().forEach(door -> open.addAll(door.passage()));
        return open.stream()
                .anyMatch(box ->
                        atX >= box.from().x() - 1
                                && atX <= box.from().x() + box.width()
                                && atZ >= box.from().z() - 1
                                && atZ <= box.from().z() + box.length()
                                && y >= box.from().y() - 1
                                && y <= box.from().y() + box.height());
    }

    /**
     * Four players who come to the four corners of the largest dungeon at the same time, while its
     * land is still being made, and then stand in four rooms far from each other. Before that they
     * do the same where nothing is.
     */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 24000, batch = "slopPlacesDungeonPlayers")
    public void fourPlayersInFourCorners(GameTestHelper helper) {
        ServerLevel level = helper.getLevel().getServer().getLevel(Level.NETHER);
        FamilyGameTest.Found found =
                FamilyGameTest.natural(level, "slop_places:landmarks")
                        .getOrDefault("slop_places:choir_below", List.of())
                        .stream()
                        .reduce((a, b) -> b)
                        .orElse(null);
        helper.assertTrue(found != null, "no large dungeon at any spot");
        BoundingBox box = found.start().getBoundingBox();
        SavedPlace place = ((PlanPiece) found.start().getPieces().get(0)).saved();
        BlockPos[] corners = {
            new BlockPos(box.minX(), 0, box.minZ()),
            new BlockPos(box.maxX(), 0, box.minZ()),
            new BlockPos(box.minX(), 0, box.maxZ()),
            new BlockPos(box.maxX(), 0, box.maxZ())
        };
        List<ServerPlayer> players = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            ServerPlayer player = player(level);
            player.setGameMode(GameType.SURVIVAL);
            player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
            players.add(player);
        }
        // The test server has none of its own; 10 is what a server comes with.
        var list = level.getServer().getPlayerList();
        int saw = list.getViewDistance();
        list.setViewDistance(10);
        list.setSimulationDistance(10);
        Ticks ticks = new Ticks(level, box);
        helper.onEachTick(() -> players.forEach(DungeonGameTest::here));
        Map<String, List<Long>> cost = listen();
        // Far from every spot that was looked at.
        for (int i = 0; i < 4; i++) {
            hover(level, players.get(i), corners[i].offset(-20000, 0, -20000));
        }
        helper.runAfterDelay(
                STAY,
                () -> {
                    LOGGER.info("PLAYERS land without a place, being made: {}", ticks.sum());
                    for (int i = 0; i < 4; i++) {
                        hover(level, players.get(i), corners[i]);
                    }
                });
        helper.runAfterDelay(
                2 * STAY,
                () -> {
                    LOGGER.info(
                            "PLAYERS the dungeon, being made: {}; {}", ticks.sum(), summary(cost));
                    List<Room> rooms = new ArrayList<>();
                    for (BlockPos corner : corners) {
                        place.plan().rooms().stream()
                                .filter(room -> !rooms.contains(room))
                                .min(
                                        Comparator.comparingDouble(
                                                room -> middle(place, room).atY(0).distSqr(corner)))
                                .ifPresent(rooms::add);
                    }
                    for (int i = 0; i < 4; i++) {
                        Marker at = stand(place, rooms.get(i));
                        BlockPos to =
                                at == null
                                        ? middle(place, rooms.get(i))
                                        : place.origin()
                                                .offset(at.pos().x(), at.pos().y(), at.pos().z());
                        players.get(i)
                                .teleportTo(
                                        level, to.getX() + 0.5, to.getY(), to.getZ() + 0.5, 0, 0);
                    }
                });
        helper.runAfterDelay(
                3 * STAY,
                () -> {
                    LOGGER.info(
                            "PLAYERS in four corners of it: {}, now {}",
                            ticks.sum(),
                            kinds(level, AABB.of(box)));
                    ticks.over = true;
                    list.setViewDistance(saw);
                    list.setSimulationDistance(saw);
                    players.forEach(DungeonGameTest::leave);
                    helper.succeed();
                });
    }

    /** The game's own mock player counts as one in creative mode, whom no spawner minds. */
    private static ServerPlayer player(ServerLevel level) {
        var cookie =
                CommonListenerCookie.createInitial(
                        new GameProfile(UUID.randomUUID(), "delver"), false);
        // As far as a player sees by default on a server.
        ClientInformation sees =
                new ClientInformation(
                        "en_us", 10, ChatVisiblity.FULL, true, 0, HumanoidArm.RIGHT, false, false);
        ServerPlayer player =
                new ServerPlayer(level.getServer(), level, cookie.gameProfile(), sees);
        player.setInvulnerable(true);
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        player.updateOptions(sees);
        return player;
    }

    /** As a player leaves the game. Only taken off the list, they all stayed in memory. */
    static void leave(ServerPlayer player) {
        player.connection.onDisconnect(new DisconnectionDetails(Component.literal("gone")));
    }

    /** A mock player has no client that tells the world where it is, so no chunks would follow. */
    private static void here(ServerPlayer player) {
        player.setHealth(1000);
        player.serverLevel().getChunkSource().move(player);
    }

    private static void hover(ServerLevel level, ServerPlayer player, BlockPos at) {
        player.setNoGravity(true);
        player.teleportTo(level, at.getX(), 150, at.getZ(), 0, 0);
    }

    private static BlockPos middle(SavedPlace place, Room room) {
        var box = room.box();
        return place.origin()
                .offset(
                        box.from().x() + box.width() / 2,
                        box.from().y(),
                        box.from().z() + box.length() / 2);
    }

    /** Where a mob was planned there is room for a player. */
    private static Marker stand(SavedPlace place, Room room) {
        return place.plan().markers().stream()
                .filter(m -> m.spot() == room.spot())
                .filter(m -> m.kind() == Marker.Kind.MOB || m.kind() == Marker.Kind.POST)
                .findFirst()
                .orElse(null);
    }

    /** Caves and water that were there before must not open a room: every wall is whole. */
    private static void leaks(
            ServerLevel level, SavedPlace place, String family, List<String> wrong) {
        int wet = 0;
        int open = 0;
        int walls = 0;
        Set<BlockPos> planned = new HashSet<>();
        for (Marker marker : place.plan().markers()) {
            planned.add(
                    place.origin().offset(marker.pos().x(), marker.pos().y(), marker.pos().z()));
        }
        for (Room room : place.plan().rooms()) {
            var box = room.box();
            for (int x = -1; x <= box.width(); x++) {
                for (int z = -1; z <= box.length(); z++) {
                    for (int y = -1; y <= box.height(); y++) {
                        BlockPos pos =
                                place.origin()
                                        .offset(
                                                box.from().x() + x,
                                                box.from().y() + y,
                                                box.from().z() + z);
                        var state = level.getBlockState(pos);
                        boolean side =
                                x < 0
                                        || z < 0
                                        || y < 0
                                        || x == box.width()
                                        || z == box.length()
                                        || y == box.height();
                        if (side) {
                            walls++;
                            open += state.isAir() ? 1 : 0;
                        } else if (!state.getFluidState().isEmpty() && !planned.contains(pos)) {
                            LOGGER.info(
                                    "{}: {} at {} in {}",
                                    family,
                                    state.getBlock(),
                                    pos.toShortString(),
                                    place.plan().map().spots().get(room.spot()).room());
                            wet++;
                        }
                    }
                }
            }
        }
        // How much ground is over the ceilings, and whether any of their blocks is missing.
        int least = Integer.MAX_VALUE;
        int holes = 0;
        for (Room room : place.plan().rooms()) {
            var box = room.box();
            int roof = place.origin().getY() + box.from().y() + box.height();
            for (int x = 0; x < box.width(); x++) {
                for (int z = 0; z < box.length(); z++) {
                    int atX = place.origin().getX() + box.from().x() + x;
                    int atZ = place.origin().getZ() + box.from().z() + z;
                    int land = level.getHeight(Heightmap.Types.OCEAN_FLOOR, atX, atZ);
                    least = Math.min(least, land - 1 - roof);
                    if (level.getBlockState(new BlockPos(atX, roof, atZ)).isAir()
                            && !planned(place, box, x, z)) {
                        holes++;
                    }
                }
            }
        }
        LOGGER.info(
                "{}: at least {} blocks over a ceiling, {} holes in them", family, least, holes);
        if (least < COVER || holes > 0) {
            wrong.add(family + ": " + least + " blocks over a ceiling, " + holes + " holes");
        }
        LOGGER.info(
                "{}: {} of {} wall blocks open (doors and stairs), {} wet",
                family,
                open,
                walls,
                wet);
        if (wet > 0 || open * 20 > walls) {
            wrong.add(family + ": " + open + " of " + walls + " wall blocks open, " + wet + " wet");
        }
    }

    private static List<Mob> of(ServerLevel level, BlockPos spawner) {
        return level.getEntitiesOfClass(
                Mob.class,
                new AABB(spawner).inflate(10),
                mob -> mob.isAlive() && Watch.of(mob).isEmpty());
    }

    /** Where a player has room next to a spawner, which wants to see one. */
    private static BlockPos beside(ServerLevel level, BlockPos spawner) {
        return BlockPos.findClosestMatch(
                        spawner,
                        4,
                        2,
                        pos ->
                                level.getBlockState(pos).isAir()
                                        && level.getBlockState(pos.above()).isAir())
                .orElse(spawner.above());
    }

    private static void trial(GameTestHelper helper, String poi, BlockPos at) {
        ServerLevel level = helper.getLevel();
        // Test worlds have it off, and a trial spawner asks for it too.
        var spawning = level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING);
        spawning.set(true, level.getServer());
        KeysGameTest.Built place = build(level, poi, 3, at);
        // One of each kind of trial, each with a player of its own, all at the same time.
        Map<String, BlockPos> spawners = new TreeMap<>();
        int all = 0;
        for (Marker marker : place.plan().markers()) {
            if (marker.kind() == Marker.Kind.LOOT && marker.id().startsWith(Trial.SPAWNER)) {
                BlockPos pos = place.at(marker.pos().x(), marker.pos().y(), marker.pos().z());
                helper.assertTrue(
                        level.getBlockEntity(pos) instanceof TrialSpawnerBlockEntity,
                        "no trial spawner at " + pos);
                spawners.putIfAbsent(marker.table(), pos);
                all++;
            }
        }
        LOGGER.info("{}: {} trial spawners of the kinds {}", poi, all, spawners.keySet());
        helper.assertTrue(all >= 3, "only " + all + " trial spawners");
        List<ServerPlayer> players = new ArrayList<>();
        Map<String, Set<Mob>> slain = new TreeMap<>();
        spawners.forEach((id, pos) -> {
            ServerPlayer player = player(level);
            player.setGameMode(GameType.SURVIVAL);
            player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
            BlockPos by = beside(level, pos);
            player.teleportTo(level, by.getX() + 0.5, by.getY(), by.getZ() + 0.5, 0, 0);
            players.add(player);
            slain.put(id, new HashSet<>());
        });
        helper.onEachTick(() -> {
            players.forEach(DungeonGameTest::here);
            if (helper.getTick() % 20 == 0) {
                spawners.forEach((id, pos) -> {
                    for (Mob mob : of(level, pos)) {
                        mob.kill();
                        slain.get(id).add(mob);
                    }
                });
            }
        });
        helper.succeedWhen(() -> {
            spawners.forEach((id, pos) -> {
                int total = SlopPoi.catalog().trial(id).orElseThrow().total();
                int fought = slain.get(id).size();
                TrialSpawnerState state =
                        level.getBlockState(pos).getValue(TrialSpawnerBlock.STATE);
                helper.assertTrue(
                        state == TrialSpawnerState.COOLDOWN,
                        id
                                + " is still "
                                + state
                                + " after "
                                + fought
                                + " of "
                                + total
                                + ", near it "
                                + kinds(level, new AABB(pos).inflate(16)));
                helper.assertTrue(
                        fought >= total, id + ": only " + fought + " of " + total + " came");
                helper.assertTrue(
                        !level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(6))
                                .isEmpty(),
                        id + " paid nothing");
            });
            slain.forEach((id, mobs) -> LOGGER.info("{}: {} slain, paid", id, mobs.size()));
            players.forEach(DungeonGameTest::leave);
            spawning.set(false, level.getServer());
        });
    }
}
