package io.github.virtuouz.slop.events;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.virtuouz.slop.core.api.config.ConfigFile;
import io.github.virtuouz.slop.core.api.memory.Facts;
import io.github.virtuouz.slop.core.api.memory.Signal;
import io.github.virtuouz.slop.core.api.memory.Signals;
import io.github.virtuouz.slop.core.api.placed.PlacedBlocks;
import io.github.virtuouz.slop.core.api.scene.SceneStorage;
import io.github.virtuouz.slop.core.api.scene.Scenes;
import io.github.virtuouz.slop.core.impl.loot.BagStore;
import io.github.virtuouz.slop.core.impl.loot.Bags;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.Vec3;

@SuppressWarnings("removal")
public final class EventsGameTest implements FabricGameTest {
    private static final ResourceLocation EXAMPLE = SlopEvents.id("example");
    private static final ResourceLocation SKY = ResourceLocation.parse("test:sky");
    private static final ResourceLocation WAVE = ResourceLocation.parse("test:wave");

    static ServerPlayer join(GameTestHelper h, BlockPos pos) {
        var player = h.makeMockServerPlayerInLevel();
        player.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0, 0);
        return player;
    }

    static void leave(ServerPlayer player) {
        player.serverLevel().getServer().getPlayerList().remove(player);
    }

    static EventBook reset(ServerLevel level) {
        var old = EventBook.of(level.getServer());
        old.shutdown();
        var fresh = new EventBook(level.getServer(), new CompoundTag());
        level.getDataStorage().set("slop_events", fresh);
        return fresh;
    }

    // Exercise the actual SavedData writer and read the compressed file with no live objects.
    static EventBook restart(GameTestHelper h, EventBook book, boolean crash) throws IOException {
        var level = h.getLevel();
        var file = Files.createTempFile("events", ".dat");
        if (!crash) book.shutdown();
        h.assertTrue(book.isDirty(), "State was not marked for saving");
        book.save(file.toFile(), level.registryAccess());
        if (crash) book.shutdown();
        var tag = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap()).getCompound("data");
        Files.delete(file);
        var back = new EventBook(level.getServer(), tag);
        level.getDataStorage().set("slop_events", back);
        return back;
    }

    static int bags(ServerPlayer player) {
        return player.getInventory().countItem(Items.TRIAL_KEY);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void shippedExampleSurvivesEachPhase(GameTestHelper h) throws IOException {
        var level = h.getLevel();
        var server = level.getServer();
        var pos = h.absolutePos(new BlockPos(2, 2, 2));
        var player = join(h, pos);
        var book = reset(level);
        h.assertTrue(
                book.definitions.containsKey(EXAMPLE) && !book.start(EXAMPLE, player),
                "Example missing or enabled");
        var config = SlopEvents.CONFIG;
        try {
            SlopEvents.CONFIG =
                    new ConfigFile<>(
                            "test",
                            Path.of("unused"),
                            EventSettings.CODEC,
                            new EventSettings(List.of(), 16, 100));
            book.reload();
            h.assertTrue(book.start(EXAMPLE, player), "Could not start example");
            level.random.setSeed(222L);
            for (int phase = 0; phase < 3; phase++) {
                book.tick();
                var before = book.running.get(EXAMPLE);
                h.assertTrue(
                        before.phase == phase && before.ticks == 1, "Did not enter phase " + phase);
                if (phase != 1) {
                    h.assertTrue(!Scenes.running(level).isEmpty(), "Missing core scene");
                    var stored =
                            SceneStorage.of(level, level.getDataStorage())
                                    .save(new CompoundTag(), level.registryAccess());
                    h.assertTrue(
                            stored.getList("runs", Tag.TAG_COMPOUND).isEmpty(),
                            "Scene could outlive event");
                }
                book = restart(h, book, phase == 1);
                h.assertTrue(Scenes.running(level).isEmpty(), "Stale scene");
                book.tick();
                var after = book.running.get(EXAMPLE);
                h.assertTrue(
                        after.run.equals(before.run)
                                && after.phase == phase
                                && after.ticks == 2
                                && after.elapsed == before.elapsed + 1,
                        "Lost phase clock");
                if (phase == 1)
                    h.assertTrue(after.waves.save().size() == 2, "Lost or repeated wave");
                for (int i = 0;
                        i < 601 && book.running.containsKey(EXAMPLE) && after.phase == phase;
                        i++) book.tick();
            }
            var fact = SlopEvents.id("survived_example");
            h.assertTrue(
                    book.running.isEmpty() && Scenes.running(level).isEmpty(),
                    "Example did not end");
            h.assertTrue(
                    bags(player) == 1
                            && Facts.world(server).happened(fact)
                            && Facts.player(server, player.getUUID()).happened(fact),
                    "Reward or record missing");
            h.assertTrue(
                    restart(h, book, false).running.isEmpty() && bags(player) == 1,
                    "Completed run replayed");
        } finally {
            SlopEvents.CONFIG = config;
            reset(level);
            leave(player);
        }
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void lateJoinDimensionChangeAndLastDeparture(GameTestHelper h) throws IOException {
        var level = h.getLevel();
        var server = level.getServer();
        var book = reset(level);
        var pos = h.absolutePos(new BlockPos(1, 2, 1));
        var signal = new Signal(ResourceLocation.parse("test:begin"), Map.of(), Set.of());
        Signals.send(server, signal);
        h.assertTrue(book.running.isEmpty(), "Started without a player");
        var first = join(h, pos);
        Signals.send(server, signal);
        book.tick();
        var run = book.running.get(SKY);
        var old = TestEffects.SKY.get(run.run);
        h.assertTrue(
                old.shouldCreateWorldFog()
                        && old.shouldDarkenScreen()
                        && old.getPlayers().contains(first),
                "Missing sky");
        book = restart(h, book, false);
        leave(first);
        book.tick();
        h.assertTrue(
                book.running.get(SKY).ticks == 1
                        && TestEffects.SKY.isEmpty()
                        && old.getPlayers().isEmpty(),
                "Offline time or stale effects");
        first = join(h, pos);
        book.tick();
        var second = join(h, pos);
        book.tick();
        var bar = TestEffects.SKY.get(run.run);
        h.assertTrue(
                bar.getPlayers().size() == 2 && book.running.get(SKY).status().contains("Dusk"),
                "Late join missed phase");
        second.teleportTo(server.getLevel(Level.NETHER), 0, 100, 0, 0, 0);
        book.tick();
        h.assertTrue(
                !bar.getPlayers().contains(second) && bar.getPlayers().contains(first),
                "Effects crossed dimensions");
        second.teleportTo(level, pos.getX(), pos.getY(), pos.getZ(), 0, 0);
        book.tick();
        h.assertTrue(bar.getPlayers().contains(second), "No effects on return");
        leave(first);
        book.tick();
        h.assertTrue(bar.getPlayers().size() == 1, "Disconnected viewer");
        leave(second);
        book.tick();
        h.assertTrue(
                book.running.isEmpty()
                        && TestEffects.SKY.isEmpty()
                        && Scenes.running(level).isEmpty(),
                "Last departure left effects");
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void twoRunsCommandsAndMissingProvider(GameTestHelper h)
            throws IOException, CommandSyntaxException {
        var level = h.getLevel();
        var server = level.getServer();
        var book = reset(level);
        var player = join(h, h.absolutePos(new BlockPos(2, 2, 2)));
        var source = player.createCommandSourceStack().withPermission(2);
        var commands = server.getCommands().getDispatcher();
        h.assertTrue(
                commands.execute("slop_events list", source) >= 4
                        && commands.execute("slop_events why test:sky", source) == 1,
                "list or why");
        h.assertTrue(
                commands.execute("slop_events start test:sky", source) == 1
                        && commands.execute("slop_events why test:sky", source) == 0,
                "start or duplicate");
        h.assertTrue(commands.execute("slop_events start test:wave", source) == 1, "Second event");
        level.random.setSeed(222L);
        book.tick();
        h.assertTrue(TestEffects.SKY.size() == 2, "Shared effects");
        commands.execute("slop_events stop test:wave", source);
        h.assertTrue(
                TestEffects.SKY.size() == 1 && bags(player) == 0, "Stop affected both or paid");
        commands.execute("slop_events skip test:sky", source);
        h.assertTrue(TestEffects.SKY.isEmpty() && book.running.get(SKY).phase == 1, "Skip");
        Facts.world(server).record(ResourceLocation.parse("test:done"));
        book.tick();
        h.assertTrue(book.running.isEmpty(), "Fact wait");
        var timer = ResourceLocation.parse("test:timer");
        book.start(timer, player);
        book.start(SKY, player);
        book.tick();
        TestEffects.installed = false;
        try {
            book = restart(h, book, true);
            h.assertTrue(
                    TestEffects.SKY.isEmpty()
                            && !book.running.containsKey(SKY)
                            && book.running.containsKey(timer),
                    "Missing mod broke unrelated run");
            book.tick();
            book.tick();
            h.assertTrue(book.running.isEmpty(), "End clock");
        } finally {
            TestEffects.installed = true;
            book.reload();
            leave(player);
        }
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void onlyBadFilesStayOff(GameTestHelper h) {
        var level = h.getLevel();
        var book = reset(level);
        var player = join(h, h.absolutePos(new BlockPos(2, 2, 2)));
        var errors = Map.copyOf(book.problems);
        book.reload();
        h.assertTrue(errors.equals(book.problems), "Reload changed the broken files");
        for (String name : List.of("missing", "malformed", "dangerous", "broken")) {
            var id = ResourceLocation.parse("test:" + name);
            h.assertTrue(
                    book.problems.containsKey(id) && !book.start(id, player), "Accepted " + name);
        }
        h.assertTrue(
                book.problems.get(ResourceLocation.parse("test:missing")).contains("absent:boss"),
                "Missing id lost");
        var bad = ResourceLocation.parse("test:failure");
        book.start(bad, player);
        book.start(SKY, player);
        book.tick();
        h.assertTrue(
                book.problems.containsKey(bad)
                        && book.running.size() == 1
                        && TestEffects.SKY.size() == 1,
                "Action error leaked");
        book.stop(book.running.get(SKY), false);
        h.assertTrue(TestEffects.SKY.isEmpty(), "Partial start leaked");
        leave(player);
        h.succeed();
    }

    static List<Mob> mobs(ServerLevel level, UUID run) {
        var result = new ArrayList<Mob>();
        for (var entity : level.getAllEntities())
            if (entity instanceof Mob mob && run.equals(((EventMob) mob).slopEvents$owner()))
                result.add(mob);
        return result;
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void wavesAreHiddenCappedAndTransient(GameTestHelper h) throws IOException {
        var level = h.getLevel();
        var book = reset(level);
        var base = h.absolutePos(new BlockPos(2, 12, 2));
        var pos = new BlockPos((base.getX() & ~15) + 8, base.getY(), (base.getZ() & ~15) + 8);
        var forced = new HashSet<>(level.getForcedChunks());
        for (var floor : BlockPos.betweenClosed(pos.offset(-8, -1, -8), pos.offset(8, -1, 8)))
            level.setBlockAndUpdate(floor, Blocks.STONE.defaultBlockState());
        var player = join(h, pos);
        var target = pos.east(5);
        var box = EntityType.SPIDER.getDimensions().makeBoundingBox(Vec3.atBottomCenterOf(target));
        h.assertTrue(!SpawnSites.fits(level, target, box, EntityType.SPIDER), "Visible");
        for (var block : BlockPos.betweenClosed(pos.offset(-2, 0, -2), pos.offset(2, 3, 2))) {
            if (Math.abs(pos.getX() - block.getX()) == 2
                    || Math.abs(pos.getZ() - block.getZ()) == 2)
                level.setBlockAndUpdate(block, Blocks.STONE.defaultBlockState());
        }
        h.assertTrue(SpawnSites.fits(level, target, box, EntityType.SPIDER), "No hidden ground");
        var witness = join(h, pos.east(3));
        h.assertTrue(
                !SpawnSites.fits(level, target, box, EntityType.SPIDER),
                "Visible to second player");
        leave(witness);
        level.setBlockAndUpdate(target, Blocks.CHEST.defaultBlockState());
        var chest = (ChestBlockEntity) level.getBlockEntity(target);
        chest.setItem(0, new ItemStack(Items.DIAMOND, 3));
        h.assertTrue(!SpawnSites.fits(level, target, box, EntityType.SPIDER), "Inside chest");
        var config = SlopEvents.CONFIG;
        try {
            SlopEvents.CONFIG =
                    new ConfigFile<>(
                            "test",
                            Path.of("unused"),
                            EventSettings.CODEC,
                            new EventSettings(List.of(), 2, 100));
            level.random.setSeed(222L);
            book.start(WAVE, player);
            var run = book.running.get(WAVE).run;
            for (int i = 0; i < 10; i++) book.tick();
            var wave = mobs(level, run);
            h.assertTrue(wave.size() == 2, "Cap or placement " + wave.size());
            for (var mob : wave) {
                h.assertTrue(
                        !mob.save(new CompoundTag()) && !mob.saveAsPassenger(new CompoundTag()),
                        "Saved orphan");
                h.assertTrue(
                        !mob.canUsePortal(false)
                                && !mob.startRiding(player, true)
                                && !mob.teleportTo(
                                        level.getServer().getLevel(Level.NETHER),
                                        0,
                                        100,
                                        0,
                                        Set.of(),
                                        0,
                                        0),
                        "Can escape");
            }
            var fighter = join(h, pos);
            wave.getFirst().hurt(level.damageSources().playerAttack(fighter), 2);
            h.assertTrue(
                    book.running.get(WAVE).participants().equals(Set.of(fighter.getUUID())),
                    "Hit did not count");
            book = restart(h, book, true);
            h.assertTrue(mobs(level, run).isEmpty() && TestEffects.SKY.isEmpty(), "Old effects");
            for (int i = 0; i < 105; i++) book.tick();
            wave = mobs(level, run);
            h.assertTrue(
                    wave.size() == 2
                            && wave.stream().anyMatch(m -> m.getHealth() < m.getMaxHealth()),
                    "Wave lost health or size");
            var late = join(h, pos);
            wave.forEach(mob -> mob.hurt(level.damageSources().genericKill(), 100));
            book.tick();
            h.assertTrue(book.running.isEmpty() && TestEffects.SKY.isEmpty(), "Clear left effects");
            h.assertTrue(
                    bags(player) == 1 && bags(fighter) == 1 && bags(late) == 0,
                    "Individual rewards");
            for (var winner : List.of(player, fighter)) {
                h.assertTrue(
                        winner.getInventory().items.stream()
                                .anyMatch(stack ->
                                        Bags.event(stack).filter(WAVE::equals).isPresent()),
                        "lost the last wave on the bag");
            }
            book.start(WAVE, player);
            book.tick();
            var stopped = book.running.get(WAVE);
            for (int i = 0; i < 10 && mobs(level, stopped.run).isEmpty(); i++) book.tick();
            h.assertTrue(!mobs(level, stopped.run).isEmpty(), "No wave to stop");
            book.stop(stopped, false);
            h.assertTrue(
                    mobs(level, stopped.run).isEmpty()
                            && TestEffects.SKY.isEmpty()
                            && bags(player) == 1,
                    "Stop leaked or paid");
            h.assertTrue(
                    level.getBlockEntity(target) == chest
                            && chest.getItem(0).getCount() == 3
                            && chest.countItem(Items.DIAMOND) == 3
                            && java.util.stream.IntStream.range(1, chest.getContainerSize())
                                    .allMatch(i -> chest.getItem(i).isEmpty()),
                    "Chest changed");
            h.assertTrue(forced.equals(level.getForcedChunks()), "Chunks forced");
            leave(fighter);
            leave(late);
        } finally {
            SlopEvents.CONFIG = config;
            reset(level);
            leave(player);
            chest.clearContent();
            for (var block : BlockPos.betweenClosed(pos.offset(-8, -1, -8), pos.offset(8, 3, 8)))
                level.setBlockAndUpdate(block, Blocks.AIR.defaultBlockState());
        }
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void allStartConditionsAndClosedGates(GameTestHelper h) {
        var level = h.getLevel();
        var pos = h.absolutePos(new BlockPos(2, 2, 2));
        var player = join(h, pos);
        var server = level.getServer();
        var requirements =
                Requirements.read(
                        server,
                        GsonHelper.parse(
                                """
                                {"dimension":"minecraft:overworld","players":2,"floor":"placed","gate":"slop_events:example",
                                "facts":{"fact":"test:ready","whose":"player"}}
                                """));
        var second = join(h, pos);
        Facts.player(server, player.getUUID()).record(ResourceLocation.parse("test:ready"));
        h.assertTrue(requirements.reason(player, 16).contains("ground"), "Floor");
        PlacedBlocks.set(level, pos.below(), true);
        var gate = SlopEvents.id("sealed");
        Facts.world(server).record(gate);
        h.assertTrue(requirements.reason(player, 16).contains("gate"), "Gate");
        Facts.world(server).clear(gate);
        h.assertTrue(
                requirements.reason(player, 16) == null
                        && requirements.reason(second, 16).contains("Facts"),
                "Player facts");
        leave(second);
        h.assertTrue(requirements.reason(player, 16).contains("players"), "Group size");
        PlacedBlocks.set(level, pos.below(), false);
        int time = Math.floorMod(level.getDayTime() + 1, 24000);
        for (String fields :
                List.of(
                        "\"moon\":" + ((level.getMoonPhase() + 1) % 8),
                        "\"from\":" + time + ",\"to\":" + time,
                        "\"dimension\":\"minecraft:the_nether\"",
                        "\"min_y\":1000",
                        "\"weather\":\"" + (level.isRaining() ? "clear" : "rain") + "\"",
                        "\"biome\":\"minecraft:the_void\"")) {
            h.assertTrue(
                    Requirements.read(server, GsonHelper.parse("{" + fields + "}"))
                                    .reason(player, 16)
                            != null,
                    "Ignored " + fields);
        }
        leave(player);
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void participantWhoLeftHasOneBagWaiting(GameTestHelper h) throws IOException {
        var level = h.getLevel();
        var server = level.getServer();
        var pos = h.absolutePos(new BlockPos(2, 2, 2));
        var first = join(h, pos);
        var second = join(h, pos);
        var book = reset(level);
        book.start(SKY, first);
        for (int i = 0; i < 100; i++) book.tick();
        book.running.get(SKY).fought(first.getUUID());
        leave(first);
        book.tick();
        book = restart(h, book, false);
        book.tick();
        var run = book.running.get(SKY);
        book.skip(run);
        book.tick();
        if (book.running.containsKey(SKY)) book.skip(run);
        h.assertTrue(
                BagStore.of(server).of(first.getUUID()).equals(Map.of(EXAMPLE, 1))
                        && bags(second) == 1,
                "Lost or duplicate bag");
        h.assertTrue(book.running.isEmpty() && TestEffects.SKY.isEmpty(), "Skip did not finish");
        leave(second);
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void costOfOneInTenWithThirtyPlayers(GameTestHelper h) {
        var level = h.getLevel();
        var book = reset(level);
        var players = new ArrayList<ServerPlayer>();
        var pos = h.absolutePos(new BlockPos(2, 2, 2));
        for (int i = 0; i < 30; i++) players.add(join(h, pos));
        book.definitions.clear();
        for (int i = 0; i < 10; i++) {
            var id = ResourceLocation.parse("cost:event_" + i);
            book.add(
                    EventDefinition.read(
                            level.getServer(),
                            id,
                            GsonHelper.parse(
                                    """
                                    {"trigger":"cost:waiting","phases":[{"name":"Hold","ticks":10000}]}
                                    """)));
        }
        book.start(ResourceLocation.parse("cost:event_0"), players.getFirst());
        long[] nanos = new long[1000];
        for (int i = -200; i < nanos.length; i++) {
            long start = System.nanoTime();
            book.tick();
            if (i >= 0) nanos[i] = System.nanoTime() - start;
        }
        Arrays.sort(nanos);
        var run = book.running.values().iterator().next();
        h.assertTrue(
                book.definitions.size() == 10
                        && book.running.size() == 1
                        && run.watching.size() == 30
                        && run.ticks == 1200,
                "Workload changed");
        SlopEvents.LOG.info(
                "MEASURED events 10 defined 1 running 30 players, 1000 ticks after 200 warmup, median {} ns p95 {} ns",
                nanos[500],
                nanos[949]);
        book.stop(run, false);
        players.forEach(EventsGameTest::leave);
        reset(level);
        h.succeed();
    }
}
