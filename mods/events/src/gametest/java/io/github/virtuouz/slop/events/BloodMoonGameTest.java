package io.github.virtuouz.slop.events;

import static io.github.virtuouz.slop.events.EventsGameTest.*;

import com.google.gson.JsonPrimitive;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.core.api.config.ConfigFile;
import io.github.virtuouz.slop.core.api.event.EventActions;
import io.github.virtuouz.slop.core.api.event.WorldEvents;
import io.github.virtuouz.slop.core.api.memory.Facts;
import io.github.virtuouz.slop.core.api.memory.Signal;
import io.github.virtuouz.slop.core.api.memory.Signals;
import io.github.virtuouz.slop.core.api.scene.SceneDefinition;
import io.github.virtuouz.slop.core.api.scene.Scenes;
import io.github.virtuouz.slop.core.api.scene.net.SceneMessages;
import io.github.virtuouz.slop.core.api.scene.net.SceneStartMessage;
import io.github.virtuouz.slop.core.api.scene.net.SceneStopMessage;
import io.github.virtuouz.slop.core.api.scene.step.SkyStep;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.locks.LockSupport;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

public final class BloodMoonGameTest implements FabricGameTest {
    @GameTest(template = EMPTY_STRUCTURE)
    public void upgradeKeepsOldChoices(GameTestHelper h) throws IOException {
        Path dir = Files.createTempDirectory("events");
        Path file = dir.resolve("events.json");
        String old =
                """
                {"max_mobs":7,"director":{"enabled":true},"disabled":["test:custom"]}
                """;
        Files.writeString(file, old);
        var config =
                new ConfigFile<>(
                        "events",
                        file,
                        EventSettings.CODEC,
                        EventSettings.DEFAULTS,
                        EventSettings.UPGRADE);
        h.assertTrue(
                config.load()
                        && config.load()
                        && config.get().director().enabled()
                        && config.get().maxMobs() == 7
                        && config.get().bloodMoon() == EventSettings.MoonLook.WOUND
                        && config.get()
                                .disabled()
                                .equals(
                                        List.of(
                                                ResourceLocation.parse("test:custom"),
                                                MOON,
                                                SlopEvents.id("second_campfire"),
                                                SlopEvents.id("host"))),
                "Changed existing choices");
        Files.delete(dir.resolve("events.json.old"));
        Files.writeString(
                file,
                """
                {"config_version":2,"disabled":["test:custom"]}
                """);
        h.assertTrue(
                config.load()
                        && config.load()
                        && config.get()
                                .disabled()
                                .equals(
                                        List.of(
                                                ResourceLocation.parse("test:custom"),
                                                SlopEvents.id("host"))),
                "Re-disabled the Campfire or Blood Moon on a version 2 server");
        Files.delete(file);
        Files.delete(dir.resolve("events.json.old"));
        Files.delete(dir);
        h.succeed();
    }

    private static final ResourceLocation MOON = SlopEvents.id("blood_moon");

    private static ConfigFile<EventSettings> settings(EventSettings.MoonLook look) {
        return new ConfigFile<>(
                "test",
                Path.of("unused"),
                EventSettings.CODEC,
                new EventSettings(1, List.of(), 16, 100, look, DirectorSettings.DEFAULTS, true));
    }

    // Listeners can't be taken back, so they are only registered once.
    private static final List<String> TOLD = new ArrayList<>();

    static {
        WorldEvents.STARTED.register((level, event, center, radius) -> TOLD.add("start " + event));
        WorldEvents.ENDED.register((level, event, center, radius) -> TOLD.add("end " + event));
    }

    private static List<ResourceLocation> skies(ServerLevel level) {
        return Scenes.running(level).stream()
                .flatMap(scene -> scene.scene().steps().stream())
                .filter(timed -> timed.step() instanceof SkyStep)
                .map(timed -> ((SkyStep) timed.step()).sky())
                .toList();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void settingChoosesTheLookAndOthersCanAsk(GameTestHelper h) throws IOException {
        var level = h.getLevel();
        var before = SlopEvents.CONFIG;
        var day = level.getDayTime();
        var difficulty = level.getDifficulty();
        var pos = h.absolutePos(new BlockPos(2, 2, 2));
        var player = join(h, pos);
        try {
            for (var wrong : List.of("sleeper", "Wound"))
                h.assertTrue(
                        EventSettings.MoonLook.CODEC
                                .parse(JsonOps.INSTANCE, new JsonPrimitive(wrong))
                                .isError(),
                        "Accepted " + wrong);
            SlopEvents.CONFIG = settings(EventSettings.MoonLook.WOUND);
            var book = reset(level);
            level.setDayTime(11000);
            player.moveTo(pos.above(40).getCenter());
            h.assertTrue(!book.start(MOON, player), "Started far above the ground");
            player.moveTo(pos.getCenter());
            level.getServer().setDifficulty(Difficulty.PEACEFUL, true);
            h.assertTrue(!book.start(MOON, player), "Started in peace");
            level.getServer().setDifficulty(difficulty, true);

            TOLD.clear();
            h.assertTrue(!WorldEvents.running(level, MOON), "Runs before its start");
            h.assertTrue(book.start(MOON, player), "" + book.blocked(MOON, player));
            book.tick();
            h.assertTrue(
                    WorldEvents.running(level, WorldEvents.BLOOD_MOON)
                            && WorldEvents.runningAt(level, MOON, pos)
                            && WorldEvents.runningAt(level, MOON, pos.east(20000))
                            && !WorldEvents.runningAt(
                                    level.getServer().getLevel(Level.NETHER), MOON, pos)
                            && !WorldEvents.running(level.getServer().getLevel(Level.NETHER), MOON),
                    "Wrong place");
            h.assertTrue(skies(level).equals(List.of(SlopEvents.id("wound"))), "Not the default");
            SlopEvents.CONFIG = settings(EventSettings.MoonLook.RING);
            book.reload();
            h.assertTrue(skies(level).equals(List.of(SlopEvents.id("ring"))), "Kept the old look");
            book = restart(h, book, false);
            book.tick();
            h.assertTrue(
                    skies(level).equals(List.of(SlopEvents.id("ring")))
                            && WorldEvents.running(level, MOON)
                            && TOLD.equals(List.of("start " + MOON)),
                    "Restart " + TOLD);
            level.getServer().setDifficulty(Difficulty.PEACEFUL, true);
            book.tick();
            level.getServer().setDifficulty(difficulty, true);
            h.assertTrue(
                    !WorldEvents.running(level, MOON)
                            && skies(level).isEmpty()
                            && TOLD.equals(List.of("start " + MOON, "end " + MOON)),
                    "Goes on in peace " + TOLD);
        } finally {
            level.getServer().setDifficulty(difficulty, true);
            level.setDayTime(day);
            SlopEvents.CONFIG = before;
            reset(level);
            leave(player);
        }
        h.succeed();
    }

    // The evening is 75 seconds long and comes once in 9600.
    @GameTest(template = EMPTY_STRUCTURE)
    public void dueDateWaitsForTheFullMoon(GameTestHelper h) {
        var entry = reset(h.getLevel()).definitions.get(MOON).director();
        var clock = new Director(7);
        var pace = Director.Pace.DEFAULTS.waiting(entry.waitSeconds(), 0);
        h.assertTrue(pace.smallWait() == Director.Pace.DEFAULTS.smallWait(), "Changed small waits");
        int nights = 0;
        for (int second = 0; second < 9600 * 24; second++) {
            if (!clock.advance()) continue;
            boolean evening = clock.now % 9600 > 525 && clock.now % 9600 < 600;
            boolean[] came = {false};
            clock.schedule(
                    pace,
                    0,
                    kind -> {
                        if (kind == Director.Kind.SMALL || !evening) return "Not now";
                        came[0] = true;
                        return null;
                    });
            if (came[0]) nights++;
        }
        h.assertTrue(nights >= 8, "Only " + nights + " in 24 full moons");
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void throughDawnOrTheLastKill(GameTestHelper h) throws IOException {
        var level = h.getLevel();
        var settings = SlopEvents.CONFIG;
        var day = level.getDayTime();
        var facts = Facts.world(level.getServer());
        var rank = SlopEvents.id("netherite_defeated");
        try (var house = new SwarmGameTest.House(h, SwarmGameTest.Kind.STONE)) {
            var player = house.player;
            var book = house.book;
            level.setDayTime(11000);
            h.assertTrue(
                    book.definitions.containsKey(MOON) && !book.start(MOON, player),
                    "Missing or enabled");
            SlopEvents.CONFIG =
                    new ConfigFile<>(
                            "test",
                            Path.of("unused"),
                            EventSettings.CODEC,
                            new EventSettings(List.of(), 16, 100));
            book.reload();
            level.setDayTime(35000);
            h.assertTrue(!book.start(MOON, player), "Wrong moon");
            level.setDayTime(13000);
            h.assertTrue(!book.start(MOON, player), "Too late");
            level.setDayTime(11000);
            h.assertTrue(book.start(MOON, player), "Missing provider blocked the gate");
            book.tick();
            h.assertTrue(
                    book.running.get(MOON).status().contains("2000 ticks left"),
                    "Wrong dusk countdown");
            level.setBlockAndUpdate(house.pos, Blocks.RED_BED.defaultBlockState());
            player.startSleeping(house.pos);
            book.wakeSleepers();
            h.assertTrue(
                    !player.isSleeping() && level.getDayTime() == 11000, "Slept through warning");
            level.setBlockAndUpdate(house.pos, Blocks.AIR.defaultBlockState());
            player.moveTo(house.pos.getCenter());
            level.setDayTime(13000);
            book.tick();
            var id = book.running.get(MOON).run;
            for (int wave = 1; wave <= 3; wave++) {
                for (int i = 0; i < 80; i++) book.tick();
                var run = book.running.get(MOON);
                var attackers = mobs(level, id).stream().filter(mob -> mob.isAlive()).toList();
                h.assertTrue(
                        run != null && run.phase == wave && attackers.size() == wave + 2,
                        "Missing wave "
                                + wave
                                + " living "
                                + attackers.size()
                                + " "
                                + book.lastFailures);
                h.assertTrue(
                        Scenes.running(level).stream()
                                .flatMap(scene -> scene.scene().steps().stream())
                                .anyMatch(step ->
                                        step.step() instanceof SkyStep sky
                                                && sky.stage() == run.phase),
                        "Missing sky");
                h.assertTrue(attackers.stream().allMatch(EventActions::owned), "Missing owner");
                if (wave == 2) {
                    attackers.getFirst().setHealth(5);
                    book = restart(h, book, true);
                    h.assertTrue(
                            Scenes.running(level).isEmpty() && mobs(level, id).isEmpty(),
                            "Orphans after crash");
                    for (int i = 0; i < 80; i++) book.tick();
                    attackers = mobs(level, id);
                    h.assertTrue(
                            attackers.size() == 4
                                    && attackers.stream().anyMatch(mob -> mob.getHealth() == 5),
                            "Bad restored roster");
                }
                if (wave == 3) {
                    book = restart(h, book, false);
                    for (int i = 0; i < 80; i++) book.tick();
                    attackers = mobs(level, id);
                    h.assertTrue(
                            attackers.stream()
                                            .filter(mob ->
                                                    mob.getItemBySlot(EquipmentSlot.HEAD)
                                                                    .is(Items.DIAMOND_HELMET)
                                                            && mob.getMaxHealth() > 24)
                                            .count()
                                    == 1,
                            "Missing or repeated vanilla leader");
                }
                attackers.forEach(mob -> mob.hurt(level.damageSources().genericKill(), 1000));
                book.tick();
            }
            h.assertTrue(
                    book.running.isEmpty()
                            && Scenes.running(level).isEmpty()
                            && facts.happened(MOON),
                    "Victory did not end cleanly");
            h.assertTrue(bags(player) == 1, "No bag for the win");
            long victories = facts.get(MOON).count();
            level.setDayTime(11000);
            h.assertTrue(book.start(MOON, player), "Second start failed");
            book.tick();
            book.skip(book.running.get(MOON));
            for (int i = 0; i < 80; i++) book.tick();
            var again = book.running.get(MOON).run;
            h.assertTrue(!mobs(level, again).isEmpty(), "No attackers before dawn");
            level.setDayTime(23000);
            h.assertTrue(
                    book.running.get(MOON).status().contains("1000 ticks left"),
                    "Missed sunrise limit");
            level.setDayTime(24000);
            book.tick();
            h.assertTrue(
                    book.running.isEmpty()
                            && Scenes.running(level).isEmpty()
                            && mobs(level, again).isEmpty()
                            && bags(player) == 1
                            && facts.get(MOON).count() == victories,
                    "Sunrise left state or counted a victory");
            house.check();
            for (String tier : List.of("diamond", "netherite")) {
                Signals.send(
                        level.getServer(),
                        new Signal(
                                Signals.BOSS_DIED,
                                Map.of("source", "slop_mob_affixes", "rank", tier),
                                Set.of()));
                h.assertTrue(facts.happened(rank) == tier.equals("netherite"), "Wrong rank filter");
            }
        } finally {
            level.setDayTime(day);
            SlopEvents.CONFIG = settings;
            facts.clear(rank);
            facts.clear(MOON);
            reset(level);
        }
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "sky_audience")
    public void onlyLivingViewersInRange(GameTestHelper h) {
        var level = h.getLevel();
        var pos = h.absolutePos(new BlockPos(2, 2, 2));
        var first = join(h, pos);
        var other = join(h, pos.east(12));
        Set<UUID> visible = new HashSet<>();
        SceneMessages.listen((player, message) -> {
            if (message instanceof SceneStartMessage start && start.scene().equals(MOON)) {
                var ops = level.registryAccess().createSerializationContext(NbtOps.INSTANCE);
                var definition = SceneDefinition.CODEC.parse(ops, start.definition()).getOrThrow();
                h.assertTrue(
                        player == first && definition.steps().getFirst().step() instanceof SkyStep,
                        "Wrong audience or payload");
                visible.add(start.run());
            }
            if (message instanceof SceneStopMessage stop && player == first)
                visible.remove(stop.run());
        });
        var steps =
                List.of(
                        new SceneDefinition.Timed(
                                0, false, new SkyStep(SlopEvents.id("ring"), 1, 300, false)));
        var a = Scenes.present(level, MOON, steps, pos.getCenter(), 10, 50);
        var b = Scenes.present(level, MOON, steps, pos.getCenter(), 10, 0);
        h.assertTrue(visible.size() == 2, "Lost a background");
        Scenes.stop(level, b);
        h.assertTrue(visible.equals(Set.of(a.uuid())), "Shared cleanup");
        // Pacing along the edge doesn't switch the sky off and on.
        first.moveTo(pos.getX() + 14, pos.getY(), pos.getZ());
        h.runAfterDelay(1, () -> h.assertTrue(visible.equals(Set.of(a.uuid())), "Edge flickers"));
        h.runAfterDelay(
                2,
                () -> first.teleportTo(level.getServer().getLevel(Level.NETHER), 0, 100, 0, 0, 0));
        h.runAfterDelay(
                5,
                () -> {
                    h.assertTrue(visible.isEmpty(), "Sky crossed dimensions");
                    first.teleportTo(level, pos.getX(), pos.getY(), pos.getZ(), 0, 0);
                });
        h.runAfterDelay(
                8,
                () -> {
                    h.assertTrue(visible.contains(a.uuid()), "Sky missing on return");
                    first.setHealth(0);
                });
        h.runAfterDelay(
                11,
                () -> {
                    h.assertTrue(visible.isEmpty(), "Dead viewer");
                    SceneMessages.listen(null);
                    Scenes.stop(level, a);
                    leave(first);
                    leave(other);
                    h.succeed();
                });
    }

    /** Far from the attacked home, in another dimension, back again, and joining late. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "sky_everywhere", timeoutTicks = 20000)
    public void everybodyInTheOverworldSeesIt(GameTestHelper h) throws IOException {
        var level = h.getLevel();
        var nether = level.getServer().getLevel(Level.NETHER);
        var settings = SlopEvents.CONFIG;
        var day = level.getDayTime();
        var pos = h.absolutePos(new BlockPos(2, 2, 2));
        var home = join(h, pos);
        var far = join(h, pos.east(900));
        List<ServerPlayer> late = new ArrayList<>();
        Map<UUID, Set<UUID>> seen = new HashMap<>();
        SceneMessages.listen((player, message) -> {
            var skies = seen.computeIfAbsent(player.getUUID(), id -> new HashSet<>());
            if (message instanceof SceneStartMessage start && start.scene().equals(MOON))
                skies.add(start.run());
            if (message instanceof SceneStopMessage stop) skies.remove(stop.run());
        });
        Runnable end =
                () -> {
                    SceneMessages.listen(null);
                    SlopEvents.CONFIG = settings;
                    level.setDayTime(day);
                    reset(level);
                    late.forEach(EventsGameTest::leave);
                    leave(far);
                    leave(home);
                };
        try {
            SlopEvents.CONFIG = settings(EventSettings.MoonLook.WOUND);
            var book = reset(level);
            level.setDayTime(11000);
            h.assertTrue(book.start(MOON, home), "" + book.blocked(MOON, home));
            book.tick();
            sees(h, seen, home, 1, "at home");
            sees(h, seen, far, 1, "far away");
            book.skip(book.running.get(MOON));
            sees(h, seen, far, 1, "in the next phase");
            var run = book.running.get(MOON);
            h.assertTrue(
                    !run.watching.contains(far) && !run.participation.containsKey(far.getUUID()),
                    "The attack reaches far away");

            // Nobody at the home after a restart: the fight waits, the sky doesn't.
            home.teleportTo(nether, 0, 100, 0, 0, 0);
            book = restart(h, book, false);
            book.tick();
            sees(h, seen, far, 1, "after a restart");
            sees(h, seen, home, 0, "in the Nether");
            home.teleportTo(level, pos.getX(), pos.getY(), pos.getZ(), 0, 0);
            late.add(join(h, pos.west(500)));
            var last = book;
            h.runAfterDelay(
                    3,
                    () -> {
                        try {
                            sees(h, seen, home, 1, "back from the Nether");
                            sees(h, seen, late.getFirst(), 1, "for who joins late");
                            last.stop(last.running.get(MOON), false);
                            for (var player : List.of(home, far, late.getFirst()))
                                sees(h, seen, player, 0, "after its end");
                        } finally {
                            end.run();
                        }
                        // The game never stops while a chunk is half made, and this may be the
                        // last test.
                        h.succeedWhen(() -> {
                            LockSupport.parkNanos(5_000_000);
                            h.assertTrue(
                                    !nether.getChunkSource().chunkMap.hasWork(),
                                    "The Nether is still being made");
                        });
                    });
        } catch (RuntimeException | IOException error) {
            end.run();
            throw error;
        }
    }

    private static void sees(
            GameTestHelper h, Map<UUID, Set<UUID>> seen, ServerPlayer who, int count, String when) {
        int skies = seen.getOrDefault(who.getUUID(), Set.of()).size();
        h.assertTrue(skies == count, skies + " skies " + when);
    }
}
