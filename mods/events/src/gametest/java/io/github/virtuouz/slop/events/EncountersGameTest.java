package io.github.virtuouz.slop.events;

import static io.github.virtuouz.slop.events.EventsGameTest.bags;
import static io.github.virtuouz.slop.events.EventsGameTest.join;
import static io.github.virtuouz.slop.events.EventsGameTest.leave;
import static io.github.virtuouz.slop.events.EventsGameTest.mobs;
import static io.github.virtuouz.slop.events.EventsGameTest.reset;
import static io.github.virtuouz.slop.events.EventsGameTest.restart;
import static java.nio.charset.StandardCharsets.UTF_8;

import com.google.gson.JsonParser;
import io.github.virtuouz.slop.core.api.combat.Rolling;
import io.github.virtuouz.slop.core.api.config.ConfigFile;
import io.github.virtuouz.slop.core.api.event.LastCamp;
import io.github.virtuouz.slop.core.api.placed.PlacedBlocks;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** Each test runs its whole encounter within one tick of the world, clock and all. */
public final class EncountersGameTest implements FabricGameTest {
    @net.minecraft.gametest.framework.GameTest(template = EMPTY_STRUCTURE)
    public void wanderingHost(GameTestHelper h) {
        var config = SlopEvents.CONFIG;
        var id = SlopEvents.id("host");
        try (var stage = new Stage(h, 5000)) {
            h.assertTrue(EventSettings.DEFAULTS.disabled().contains(id), "Host active by default");
            SlopEvents.CONFIG =
                    new io.github.virtuouz.slop.core.api.config.ConfigFile<>(
                            "test",
                            java.nio.file.Path.of("unused"),
                            EventSettings.CODEC,
                            new EventSettings(List.of(), 16, 100));
            stage.move(stage.arena());
            stage.player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            stage.start(id);
            var host = stage.figures().getFirst();
            h.assertTrue(
                    host.getTags().contains("slop_events.host")
                            && host.getType() == net.minecraft.world.entity.EntityType.HUSK,
                    "Missing Host");
            var start = host.position();
            stage.ticks(6);
            h.assertTrue(!host.position().equals(start), "Standing still");
            stage.move(host.position().add(1, 0, 0));
            stage.ticks(1);
            h.assertTrue(host.state().equals("reach"), "No windup");
            host.hurt(stage.player.damageSources().playerAttack(stage.player), 100);
            h.assertTrue(!host.isAlive(), "Host cannot be killed");
        } finally {
            SlopEvents.CONFIG = config;
        }
        h.succeed();
    }

    private static final ResourceLocation LINE = SlopEvents.id("lantern_line");
    private static final ResourceLocation BELL = SlopEvents.id("buried_bell");
    private static final ResourceLocation FACE = SlopEvents.id("borrowed_face");

    /** One player on open, loaded ground, and a fresh book. */
    private static final class Stage implements AutoCloseable {
        final GameTestHelper h;
        final ServerLevel level;
        final ServerPlayer player;
        final long time;
        EventBook book;
        UUID run;
        private BlockPos floor;

        Stage(GameTestHelper h, int time) {
            this.h = h;
            level = h.getLevel();
            this.time = level.getDayTime();
            level.setDayTime(time);
            var at = h.absolutePos(new BlockPos(2, 2, 2));
            for (int x = -7; x <= 7; x++)
                for (int z = -7; z <= 7; z++)
                    level.getChunk((at.getX() >> 4) + x, (at.getZ() >> 4) + z);
            at = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at);
            player = join(h, at);
            player.setOnGround(true);
            book = reset(level);
        }

        /** The file as it is, but the ground of the test world is far below any real land. */
        void bring(ResourceLocation id) {
            String file = "/data/slop_events/slop_event/" + id.getPath() + ".json";
            try (var in =
                    new InputStreamReader(SlopEvents.class.getResourceAsStream(file), UTF_8)) {
                var json = JsonParser.parseReader(in).getAsJsonObject();
                json.getAsJsonObject("conditions").remove("min_y");
                book.add(EventDefinition.read(level.getServer(), id, json));
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }

        void start(ResourceLocation id) {
            if (id.getNamespace().equals("slop_events")) bring(id);
            h.assertTrue(book.start(id, player), "Can't start: " + book.reason(id, player));
            run = book.running.get(id).run;
            book.tick();
        }

        void ticks(int count) {
            for (int i = 0; i < count && !book.running.isEmpty(); i++) {
                level.setDayTime(level.getDayTime() + 1);
                book.tick();
            }
        }

        List<Figure> figures() {
            return mobs(level, run).stream().map(Figure.class::cast).toList();
        }

        /** Steps like a player's own game would send them. */
        void move(Vec3 to) {
            player.moveTo(to.x, to.y, to.z, player.getYRot(), player.getXRot());
        }

        void over(String what) {
            h.assertTrue(book.running.isEmpty(), what + " goes on");
            h.assertTrue(figures().isEmpty(), what + " left figures behind");
        }

        /** A wide floor above everything else, gone again at the end. */
        Vec3 arena() {
            floor = player.blockPosition().above(40);
            pave(Blocks.STONE);
            return floor.above().getBottomCenter();
        }

        private void pave(Block block) {
            for (var pos :
                    BlockPos.betweenClosed(floor.offset(-40, 0, -40), floor.offset(40, 0, 40)))
                level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_CLIENTS);
        }

        @Override
        public void close() {
            if (floor != null) pave(Blocks.AIR);
            reset(level);
            level.setDayTime(time);
            leave(player);
        }
    }

    private static double off(double seen, double wanted) {
        return Math.abs(seen - wanted);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void oneBlowPutsAllLanternsOut(GameTestHelper h) {
        try (var stage = new Stage(h, 18000)) {
            stage.start(LINE);
            h.assertTrue(stage.figures().size() == 8, "Seven bearers and the light of the gap");
            stage.ticks(120);
            h.assertTrue(
                    stage.figures().stream().filter(f -> f.state().equals("walk")).count() == 7,
                    "Not all lanterns are lit");
            var struck =
                    stage.figures().stream().filter(f -> f.state().equals("walk")).findAny().get();
            float health = struck.getHealth();
            struck.hurt(stage.level.damageSources().playerAttack(stage.player), 5);
            h.assertTrue(struck.getHealth() == health, "A bearer can be hurt");
            h.assertTrue(
                    stage.figures().stream().noneMatch(f -> f.state().equals("walk")),
                    "A lantern still burns");
            stage.ticks(100);
            stage.over("The line");
            h.assertTrue(bags(stage.player) == 0, "Paid for a blow");
        }
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void whoWalksInTheGapUntilDawnIsPaid(GameTestHelper h) {
        try (var stage = new Stage(h, 22000)) {
            var walk =
                    EventDefinition.read(
                            stage.level.getServer(),
                            ResourceLocation.parse("test:line"),
                            JsonParser.parseString(
                                            """
                                            {"quiet": true, "radius": 96, "reward": "slop_events:encounter",
                                            "phases": [{"name": "Line", "ticks": 3000,
                                            "actions": [{"id": "slop_events:lantern_line"}]}]}\
                                            """)
                                    .getAsJsonObject());
            stage.book.add(walk);
            stage.start(walk.id());
            stage.ticks(70);
            var light =
                    stage.figures().stream().filter(f -> f.state().equals("unlit")).findAny().get();
            for (int i = 0; i < 1300 && !stage.book.running.isEmpty(); i++) {
                stage.move(light.position());
                stage.ticks(1);
                if (i == 5) h.assertTrue(light.state().equals("walk"), "The gap isn't taken");
            }
            stage.over("The line");
            h.assertTrue(bags(stage.player) == 1, "No bag at dawn: " + bags(stage.player));
        }
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void nothingComesBackAfterARestart(GameTestHelper h) throws IOException {
        for (var id : List.of(LINE, BELL, FACE)) {
            try (var stage = new Stage(h, id == LINE ? 18000 : 6000)) {
                stage.start(id);
                stage.ticks(100);
                stage.book = restart(h, stage.book, id == BELL);
                h.assertTrue(stage.figures().isEmpty(), id + " left figures at the stop");
                stage.ticks(3);
                stage.over(id.toString());
                h.assertTrue(bags(stage.player) == 0, id + " paid for a restart");
            }
        }
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void leavingEndsIt(GameTestHelper h) {
        for (var id : List.of(LINE, BELL, FACE)) {
            try (var stage = new Stage(h, id == LINE ? 18000 : 6000)) {
                stage.start(id);
                stage.ticks(100);
                stage.move(stage.player.position().add(400, 0, 0));
                stage.ticks(260);
                stage.over(id.toString());
            }
        }
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theBellPassesWhoStandsStill(GameTestHelper h) {
        try (var stage = new Stage(h, 6000)) {
            stage.start(BELL);
            stage.ticks(900);
            stage.over("The bell");
            h.assertTrue(
                    stage.player.getHealth() == stage.player.getMaxHealth(), "Hurt for standing");
        }
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void runningLuresTheBellUpAndItCanBeKilled(GameTestHelper h) {
        try (var stage = new Stage(h, 6000)) {
            var home = stage.player.position();
            stage.start(BELL);
            stage.player.setSprinting(true);
            for (int i = 0; i < 700 && stage.figures().isEmpty(); i++) {
                stage.move(home.add(i % 40 < 20 ? i % 40 * 0.2 : (40 - i % 40) * 0.2, 0, 0));
                stage.player.setOnGround(true);
                stage.ticks(1);
            }
            h.assertTrue(stage.figures().size() == 1, "It never came up");
            var bell = stage.figures().getFirst();
            h.assertTrue(bell.distanceTo(stage.player) < 10, "It came up elsewhere");
            stage.player.setSprinting(false);
            for (int i = 0; i < 40 && bell.isAlive(); i++) {
                bell.invulnerableTime = 0;
                bell.hurt(stage.level.damageSources().playerAttack(stage.player), 10);
            }
            h.assertTrue(!bell.isAlive(), "It can't be killed");
            stage.ticks(40);
            stage.over("The bell");
            h.assertTrue(bags(stage.player) == 1, "No bag for the bell");
        }
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void walkingNeverBringsTheBellUp(GameTestHelper h) {
        try (var stage = new Stage(h, 6000)) {
            var home = stage.player.position();
            stage.start(BELL);
            for (int i = 0; i < 1800 && !stage.book.running.isEmpty(); i++) {
                stage.move(home.add(i % 80 < 40 ? i % 80 * 0.2 : (80 - i % 80) * 0.2, 0, 0));
                stage.player.setOnGround(true);
                stage.ticks(1);
                h.assertTrue(stage.figures().isEmpty(), "It heard a walk");
            }
            stage.over("The bell");
        }
        h.succeed();
    }

    private static Figure face(Stage stage) {
        // The boxes around the tests would be in its view and in its way.
        stage.move(stage.arena());
        stage.start(FACE);
        for (int i = 0; i < 190 && stage.figures().isEmpty(); i++) stage.ticks(1);
        stage.h.assertTrue(stage.figures().size() == 1, "Nobody waves");
        var figure = stage.figures().getFirst();
        look(stage, figure);
        stage.ticks(75);
        stage.h.assertTrue(figure.state().equals("copy"), "It doesn't copy: " + figure.state());
        return figure;
    }

    private static void look(Stage stage, Entity at) {
        stage.player.setYRot(Encounter.yaw(at.position().subtract(stage.player.position())));
        stage.player.setXRot(0);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theFaceCopiesLateAndSlipsOverARoll(GameTestHelper h) {
        try (var stage = new Stage(h, 6000)) {
            var figure = face(stage);
            var from = figure.position();
            double far = figure.distanceTo(stage.player);
            var toward = Encounter.flat(from.subtract(stage.player.position()));
            // Two blocks closer, and a moment later it has come two blocks closer too.
            for (int i = 0; i < 10; i++) {
                stage.move(stage.player.position().add(toward.scale(0.2)));
                stage.ticks(1);
            }
            h.assertTrue(figure.position().distanceTo(from) < 0.3, "It copied at once");
            stage.ticks(20);
            h.assertTrue(off(figure.distanceTo(stage.player), far - 4) < 0.6, "It didn't come");
            Rolling.provide(player -> player == stage.player);
            try {
                stage.ticks(1);
            } finally {
                Rolling.provide(player -> false);
            }
            h.assertTrue(figure.state().equals("copy"), "It slipped too early");
            stage.ticks(20);
            h.assertTrue(figure.state().equals("slip"), "It can roll: " + figure.state());
            stage.ticks(60);
            h.assertTrue(figure.state().equals("stalk"), "It never showed itself");
            for (int i = 0; i < 40 && figure.isAlive(); i++) {
                figure.invulnerableTime = 0;
                figure.hurt(stage.level.damageSources().playerAttack(stage.player), 10);
            }
            stage.ticks(40);
            stage.over("The face");
            h.assertTrue(bags(stage.player) == 1, "No bag for the face");
        }
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void turningAwayIsEnoughForTheFace(GameTestHelper h) {
        try (var stage = new Stage(h, 6000)) {
            face(stage);
            stage.player.setYRot(stage.player.getYRot() + 180);
            stage.ticks(210);
            stage.over("The face");
            h.assertTrue(bags(stage.player) == 0, "Paid for nothing");
        }
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aFaceCanBeKept(GameTestHelper h) {
        try (var stage = new Stage(h, 6000)) {
            var server = stage.level.getServer();
            var friend = join(h, stage.player.blockPosition());
            try {
                h.assertTrue(
                        Faces.pick(stage.player).getId().equals(friend.getUUID()),
                        "Not the friend");
                Faces.keep(server, friend.getUUID(), true);
                h.assertTrue(
                        Faces.pick(stage.player).getId().equals(stage.player.getUUID()),
                        "Not their own when the friend says no");
                Faces.keep(server, stage.player.getUUID(), true);
                var stranger = Faces.pick(stage.player).getId();
                h.assertTrue(
                        !stranger.equals(friend.getUUID())
                                && !stranger.equals(stage.player.getUUID()),
                        "Took a face that was kept");
            } finally {
                Faces.keep(server, friend.getUUID(), false);
                Faces.keep(server, stage.player.getUUID(), false);
                leave(friend);
            }
        }
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void noEncounterNearAHomeOrABigEvent(GameTestHelper h) {
        try (var stage = new Stage(h, 6000)) {
            var wall = stage.player.blockPosition().offset(20, 0, 20);
            wall = new BlockPos(wall.getX() & ~1, wall.getY(), wall.getZ() & ~1);
            for (int i = 0; i < 24; i++) {
                var at = wall.offset(i % 12, i / 12 * 2 - 2, 0);
                PlacedBlocks.set(stage.level, at, true);
                PlacedBlocks.set(stage.level, at.south(), true);
            }
            h.assertTrue(
                    "Too close to a home".equals(stage.book.blocked(BELL, stage.player)),
                    "Starts beside a house: " + stage.book.blocked(BELL, stage.player));
            for (int i = 0; i < 24; i++) {
                var at = wall.offset(i % 12, i / 12 * 2 - 2, 0);
                PlacedBlocks.set(stage.level, at, false);
                PlacedBlocks.set(stage.level, at.south(), false);
            }
            var poi = stage.level.getPoiManager();
            var bell = stage.player.blockPosition().offset(20, 3, 0);
            var meeting =
                    BuiltInRegistries.POINT_OF_INTEREST_TYPE.getHolderOrThrow(PoiTypes.MEETING);
            poi.add(bell, meeting);
            poi.take(type -> type.is(PoiTypes.MEETING), (type, at) -> at.equals(bell), bell, 1);
            var village = stage.book.blocked(BELL, stage.player);
            poi.remove(bell);
            h.assertTrue("Too close to a home".equals(village), "Starts in a village: " + village);
            stage.start(BELL);
            var big =
                    EventDefinition.read(
                            stage.level.getServer(),
                            ResourceLocation.parse("test:big"),
                            JsonParser.parseString(
                                            """
                                            {"director": {"kind": "big"},
                                            "phases": [{"name": "Big", "ticks": 20}]}\
                                            """)
                                    .getAsJsonObject());
            stage.book.add(big);
            h.assertTrue(stage.book.start(big.id(), stage.player), "The big event waits");
            h.assertTrue(!stage.book.running.containsKey(BELL), "The bell goes on in a big event");
        }
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void noEncounterUnderABloodMoonHoweverFar(GameTestHelper h) {
        try (var stage = new Stage(h, 6000)) {
            var at = stage.player.blockPosition().offset(700, 0, 0);
            stage.level.getChunk(at);
            var far = join(h, at);
            try {
                stage.start(BELL);
                var moon =
                        EventDefinition.read(
                                stage.level.getServer(),
                                ResourceLocation.parse("test:moon"),
                                JsonParser.parseString(
                                                """
                                                {"name": "Red Night", "sky": "slop_events:blood_moon",
                                                "director": {"kind": "big"},
                                                "phases": [{"name": "Dusk", "ticks": 200}]}\
                                                """)
                                        .getAsJsonObject());
                stage.book.add(moon);
                h.assertTrue(
                        stage.book.start(moon.id(), far),
                        "The moon waits: " + stage.book.reason(moon.id(), far));
                h.assertTrue(!stage.book.running.containsKey(BELL), "The bell goes on");
                h.assertTrue(stage.figures().isEmpty(), "The bell left something behind");
                for (var id : List.of(LINE, BELL, FACE)) {
                    stage.bring(id);
                    var why = stage.book.blocked(id, stage.player);
                    h.assertTrue("During Red Night".equals(why), id + " may begin: " + why);
                }
            } finally {
                leave(far);
            }
        }
        h.succeed();
    }

    private static Figure bare(Stage stage) {
        var figure = face(stage);
        figure.hurt(stage.level.damageSources().playerAttack(stage.player), 1);
        stage.ticks(60);
        stage.h.assertTrue(figure.state().equals("stalk"), "Not bare: " + figure.state());
        var player = stage.player;
        figure.moveTo(player.position().add(10, 0, 0));
        // Players who have just come can't be hurt for a while, nor can creative ones.
        player.getAbilities().invulnerable = false;
        for (int i = 0; i < 60; i++) player.tick();
        stage.h.assertTrue(
                player.hurt(stage.level.damageSources().mobAttack(figure), 1), "Can't be hurt");
        player.invulnerableTime = 0;
        player.setDeltaMovement(Vec3.ZERO);
        return figure;
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theBareFaceStaysInSight(GameTestHelper h) {
        try (var stage = new Stage(h, 6000)) {
            var figure = bare(stage);
            float health = stage.player.getHealth();
            boolean leapt = false;
            for (int i = 0; i < 400 && !(leapt && figure.state().equals("stalk")); i++) {
                stage.ticks(1);
                leapt |= figure.state().equals("lunge");
                double far =
                        figure.position().subtract(stage.player.position()).horizontalDistance();
                h.assertTrue(far > 1.2, "It stands in the view at " + far);
            }
            h.assertTrue(leapt, "It never leapt");
            h.assertTrue(stage.player.getHealth() < health, "It missed somebody standing still");
            // Whoever walks into it sees it step back.
            stage.move(figure.position().add(1, 0, 0));
            stage.ticks(12);
            double far = figure.position().subtract(stage.player.position()).horizontalDistance();
            h.assertTrue(far > 2.5, "It stays in the view at " + far);
        }
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aStepAsideIsEnoughForTheLeap(GameTestHelper h) {
        try (var stage = new Stage(h, 6000)) {
            var figure = bare(stage);
            float health = stage.player.getHealth();
            for (int i = 0; i < 400 && !figure.state().equals("lunge"); i++) stage.ticks(1);
            h.assertTrue(figure.state().equals("lunge"), "It never leapt");
            var way = Encounter.flat(stage.player.position().subtract(figure.position()));
            stage.move(stage.player.position().add(-way.z * 1.6, 0, way.x * 1.6));
            for (int i = 0; i < 20 && figure.state().equals("lunge"); i++) stage.ticks(1);
            h.assertTrue(stage.player.getHealth() == health, "It hit beside itself");
        }
        h.succeed();
    }

    private static final ResourceLocation CAMP = SlopEvents.id("second_campfire");

    private static List<Entity> parts(Stage stage) {
        var parts = new java.util.ArrayList<Entity>();
        for (var part : stage.level.getAllEntities()) {
            if (stage.run.equals(((EventMob) part).slopEvents$owner())) parts.add(part);
        }
        return parts;
    }

    private static Interaction lid(Stage stage) {
        return parts(stage).stream()
                .filter(Interaction.class::isInstance)
                .map(Interaction.class::cast)
                .findFirst()
                .orElseThrow();
    }

    /** The real provider and its disk writes are exercised by Slop Graves. */
    private static final class Loss implements LastCamp.Losses, AutoCloseable {
        private final ConfigFile<EventSettings> original = SlopEvents.CONFIG;
        private final ServerPlayer owner;
        private final LastCamp.Offer offer;
        private int claims;

        Loss(Stage stage) {
            this(stage, new ItemStack(Items.EMERALD));
        }

        Loss(Stage stage, ItemStack picture) {
            offer = new LastCamp.Offer(UUID.randomUUID(), UUID.randomUUID(), picture);
            owner = stage.player;
            stage.move(stage.arena());
            stage.bring(CAMP);
            stage.h.assertTrue(
                    EventSettings.DEFAULTS.disabled().contains(CAMP), "Enabled by default");
            SlopEvents.CONFIG =
                    new ConfigFile<>(
                            "test",
                            Path.of("unused"),
                            EventSettings.CODEC,
                            new EventSettings(List.of(), 16, 100));
            stage.h.assertFalse(stage.book.start(CAMP, owner), "Started without Graves");
            LastCamp.provideLosses(this);
        }

        @Override
        public Optional<LastCamp.Offer> offer(ServerPlayer player) {
            return player == owner && claims == 0 ? Optional.of(offer) : Optional.empty();
        }

        @Override
        public boolean claim(ServerPlayer player, LastCamp.Offer shown) {
            claims++;
            return player.getInventory().add(shown.picture().copy());
        }

        @Override
        public void close() {
            LastCamp.provideLosses(null);
            SlopEvents.CONFIG = original;
        }
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void hostAndCampShareTheSmallDraw(GameTestHelper h) {
        var host = SlopEvents.id("host");
        for (var first : List.of(host, CAMP)) {
            var other = first.equals(host) ? CAMP : host;
            try (var s = new Stage(h, 18000);
                    var loss = new Loss(s)) {
                s.player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                s.bring(host);
                s.start(first);
                h.assertTrue(loss.claims == 0, "Claimed on start");
                var director = s.book.director;
                var entry = s.book.definitions.get(first).director();
                h.assertTrue(entry.kind() == Director.Kind.SMALL, "Outside the small draw");
                h.assertTrue(
                        director.report().stream()
                                .anyMatch(line ->
                                        line.startsWith(other + " / ")
                                                && line.contains("Overlaps " + first)),
                        "Overlapping encounter allowed: " + director.report());
                var owner = s.player.getUUID();
                var settings = DirectorSettings.DEFAULTS;
                var pace = settings.pace();
                director.clock.started(
                        new Director.Choice(first.toString(), entry, owner),
                        List.of(List.of(owner)),
                        pace);
                h.assertTrue(
                        director.report().stream()
                                .anyMatch(line ->
                                        line.startsWith(other + " / ")
                                                && line.contains("Group resting")),
                        "Same player eligible again");
                // Shortest default gap, even at maximum pressure and minimum jitter.
                int gap =
                        pace.gap(
                                Director.Kind.SMALL,
                                new java.util.Random(1) {
                                    @Override
                                    public double nextDouble() {
                                        return 0;
                                    }
                                },
                                settings.ceiling());
                h.assertTrue(gap >= 600, "Two small dates in one normal night");
            }
        }
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theCampHasNoWorkingBlocksOrSecondHelping(GameTestHelper h) throws IOException {
        try (var s = new Stage(h, 6000);
                var loss = new Loss(s)) {
            var player = s.player;
            player.setHealth(8);
            h.assertFalse(s.book.start(CAMP, player), "Started for a wounded player");
            player.setHealth(player.getMaxHealth());
            s.start(CAMP);
            var chest = lid(s);
            var sleeper = s.figures().getFirst();
            h.assertTrue(
                    s.figures().size() == 1 && sleeper.hasPose(Pose.SLEEPING),
                    "Expected one sleeper");
            h.assertTrue(
                    parts(s).stream()
                            .anyMatch(part ->
                                    part instanceof Display.BlockDisplay d
                                            && d.getBlockState().is(Blocks.CAMPFIRE)),
                    "No plain fire");
            for (var part : parts(s)) {
                h.assertFalse(part.saveAsPassenger(new CompoundTag()), "A part can be saved");
                h.assertTrue(s.level.isEmptyBlock(part.blockPosition()), "Placed a real block");
            }
            s.move(chest.position().add(0, 0, -2));
            var other = join(h, player.blockPosition());
            try {
                chest.interact(other, InteractionHand.MAIN_HAND);
                h.assertTrue(other.containerMenu == other.inventoryMenu, "Guest opened the chest");
                chest.interact(player, InteractionHand.MAIN_HAND);
                var menu = player.containerMenu;
                h.assertTrue(
                        menu != player.inventoryMenu && menu.getSlot(4).getItem().is(Items.EMERALD),
                        "Nothing in chest");
                menu.clicked(4, 0, ClickType.THROW, player);
                menu.clicked(4, 0, ClickType.SWAP, player);
                h.assertTrue(loss.claims == 0 && menu.getCarried().isEmpty(), "Moved preview");
                chest.skipAttackInteraction(player);
                menu.clicked(4, 0, ClickType.PICKUP, player);
                s.ticks(1);
                s.over("Broken chest");
                h.assertTrue(parts(s).isEmpty() && loss.claims == 0, "Left camp or gave a drop");
                player.closeContainer();
            } finally {
                leave(other);
            }
            s.move(s.floor.above().getBottomCenter());
            s.start(CAMP);
            var next = lid(s);
            s.move(next.position().add(0, 0, -2));
            next.interact(player, InteractionHand.MAIN_HAND);
            var open = player.containerMenu;
            s.book = restart(h, s.book, true);
            s.ticks(2);
            open.clicked(4, 0, ClickType.PICKUP, player);
            h.assertTrue(parts(s).isEmpty() && loss.claims == 0, "Old menu worked after restart");
            s.over("Reloaded camp");
        }
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theWandererWakesThenFightsOnlyForTheLoot(GameTestHelper h) {
        try (var s = new Stage(h, 16000);
                var loss = new Loss(s, new ItemStack(Items.EMERALD, 64))) {
            var player = s.player;
            player.getAbilities().invulnerable = false;
            for (int i = 0; i < 60; i++) player.tick();
            s.start(CAMP);
            var chest = lid(s);
            var sleeper = s.figures().getFirst();
            s.move(chest.position().add(0, 0, -2));
            chest.interact(player, InteractionHand.MAIN_HAND);
            var menu = player.containerMenu;
            s.ticks(55);
            h.assertTrue(sleeper.hasPose(Pose.SLEEPING), "Woke on opening");
            menu.clicked(4, 0, ClickType.QUICK_MOVE, player);
            menu.clicked(4, 0, ClickType.PICKUP, player);
            h.assertTrue(
                    loss.claims == 1
                            && player.getInventory().countItem(Items.EMERALD) == 64
                            && menu.getCarried().isEmpty(),
                    "Second helping");
            float health = player.getHealth();
            s.ticks(40);
            h.assertTrue(
                    sleeper.hasPose(Pose.STANDING)
                            && sleeper.getMainHandItem().is(Items.STONE_SWORD)
                            && player.getHealth() == health,
                    "No time to step back");
            s.move(sleeper.position().add(0, 0, -2));
            s.ticks(30);
            h.assertTrue(player.getHealth() < health, "Never struck");
            player.getInventory().getItem(0).shrink(63);
            s.ticks(1);
            h.assertTrue(s.figures().size() == 1, "Still carrying part of the stack");
            player.getInventory().clearContent();
            s.ticks(1);
            s.over("Left the loot");
            h.assertTrue(parts(s).isEmpty() && bags(player) == 0, "Left scenery or paid a bag");
        }
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aCampAvoidsPathsAndEvenOnePlacedWall(GameTestHelper h) {
        try (var s = new Stage(h, 6000);
                var loss = new Loss(s)) {
            var player = s.player;
            var site = player.blockPosition().south(22);
            var path = site.east(5).below();
            s.level.setBlockAndUpdate(path, Blocks.DIRT_PATH.defaultBlockState());
            player.getInventory().add(new ItemStack(Items.DIAMOND_SWORD));
            for (var item :
                    List.of(
                            Items.DIAMOND_HELMET,
                            Items.DIAMOND_CHESTPLATE,
                            Items.DIAMOND_LEGGINGS,
                            Items.DIAMOND_BOOTS))
                player.getInventory()
                        .armor
                        .set(
                                player.getEquipmentSlotForItem(new ItemStack(item)).getIndex(),
                                new ItemStack(item));
            s.start(CAMP);
            h.assertTrue(parts(s).isEmpty(), "Camp beside path");
            s.level.setBlockAndUpdate(path, Blocks.STONE.defaultBlockState());
            s.ticks(2);
            var sleeper = s.figures().getFirst();
            h.assertTrue(sleeper.getMaxHealth() > 30, "No scaling");
            var wall = sleeper.blockPosition().east(15).below();
            PlacedBlocks.set(s.level, wall, true);
            try {
                s.ticks(40);
                s.over("Wall near camp");
                h.assertTrue(parts(s).isEmpty() && loss.claims == 0, "Left something");
            } finally {
                PlacedBlocks.set(s.level, wall, false);
            }
        }
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void usingTheBladeDoesNotEndTheFight(GameTestHelper h) {
        try (var s = new Stage(h, 12000);
                var loss = new Loss(s, new ItemStack(Items.IRON_SWORD))) {
            s.start(CAMP);
            var chest = lid(s);
            s.move(chest.position().add(0, 0, -2));
            chest.interact(s.player, InteractionHand.MAIN_HAND);
            s.player.containerMenu.clicked(4, 0, ClickType.PICKUP, s.player);
            h.assertTrue(loss.claims == 1, "No blade");
            var blade = s.player.getInventory().getItem(0);
            h.assertTrue(blade.is(Items.IRON_SWORD), "Wrong item");
            blade.setDamageValue(2);
            s.ticks(55);
            h.assertTrue(
                    s.figures().size() == 1 && !s.figures().getFirst().hasPose(Pose.SLEEPING),
                    "A nick in the blade ended the fight");
            s.move(chest.position().add(0, 0, -36));
            s.ticks(1);
            s.over("Escaped");
            h.assertTrue(parts(s).isEmpty(), "Left part of the camp");
        }
        h.succeed();
    }
}
