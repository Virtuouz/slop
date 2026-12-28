package io.github.virtuouz.slop.events;

import static io.github.virtuouz.slop.events.Director.Kind.BIG;
import static io.github.virtuouz.slop.events.Director.Kind.SMALL;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.core.api.combat.Downed;
import io.github.virtuouz.slop.core.api.combat.Held;
import io.github.virtuouz.slop.core.api.combat.Stagger;
import io.github.virtuouz.slop.core.api.config.ConfigFile;
import io.github.virtuouz.slop.core.api.memory.Facts;
import io.github.virtuouz.slop.core.api.memory.Signal;
import io.github.virtuouz.slop.core.api.memory.Signals;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.GameType;

public final class DirectorGameTest implements FabricGameTest {
    private static final ResourceLocation EVENT = ResourceLocation.parse("test:directed");
    private static final ResourceLocation FIT = ResourceLocation.parse("test:fit");
    private static final ResourceLocation BRIEF = ResourceLocation.parse("test:brief");
    private static final ResourceLocation PRESSURE = SlopEvents.id("bosses_defeated");

    /** What the mod brings itself stays out of these draws. */
    private static final List<ResourceLocation> OTHERS =
            Stream.concat(
                            EventSettings.DEFAULTS.disabled().stream(),
                            Stream.of("lantern_line", "buried_bell", "borrowed_face")
                                    .map(SlopEvents::id))
                    .toList();

    private static final class World implements AutoCloseable {
        final GameTestHelper h;
        final ServerLevel level;
        final BlockPos pos;
        final ConfigFile<EventSettings> saved = SlopEvents.CONFIG;
        final List<ServerPlayer> players = new ArrayList<>();
        final Facts facts;
        EventBook book;

        World(GameTestHelper h) {
            this.h = h;
            level = h.getLevel();
            pos = h.absolutePos(new BlockPos(2, 2, 2));
            facts = Facts.world(level.getServer());
            facts.clear(PRESSURE);
            facts.record(FIT);
            configure(600, 4, 6, 2);
            book = EventsGameTest.reset(level);
            book.director.clock.seed = 223;
            book.director.clock.bigSeed = new Director(223).bigSeed;
        }

        void configure(int big, int small, int rest, int limit) {
            configure(new Director.Pace(big, small, 0, rest), limit);
        }

        void configure(Director.Pace pace, int limit) {
            var config = new DirectorSettings(true, pace, 12, 32, 2, limit, PRESSURE, 10, 30);
            SlopEvents.CONFIG =
                    new ConfigFile<>(
                            "test",
                            Path.of("unused"),
                            EventSettings.CODEC,
                            new EventSettings(OTHERS, 16, 100, config));
        }

        ServerPlayer player(int up) {
            var p = EventsGameTest.join(h, pos.above(up));
            p.setGameMode(GameType.SURVIVAL);
            players.add(p);
            return p;
        }

        void ticks(int count) {
            for (int i = 0; i < count; i++) book.tick();
        }

        String report() {
            return String.join("\n", book.director.report());
        }

        void expect(String text) {
            String message = report();
            h.assertTrue(message.contains(text), "Expected " + text + " in " + message);
        }

        void add(String name, String kind, int weight) {
            book.add(
                    EventDefinition.read(
                            level.getServer(),
                            ResourceLocation.parse("test:" + name),
                            GsonHelper.parse(
                                    """
                                    {"director":{"kind":"%s","weight":%d}, "radius":8,
                                     "phases":[{"name":"Hold","ticks":600}]}
                                    """
                                            .formatted(kind, weight))));
        }

        @Override
        public void close() {
            SlopEvents.CONFIG = saved;
            facts.clear(FIT);
            facts.clear(PRESSURE);
            EventsGameTest.reset(level);
            players.forEach(EventsGameTest::leave);
        }
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void defaultsAndLiveSwitch(GameTestHelper h) {
        var old =
                EventSettings.CODEC
                        .parse(JsonOps.INSTANCE, GsonHelper.parse("{\"max_mobs\":7}"))
                        .getOrThrow();
        h.assertTrue(
                !old.director().enabled()
                        && old.maxMobs() == 7
                        && old.disabled().contains(SlopEvents.id("example")),
                "Changed old settings");
        try (var w = new World(h)) {
            w.player(0);
            w.ticks(60);
            SlopEvents.CONFIG = w.saved;
            w.book.reload();
            w.ticks(200);
            w.expect("Director off");
            h.assertTrue(
                    w.book.director.clock.now == 3 && w.book.running.isEmpty(), "Off clock moved");
            w.configure(600, 4, 6, 2);
            w.book.reload();
            w.expect("Player protected");
            w.ticks(40);
            h.assertTrue(w.book.running.isEmpty(), "No grace when switching on");
            w.ticks(100);
            h.assertTrue(w.book.running.containsKey(EVENT), "Did not resume");
        }
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void offlineDaylightAndTickBudget(GameTestHelper h) {
        try (var w = new World(h)) {
            w.ticks(10000);
            var clock = w.book.director.clock;
            h.assertTrue(clock.now == 0 && clock.dates.isEmpty(), "Counted offline time");
            w.player(0);
            long day = w.level.getDayTime();
            try {
                w.ticks(19);
                h.assertTrue(clock.now == 0, "Looked before a second");
                w.ticks(1);
                h.assertTrue(clock.now == 1 && clock.dates.get(SMALL) == 5, "First date");
                w.level.setDayTime(24000L * 900);
                w.ticks(20);
                w.level.setDayTime(0);
                w.ticks(59);
                h.assertTrue(clock.now == 4 && w.book.running.isEmpty(), "Daylight jump");
                w.ticks(1);
                h.assertTrue(w.book.running.size() == 1, "Date lost");
            } finally {
                w.level.setDayTime(day);
            }
        }
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void modesAndMissedDates(GameTestHelper h) {
        try (var w = new World(h)) {
            var p = w.player(0);
            p.setGameMode(GameType.CREATIVE);
            w.ticks(100);
            h.assertTrue(w.book.running.isEmpty(), "Creative start");
            p.setGameMode(GameType.SPECTATOR);
            w.ticks(100);
            h.assertTrue(w.book.running.isEmpty(), "Spectator start");
            p.setGameMode(GameType.ADVENTURE);
            w.ticks(99);
            h.assertTrue(w.book.running.isEmpty(), "Retried early");
            w.ticks(1);
            h.assertTrue(w.book.running.containsKey(EVENT), "Adventure excluded");
        }
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void joiningProtectsTheArea(GameTestHelper h) {
        try (var w = new World(h)) {
            w.player(0);
            w.ticks(80);
            w.player(3);
            w.expect("Player protected");
            w.ticks(20);
            h.assertTrue(w.book.running.isEmpty(), "Started on join");
            w.ticks(100);
            h.assertTrue(w.book.running.containsKey(EVENT), "Join never expired");
        }
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void deathAndRespawnRenewProtection(GameTestHelper h) {
        try (var w = new World(h)) {
            var p = w.player(0);
            w.ticks(80);
            p.kill();
            var clock = w.book.director.clock;
            h.assertTrue(clock.protectedUntil.containsKey(p.getUUID()), "No death protection");
            w.ticks(80);
            var back =
                    w.level
                            .getServer()
                            .getPlayerList()
                            .respawn(p, false, Entity.RemovalReason.DISCARDED);
            w.players.set(0, back);
            back.moveTo(w.pos.getCenter());
            w.expect("Player protected");
            w.ticks(40);
            h.assertTrue(w.book.running.isEmpty(), "Started on respawn");
        }
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void liveBossExcludesNearbyStarts(GameTestHelper h) {
        try (var w = new World(h)) {
            w.player(0);
            var boss = EntityType.WITHER.create(w.level);
            boss.moveTo(w.pos.above(8).getCenter());
            h.assertTrue(w.level.addFreshEntity(boss), "Missing boss");
            try {
                w.ticks(100);
                w.expect("Boss nearby");
                h.assertTrue(w.book.running.isEmpty(), "Started during fight");
            } finally {
                boss.discard();
            }
            w.ticks(100);
            h.assertTrue(w.book.running.containsKey(EVENT), "Stale boss");
        }
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void overlapAndWorldLimit(GameTestHelper h) {
        try (var w = new World(h)) {
            var p = w.player(0);
            w.configure(4, 600, 6, 2);
            w.add("directed", "big", 1);
            h.assertTrue(w.book.start(BRIEF, p), "Setup");
            w.ticks(100);
            w.expect("Overlaps test:brief");
            h.assertTrue(w.book.running.size() == 1, "Overlapping events");
            w.configure(4, 600, 6, 1);
            w.player(48);
            w.ticks(100);
            w.expect("Running limit reached");
            h.assertTrue(w.book.running.size() == 1, "Exceeded world cap");
            w.configure(4, 600, 6, 2);
            w.ticks(100);
            h.assertTrue(
                    w.book.running.size() == 2
                            && w.book.running.get(EVENT).origin.equals(w.pos.above(48)),
                    "Wrong group");
        }
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void groupsRestAndShareOneBigDate(GameTestHelper h) {
        try (var w = new World(h)) {
            w.configure(8, 4, 20, 4);
            w.player(0);
            w.player(2);
            w.player(48);
            w.add("large", "big", 1);
            w.add("large2", "big", 1);
            w.ticks(100);
            var first = w.book.running.get(EVENT);
            var clock = w.book.director.clock;
            h.assertTrue(
                    clock.resting.size() == (first.origin.equals(w.pos.above(48)) ? 1 : 2),
                    "Group rest");
            var resting = Map.copyOf(clock.resting);
            w.book.stop(first, false);
            w.ticks(80);
            h.assertTrue(
                    w.book.running.size() == 1 && clock.last.containsKey(BIG), "Big date shared");
            w.book.stop(w.book.running.values().iterator().next(), false);
            w.add("second", "small", 1);
            w.ticks(100);
            h.assertTrue(
                    clock.resting.equals(resting)
                            && clock.ticket.equals(resting.keySet())
                            && w.book.running.isEmpty(),
                    "Redirected a resting group to a free party");
            w.expect("last check: Group resting for 11s");
            w.expect("groups 2");
        }
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void bossFactSpeedsDatesAndStrengthensLaterPhases(GameTestHelper h) throws IOException {
        try (var w = new World(h)) {
            var p = w.player(0);
            for (int i = 0; i < 5; i++)
                Signals.send(
                        w.level.getServer(),
                        new Signal(
                                Signals.BOSS_DIED,
                                Map.of("boss", "test:boss", "source", "test"),
                                Set.of(p.getUUID())));
            h.assertTrue(w.facts.get(PRESSURE).count() == 5, "Signal missed");
            w.ticks(80);
            w.expect("pressure +30%");
            h.assertTrue(w.book.director.clock.dates.get(BIG) == 463, "Gap did not shrink");
            w.facts.clear(PRESSURE);
            w.book = EventsGameTest.restart(h, w.book, true);
            var run = w.book.running.get(EVENT);
            w.book.skip(run);
            w.level.random.setSeed(223);
            w.book.tick();
            h.assertTrue(run.waves.save().size() == 13, "Pressure lost or uncapped");
        }
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void eligibilityCommandAndFacts(GameTestHelper h) throws CommandSyntaxException {
        try (var w = new World(h)) {
            var player = w.player(0);
            w.facts.clear(FIT);
            w.ticks(100);
            var server = w.level.getServer();
            var before = DirectorSave.write(w.book.director.clock);
            h.assertTrue(
                    server.getCommands()
                                    .getDispatcher()
                                    .execute(
                                            "slop_events director",
                                            player.createCommandSourceStack().withPermission(2))
                            == 1,
                    "Missing command");
            w.expect("SMALL / waiting, 120s left / retry in 5s / last check: Facts unmet");
            w.expect("test:directed / SMALL weight 5 / Facts unmet");
            w.expect("Disabled in slop_events.json");
            h.assertTrue(
                    before.equals(DirectorSave.write(w.book.director.clock))
                            && w.book.running.isEmpty(),
                    "Command changed a draw or ignored facts");
            w.facts.record(FIT);
            w.expect("eligible near");
            w.ticks(100);
            h.assertTrue(w.book.running.containsKey(EVENT), "Eligible event missed");
        }
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void savePreservesDatesHistoryAndPauses(GameTestHelper h) throws IOException {
        try (var w = new World(h)) {
            w.player(0);
            w.ticks(100);
            w.book.stop(w.book.running.get(EVENT), false);
            var before = w.book.director.clock;
            w.book = EventsGameTest.restart(h, w.book, false);
            var after = w.book.director.clock;
            h.assertTrue(
                    before.seed == after.seed
                            && before.now == after.now
                            && before.dates.equals(after.dates)
                            && "test:directed".equals(after.last.get(SMALL))
                            && after.resting.size() == 1,
                    "Schedule changed");
            w.expect("Paused for 10s");
            w.ticks(160);
            h.assertTrue(w.book.running.isEmpty(), "Lost event pause");
            w.ticks(119);
            h.assertTrue(w.book.running.isEmpty(), "Retried early after pause");
            w.ticks(1);
            h.assertTrue(w.book.running.containsKey(EVENT), "Pause never expired");
        }
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void brokenAndOldRecordsLeaveRunsAlone(GameTestHelper h) {
        try (var w = new World(h)) {
            w.player(0);
            w.ticks(100);
            var saved = w.book.save(new CompoundTag(), w.level.registryAccess());
            for (var key : List.of("SMALL", "version", "director")) {
                var broken = saved.copy();
                if (key.equals("director")) broken.remove(key);
                else broken.getCompound("director").putLong(key, -1);
                var fresh = new EventBook(w.level.getServer(), broken);
                h.assertTrue(
                        fresh.director.clock.now == 0
                                && fresh.director.clock.last.isEmpty()
                                && fresh.running.containsKey(EVENT),
                        "Bad recovery for " + key);
                fresh.shutdown();
            }
        }
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void weightsVarietyAndSpacing(GameTestHelper h) {
        try (var w = new World(h)) {
            w.configure(60000, 1, 0, 2);
            w.player(0);
            w.book.definitions.clear();
            w.add("heavy", "small", 100);
            w.add("first", "small", 1);
            w.add("second", "small", 1);
            w.ticks(120);
            int heavy = 0;
            int repeats = 0;
            String last = "";
            for (int i = 0; i < 400; i++) {
                w.ticks(20);
                var run = w.book.running.values().iterator().next();
                String next = run.event.id().getPath();
                if (next.equals("heavy")) heavy++;
                if (next.equals(last)) repeats++;
                last = next;
                w.book.stop(run, false);
            }
            h.assertTrue(repeats < 25, "Too many repeats " + repeats);
            h.assertTrue(heavy > 180 && heavy < 230, "Weights ignored " + heavy);
        }
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void spreadOnWorldDates(GameTestHelper h) {
        try (var w = new World(h)) {
            w.player(0);
            w.player(48);
            w.book.definitions.clear();
            w.add("one", "big", 1);
            w.add("two", "big", 1);
            var config =
                    new DirectorSettings(
                            true, Director.Pace.DEFAULTS, 12, 32, 2, 2, PRESSURE, 10, 30);
            SlopEvents.CONFIG =
                    new ConfigFile<>(
                            "test",
                            Path.of("unused"),
                            EventSettings.CODEC,
                            new EventSettings(List.of(), 16, 100, config));
            w.ticks(20);
            var clock = w.book.director.clock;
            long min = 14400;
            long max = 0;
            for (int i = 0; i < 25; i++) {
                long gap = clock.dates.get(BIG) - clock.now;
                min = Math.min(min, gap);
                max = Math.max(max, gap);
                // Jump the played clock to just before each big date.
                clock.now += gap - 1;
                w.ticks(20);
                h.assertTrue(w.book.running.size() == 1, "Wrong number of world events");
                w.book.stop(w.book.running.values().iterator().next(), false);
            }
            h.assertTrue(
                    min >= 4800 && min < 7000 && max > 12000 && max <= 14400, "World spread lost");
        }
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void costOfDirector(GameTestHelper h) {
        try (var w = new World(h)) {
            w.configure(60000, 1, 0, 2);
            for (int i = 0; i < 30; i++) w.player(i % 3 * 40);
            w.book.definitions.clear();
            for (int i = 0; i < 40; i++) w.add("cost" + i, "small", 1);
            w.ticks(120);
            long[] nanos = new long[1000];
            long[] dates = new long[1000];
            int starts = 0;
            for (int i = -200; i < nanos.length; i++) {
                long start = System.nanoTime();
                for (int tick = 0; tick < 19; tick++) w.book.director.tick();
                long due = System.nanoTime();
                w.book.director.tick();
                long end = System.nanoTime();
                if (i >= 0) {
                    nanos[i] = (end - start) / 20;
                    dates[i] = end - due;
                }
                for (var run : List.copyOf(w.book.running.values())) {
                    starts++;
                    w.book.stop(run, false);
                }
            }
            h.assertTrue(
                    w.book.definitions.size() == 40 && starts == 1200 && w.players.size() == 30,
                    "Workload changed");
            Arrays.sort(nanos);
            Arrays.sort(dates);
            SlopEvents.LOG.info(
                    "MEASURED director 40 definitions 30 players 1000 seconds after 200 warmup, per tick median {} ns p95 {} ns, due tick median {} ns p95 {} ns",
                    nanos[500],
                    nanos[949],
                    dates[500],
                    dates[949]);
        }
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void waitEndsAtFirstRetryOrDeadline(GameTestHelper h) {
        try (var w = new World(h)) {
            w.configure(new Director.Pace(7, 4, 0, 0, 15, 5), 2);
            var p = w.player(0);
            p.setGameMode(GameType.CREATIVE);
            w.add("large", "big", 1);
            w.ticks(180);
            var clock = w.book.director.clock;
            w.expect("BIG / waiting, 14s left / retry in 4s");
            w.expect("SMALL / waiting, 1s left / retry in 1s");
            w.ticks(20);
            h.assertTrue(
                    clock.waiting.size() == 1 && clock.dates.get(SMALL) == 14,
                    "Small drop did not draw from expiry");
            p.setGameMode(GameType.SURVIVAL);
            w.ticks(59);
            h.assertTrue(w.book.running.isEmpty(), "Retry before five seconds");
            w.ticks(1);
            h.assertTrue(
                    clock.waiting.isEmpty()
                            && clock.dates.get(BIG) == 20
                            && w.book.running.size() == 1
                            && clock.last.containsKey(BIG),
                    "Big start did not draw from success");
        }
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void finalChanceAndNoBacklog(GameTestHelper h) {
        try (var w = new World(h)) {
            w.configure(new Director.Pace(4, 4, 0, 0, 10, 10), 2);
            w.player(0);
            w.facts.clear(FIT);
            w.ticks(299);
            var clock = w.book.director.clock;
            h.assertTrue(
                    clock.waiting.size() == 2 && clock.now == 14 && clock.last.isEmpty(),
                    "More than one date per kind or window changed");
            w.facts.record(FIT);
            w.ticks(1);
            h.assertTrue(
                    w.book.running.containsKey(EVENT)
                            && clock.waiting.isEmpty()
                            && clock.dates.equals(Map.of(BIG, 19L, SMALL, 19L)),
                    "Lost final chance or big expiry");
            w.book.stop(w.book.running.get(EVENT), false);
            w.add("spare", "small", 1);
            w.ticks(79);
            h.assertTrue(w.book.running.isEmpty(), "Caught up old dates");
        }
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void bigOnlyTakesPrecedenceOnSuccess(GameTestHelper h) {
        try (var w = new World(h)) {
            w.configure(4, 4, 0, 2);
            w.player(0);
            w.ticks(100);
            var clock = w.book.director.clock;
            h.assertTrue(
                    clock.waiting.containsKey(BIG) && w.book.running.containsKey(EVENT),
                    "Big wait monopolized a small date");
            w.book.stop(w.book.running.get(EVENT), false);
            w.add("large", "big", 1);
            w.add("spare", "small", 1);
            w.ticks(80);
            h.assertTrue(
                    w.book.running.containsKey(ResourceLocation.parse("test:spare")),
                    "Big wait blocked a later small date");
        }
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void simultaneousStartsDeferSmall(GameTestHelper h) {
        try (var w = new World(h)) {
            w.configure(10, 10, 0, 2);
            w.player(0);
            w.add("large", "big", 1);
            w.ticks(220);
            w.expect(
                    "SMALL / waiting, 120s left / retry in 5s / last check: Big event just started");
            h.assertTrue(
                    w.book.running.size() == 1 && w.book.director.clock.last.containsKey(BIG),
                    "Collision");
            w.book.stop(w.book.running.values().iterator().next(), false);
            w.ticks(100);
            h.assertTrue(w.book.running.containsKey(EVENT), "Small date disappeared");
        }
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void waitSurvivesSaveSwitchAndEmptyServer(GameTestHelper h) throws IOException {
        try (var w = new World(h)) {
            w.configure(4, 4, 0, 2);
            var p = w.player(0);
            w.facts.clear(FIT);
            w.ticks(120);
            var before = w.book.director.clock;
            w.expect("BIG / waiting, 599s left");
            w.expect("SMALL / waiting, 119s left / retry in 4s / last check: Facts unmet");
            w.book = EventsGameTest.restart(h, w.book, false);
            var clock = w.book.director.clock;
            h.assertTrue(
                    clock.now == 6
                            && clock.waiting.equals(before.waiting)
                            && clock.dates.equals(before.dates)
                            && clock.ticket.equals(Set.of(p.getUUID()))
                            && clock.bigSeed == before.bigSeed,
                    "Wait lost on restart");
            SlopEvents.CONFIG = w.saved;
            w.book.reload();
            w.ticks(500);
            h.assertTrue(
                    clock.now == 6 && clock.waiting.equals(before.waiting), "Wait moved while off");
            EventsGameTest.leave(p);
            w.players.clear();
            w.configure(4, 4, 0, 2);
            w.book.reload();
            w.ticks(500);
            h.assertTrue(
                    clock.now == 6 && clock.waiting.equals(before.waiting),
                    "Wait moved while empty");
            w.player(0);
            w.add("large", "big", 1);
            w.ticks(80);
            h.assertTrue(
                    clock.last.containsKey(BIG) && clock.waiting.containsKey(SMALL),
                    "Wrong retry on return");
        }
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void retriesKeepOneGroupTicket(GameTestHelper h) throws IOException {
        try (var w = new World(h)) {
            var lone = w.player(0);
            var pair = w.player(40);
            var other = w.player(42);
            w.facts.clear(FIT);
            w.ticks(100);
            var ticket = w.book.director.clock.ticket;
            boolean solo = ticket.contains(lone.getUUID());
            h.assertTrue(
                    ticket.equals(
                            solo
                                    ? Set.of(lone.getUUID())
                                    : Set.of(pair.getUUID(), other.getUUID())),
                    "Wrong ticket");
            w.book = EventsGameTest.restart(h, w.book, true);
            w.facts.record(FIT);
            var chosen = solo ? lone : pair;
            var boss = EntityType.WITHER.create(w.level);
            boss.moveTo(chosen.position());
            h.assertTrue(w.level.addFreshEntity(boss), "No boss");
            try {
                w.ticks(500);
                h.assertTrue(
                        w.book.director.clock.ticket.equals(ticket) && w.book.running.isEmpty(),
                        "Hunted another group");
                w.expect("last check: Boss nearby");
            } finally {
                boss.discard();
            }
            w.ticks(100);
            h.assertTrue(
                    ticket.contains(w.book.running.get(EVENT).anchor)
                            && w.book.director.clock.ticket.isEmpty(),
                    "Did not use original group");
        }
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void downedAndHeldAreNotAnchors(GameTestHelper h) {
        try (var w = new World(h)) {
            var p = w.player(0);
            Downed.when(player -> player.getTags().contains("test_down"));
            Held.when(player -> player.getTags().contains("test_held"));
            p.addTag("test_down");
            w.ticks(100);
            h.assertTrue(w.book.running.isEmpty(), "Downed anchor");
            w.expect("Player held or downed");
            p.removeTag("test_down");
            p.addTag("test_held");
            w.ticks(100);
            h.assertTrue(w.book.running.isEmpty(), "Held anchor");
            p.removeTag("test_held");
            w.ticks(100);
            h.assertTrue(w.book.running.containsKey(EVENT), "Release missed");
        }
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void failedStartWaitsWithoutRecordingAWin(GameTestHelper h) {
        try (var w = new World(h)) {
            w.player(0);
            var mob = EntityType.COW.create(w.level);
            mob.moveTo(w.pos.above(6).getCenter());
            h.assertTrue(w.level.addFreshEntity(mob), "Missing test mob");
            var id = ResourceLocation.parse("test:race");
            // Change a required fact between the candidate check and the book's final check.
            Stagger.register(
                    id,
                    candidate -> {
                        if (candidate == mob) w.facts.clear(FIT);
                        return null;
                    });
            try {
                w.ticks(100);
                var clock = w.book.director.clock;
                w.expect("last check: Start failed for test:directed");
                h.assertTrue(
                        clock.waiting.containsKey(SMALL)
                                && clock.last.isEmpty()
                                && clock.pauses.isEmpty()
                                && clock.resting.isEmpty()
                                && w.book.running.isEmpty(),
                        "Rejected start counted");
            } finally {
                Stagger.register(id, candidate -> null);
                mob.discard();
            }
            w.facts.record(FIT);
            w.ticks(100);
            h.assertTrue(w.book.running.containsKey(EVENT), "Rejected start did not retry");
        }
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void costWhileWaiting(GameTestHelper h) {
        try (var w = new World(h)) {
            w.configure(new Director.Pace(4, 60000, 0, 0, 86400, 0), 2);
            for (int i = 0; i < 30; i++) w.player(i % 3 * 24);
            w.book.definitions.clear();
            for (int i = 0; i < 40; i++) w.add("wait" + i, "big", 1);
            var boss = EntityType.WITHER.create(w.level);
            boss.moveTo(w.pos.above(24).getCenter());
            h.assertTrue(w.level.addFreshEntity(boss), "No boss");
            try {
                w.ticks(100);
                long[] ticks = new long[1000];
                long[] retries = new long[1000];
                for (int i = -200; i < ticks.length; i++) {
                    long start = System.nanoTime();
                    for (int tick = 0; tick < 99; tick++) w.book.director.tick();
                    long retry = System.nanoTime();
                    w.book.director.tick();
                    long end = System.nanoTime();
                    if (i >= 0) {
                        ticks[i] = (end - start) / 100;
                        retries[i] = end - retry;
                    }
                    h.assertTrue(
                            w.book.director.clock.dates.get(BIG) == w.book.director.clock.now + 5,
                            "Retry changed");
                }
                h.assertTrue(
                        w.book.definitions.size() == 40
                                && w.players.size() == 30
                                && w.book.running.isEmpty(),
                        "Waiting workload changed");
                w.expect("last check: Boss nearby");
                Arrays.sort(ticks);
                Arrays.sort(retries);
                SlopEvents.LOG.info(
                        "MEASURED waiting director 40 definitions 30 players 1000 retries after 200 warmup, per tick median {} ns p95 {} ns, retry tick median {} ns p95 {} ns",
                        ticks[500],
                        ticks[949],
                        retries[500],
                        retries[949]);
            } finally {
                boss.discard();
            }
        }
        h.succeed();
    }
}
