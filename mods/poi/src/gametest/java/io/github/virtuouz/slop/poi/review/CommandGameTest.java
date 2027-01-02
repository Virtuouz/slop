package io.github.virtuouz.slop.poi.review;

import io.github.virtuouz.slop.poi.SlopPoi;
import io.github.virtuouz.slop.poi.planner.Recipe;
import io.github.virtuouz.slop.poi.planner.Review;
import io.github.virtuouz.slop.poi.world.LargePlaceGameTest;
import io.github.virtuouz.slop.poi.world.PlanPiece;
import io.github.virtuouz.slop.poi.world.PoiWorld;
import io.github.virtuouz.slop.poi.world.SavedPlace;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;
import java.util.function.IntSupplier;
import java.util.stream.LongStream;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.DisconnectionDetails;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;

/**
 * The commands of {@code /slop_poi}. Each test has its own far corner of the world and its own
 * batch, because a server builds one job at a time.
 *
 * <p>The test server ticks as fast as it can, while planning and chunk loading take real time. So
 * every wait first lets that time pass ({@link #letWorkHappen}), and a timeout in ticks counts the
 * job's own steps and not the speed of the machine.
 */
public final class CommandGameTest implements FabricGameTest {
    /** Ticks a test gets, several times what the largest job has steps. */
    private static final int TIMEOUT = 6000;

    /** Real time after which planning or a chunk is taken to be stuck. */
    private static final long STUCK = TimeUnit.SECONDS.toNanos(120);

    /** Who sends the commands, and what was said to them. */
    private static final class Sender implements CommandSource {
        final List<String> heard = new ArrayList<>();
        final ServerLevel level;
        final BlockPos feet;

        Sender(GameTestHelper helper, int x) {
            this(helper, x, 100);
        }

        Sender(GameTestHelper helper, int x, int y) {
            // What a failed test left behind must not hold up this one.
            Jobs.stop();
            this.level = helper.getLevel();
            // Counted from the test's own spot, which is somewhere else in every run: a world that
            // is kept between runs still has what the last one built.
            BlockPos here = helper.absolutePos(BlockPos.ZERO);
            this.feet = new BlockPos(here.getX() + x, y, here.getZ() + 20_000);
        }

        CommandSourceStack stack(int permission) {
            return level.getServer()
                    .createCommandSourceStack()
                    .withSource(this)
                    .withLevel(level)
                    .withPermission(permission)
                    .withPosition(Vec3.atBottomCenterOf(feet))
                    // Looking south.
                    .withRotation(Vec2.ZERO);
        }

        void run(String command) {
            level.getServer().getCommands().performPrefixedCommand(stack(2), command);
        }

        /** A command that draws a seed, which is this one. */
        void run(String command, int seed) {
            IntSupplier before = PoiCommands.drawnSeeds;
            PoiCommands.drawnSeeds = () -> seed;
            try {
                run(command);
            } finally {
                PoiCommands.drawnSeeds = before;
            }
        }

        boolean told(String part) {
            return heard.stream().anyMatch(line -> line.contains(part));
        }

        @Override
        public void sendSystemMessage(Component message) {
            heard.add(message.getString());
        }

        @Override
        public boolean acceptsSuccess() {
            return true;
        }

        @Override
        public boolean acceptsFailure() {
            return true;
        }

        @Override
        public boolean shouldInformAdmins() {
            return false;
        }
    }

    /** The places the commands put ahead of a sender. */
    private static List<SavedPlace> built(Sender sender) {
        BoundingBox around = new BoundingBox(sender.feet).inflatedBy(200);
        return Placed.of(sender.level).places().stream()
                .filter(place -> around.isInside(place.origin()))
                .toList();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "slopPoiNames")
    public void wrongNamesAreSaidClearlyAndRightOnesSuggested(GameTestHelper helper) {
        Sender sender = new Sender(helper, 30_000);
        sender.run("slop_poi place slop_poi_test:castle");
        helper.assertTrue(
                sender.told("There is no place slop_poi_test:castle. There are: ")
                        && sender.told("slop_poi_test:watchtower"),
                "Unknown place: " + sender.heard);
        sender.run("slop_poi grid slop_poi_test:castle");
        sender.run("slop_poi grid slop_poi_test:watchtower slop_poi_test:marble");
        helper.assertTrue(
                sender.told("is no style of slop_poi_test:watchtower. It has: slop_poi_test:stone"),
                "Unknown style: " + sender.heard);
        sender.run("slop_poi grid slop_poi_test:watchtower slop_poi_test:stone x:y");
        helper.assertTrue(sender.told("x:y is no history of"), "Unknown history: " + sender.heard);
        sender.run("slop_poi place slop_poi_test:watchtower 1 x:y");
        sender.run("slop_poi confirm");
        helper.assertTrue(sender.told("nothing of yours to confirm"), "Confirm: " + sender.heard);
        helper.assertTrue(Jobs.current() == null, "A wrong name started a job");

        var dispatcher = helper.getLevel().getServer().getCommands().getDispatcher();
        String typed = "slop_poi place slop_poi_test:w";
        var suggested =
                dispatcher
                        .getCompletionSuggestions(dispatcher.parse(typed, sender.stack(2)))
                        .join()
                        .getList()
                        .stream()
                        .map(s -> s.getText())
                        .toList();
        helper.assertTrue(
                suggested.equals(List.of("slop_poi_test:watchtower")), "Suggests " + suggested);
        String style = "slop_poi grid slop_poi_test:watchtower ";
        helper.assertTrue(
                dispatcher
                        .getCompletionSuggestions(dispatcher.parse(style, sender.stack(2)))
                        .join()
                        .getList()
                        .stream()
                        .anyMatch(s -> s.getText().equals("slop_poi_test:stone")),
                "No style is suggested");
        helper.assertFalse(
                dispatcher.getRoot().getChild("slop_poi").canUse(sender.stack(1)),
                "Not only for operators");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "slopPoiPlace", timeoutTicks = TIMEOUT)
    public void aSeedGivesTheSamePlaceAgain(GameTestHelper helper) {
        Sender first = new Sender(helper, 40_000);
        Sender second = new Sender(helper, 41_000);
        first.run("slop_poi place slop_poi_test:watchtower 77");
        helper.startSequence()
                .thenWaitUntil(() -> done(helper))
                .thenExecute(() -> second.run("slop_poi place slop_poi_test:watchtower 77"))
                .thenWaitUntil(() -> done(helper))
                .thenExecute(() -> {
                    helper.assertTrue(first.told("with seed 77"), "No seed: " + first.heard);
                    SavedPlace a = built(first).get(0);
                    SavedPlace b = built(second).get(0);
                    helper.assertTrue(a.plan().equals(b.plan()), "Two plans of one seed");
                    helper.assertTrue(a.setting().isPresent(), "The land was not measured");
                    BoundingBox area = Outline.of(a);
                    int solid = 0;
                    for (BlockPos pos :
                            BlockPos.betweenClosed(
                                    area.minX(),
                                    area.minY(),
                                    area.minZ(),
                                    area.maxX(),
                                    area.maxY(),
                                    area.maxZ())) {
                        var there = first.level.getBlockState(pos);
                        var again = second.level.getBlockState(pos.offset(1000, 0, 0));
                        // The ground below the floor is the world's own.
                        if (pos.getY() >= a.origin().getY()) {
                            helper.assertTrue(
                                    there.getBlock() == again.getBlock(), "Differs at " + pos);
                            solid += there.isAir() ? 0 : 1;
                        }
                    }
                    helper.assertTrue(solid > 50, "Only " + solid + " blocks");
                })
                .thenSucceed();
    }

    /**
     * Blocks the tick until the job's next step, or an answer, can happen. Chunks only arrive while
     * someone runs the chunk source's tasks, so this does that.
     */
    private static void letWorkHappen(GameTestHelper helper) {
        long giveUp = System.nanoTime() + STUCK;
        BuildJob job = Jobs.current();
        while (job != null && job.waiting() || Answers.pending()) {
            if (System.nanoTime() > giveUp) {
                throw new GameTestAssertException("Stuck: " + job);
            }
            if (!helper.getLevel().getChunkSource().pollTask()) {
                LockSupport.parkNanos(100_000);
            }
        }
    }

    private static void done(GameTestHelper helper) {
        letWorkHappen(helper);
        helper.assertTrue(Jobs.current() == null, "Still building");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "slopPoiPlaceLarge", timeoutTicks = TIMEOUT)
    public void aPlaceOfPartsIsPutIntoTheLand(GameTestHelper helper) {
        Sender sender = new Sender(helper, 45_000);
        sender.run("slop_poi place test_castle:village 5");
        helper.startSequence()
                .thenWaitUntil(() -> done(helper))
                .thenExecute(() -> {
                    helper.assertTrue(built(sender).size() == 1, "Not built: " + sender.heard);
                    SavedPlace village = built(sender).get(0);
                    helper.assertTrue(
                            village.setting().orElseThrow().relief().isPresent(),
                            "The land around was not measured");
                    LargePlaceGameTest.check(helper, sender.level, village);
                })
                .thenSucceed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "slopPoiGrid", timeoutTicks = TIMEOUT)
    public void aGridIsBuiltOverManyTicksInTheNamedTheme(GameTestHelper helper) {
        Sender sender = new Sender(helper, 50_000);
        // The first seed is one that the planner once gave up on too early.
        sender.run(
                "slop_poi grid slop_poi_test:cellar slop_poi_test:stone slop_poi_test:abandoned",
                242084);
        helper.assertTrue(built(sender).isEmpty(), "Built at once");
        int[] seen = {0};
        // At most one more place in any tick.
        helper.onEachTick(() -> {
            int now = built(sender).size();
            helper.assertTrue(now - seen[0] <= 1, now - seen[0] + " places in one tick");
            seen[0] = now;
        });
        helper.startSequence()
                .thenWaitUntil(() -> done(helper))
                .thenExecute(() -> {
                    helper.assertTrue(
                            sender.told("Built 25 of 25 places"), "Report: " + sender.heard);
                    List<SavedPlace> places = built(sender);
                    helper.assertTrue(places.size() == 25, places.size() + " places");
                    for (SavedPlace place : places) {
                        helper.assertTrue(
                                place.plan().theme().history().equals("slop_poi_test:abandoned"),
                                "Another history: " + place.plan().theme());
                    }
                    helper.assertTrue(
                            places.stream().map(p -> p.plan().seed()).distinct().count() == 25,
                            "The same seed twice");
                    helper.assertTrue(
                            places.stream().anyMatch(p -> p.plan().seed() == 242084),
                            "Not the seeds that were drawn");
                    for (int i = 0; i < 25; i++) {
                        for (int j = 0; j < i; j++) {
                            helper.assertFalse(
                                    Outline.of(places.get(i)).intersects(Outline.of(places.get(j))),
                                    "Two places touch");
                        }
                    }
                })
                .thenSucceed();
    }

    /**
     * With height for two floors only, the smallest sites have no space for the three rooms a
     * watchtower needs.
     */
    @GameTest(template = EMPTY_STRUCTURE, batch = "slopPoiGridFails", timeoutTicks = TIMEOUT)
    public void aGridIsBuiltWithoutTheSeedsThatGiveNoPlan(GameTestHelper helper) {
        int height = 10;
        Sender sender = new Sender(helper, 110_000, helper.getLevel().getMaxBuildHeight() - height);
        sender.run("slop_poi grid slop_poi_test:watchtower", 0);
        helper.startSequence()
                .thenWaitUntil(() -> done(helper))
                .thenExecute(() -> {
                    List<Long> without = List.of(20L, 44L, 68L);
                    Recipe recipe =
                            SlopPoi.catalog().recipe("slop_poi_test:watchtower").orElseThrow();
                    for (long seed : without) {
                        String reason =
                                PoiWorld.planner()
                                        .plan(recipe, Review.site(recipe, seed, height), seed)
                                        .reason();
                        helper.assertTrue(
                                !reason.isEmpty()
                                        && sender.heard.contains(
                                                "No plan for seed " + seed + ": " + reason),
                                "Seed " + seed + " (" + reason + "): " + sender.heard);
                    }
                    helper.assertTrue(
                            sender.told("Built 22 of 25 places, seeds 0 to 96 in steps of 4"),
                            "Report: " + sender.heard);
                    helper.assertTrue(
                            sender.heard.stream().filter(s -> s.startsWith("No plan")).count() == 3,
                            "Other seeds: " + sender.heard);
                    List<Long> expected =
                            LongStream.range(0, 25)
                                    .map(i -> i * 4)
                                    .boxed()
                                    .filter(seed -> !without.contains(seed))
                                    .toList();
                    List<SavedPlace> places = built(sender);
                    helper.assertTrue(
                            places.stream()
                                    .map(p -> p.plan().seed())
                                    .sorted()
                                    .toList()
                                    .equals(expected),
                            "Built: " + places.stream().map(p -> p.plan().seed()).toList());
                    for (SavedPlace place : places) {
                        BoundingBox area = Outline.of(place);
                        helper.assertTrue(
                                BlockPos.betweenClosedStream(area)
                                        .anyMatch(pos -> !sender.level.isEmptyBlock(pos)),
                                "Nothing stands at " + place.origin());
                    }
                })
                .thenSucceed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "slopPoiBuiltUp", timeoutTicks = TIMEOUT)
    public void builtUpGroundIsOnlyOverwrittenWhenConfirmed(GameTestHelper helper) {
        Sender sender = new Sender(helper, 60_000);
        // A place starts 8 blocks ahead and is at least 7 long and wide.
        BlockPos someones = sender.feet.offset(0, 1, 11);
        sender.level.setBlockAndUpdate(someones, Blocks.GOLD_BLOCK.defaultBlockState());
        sender.run("slop_poi place slop_poi_test:watchtower 5");
        helper.startSequence()
                .thenWaitUntil(() -> asking(helper))
                .thenExecute(() -> {
                    helper.assertTrue(sender.told("look built"), "No question: " + sender.heard);
                    helper.assertTrue(built(sender).isEmpty(), "Built without asking");
                    helper.assertTrue(
                            sender.level.getBlockState(someones).is(Blocks.GOLD_BLOCK), "Gone");
                    sender.run("slop_poi cancel");
                    helper.assertTrue(Jobs.current() == null, "Not cancelled");
                    helper.assertTrue(
                            sender.level.getBlockState(someones).is(Blocks.GOLD_BLOCK), "Gone");
                    sender.run("slop_poi place slop_poi_test:watchtower 5");
                })
                .thenWaitUntil(() -> asking(helper))
                .thenExecute(() -> sender.run("slop_poi confirm"))
                .thenWaitUntil(() -> done(helper))
                .thenExecute(() -> {
                    helper.assertTrue(built(sender).size() == 1, "Not built");
                    helper.assertFalse(
                            sender.level.getBlockState(someones).is(Blocks.GOLD_BLOCK),
                            "The block is still there");
                    // And a place itself counts as built up.
                    sender.run("slop_poi place slop_poi_test:watchtower 6");
                })
                .thenWaitUntil(() -> asking(helper))
                .thenExecute(() -> sender.run("slop_poi cancel"))
                .thenSucceed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "slopPoiExplain", timeoutTicks = TIMEOUT)
    public void explainSaysWhyARoomIsThere(GameTestHelper helper) {
        Sender sender = new Sender(helper, 70_000);
        sender.run("slop_poi explain");
        helper.assertTrue(sender.told("You are in no place"), "Nowhere: " + sender.heard);
        sender.run("slop_poi explain slop_poi_test:castle 1");
        helper.assertTrue(
                sender.told("There is no place slop_poi_test:castle"), "Wrong: " + sender.heard);
        sender.run("slop_poi place slop_poi_test:watchtower 8");
        sender.heard.clear();
        helper.startSequence()
                .thenWaitUntil(() -> done(helper))
                .thenExecute(() -> {
                    SavedPlace place = built(sender).get(0);
                    var room = place.plan().rooms().get(0);
                    BlockPos inside =
                            place.origin()
                                    .offset(
                                            room.box().from().x(),
                                            room.box().from().y(),
                                            room.box().from().z());
                    sender.heard.clear();
                    sender.level
                            .getServer()
                            .getCommands()
                            .performPrefixedCommand(
                                    sender.stack(2).withPosition(Vec3.atBottomCenterOf(inside)),
                                    "slop_poi explain");
                    helper.assertTrue(
                            sender.told("with seed 8")
                                    && sender.told("Spot " + room.spot() + " is ")
                                    && sender.told("Why it is in the place"),
                            "In a room: " + sender.heard);
                    sender.heard.clear();
                    sender.run("slop_poi explain slop_poi_test:watchtower 8");
                })
                .thenWaitUntil(() -> {
                    letWorkHappen(helper);
                    helper.assertTrue(
                            sender.told("with seed 8 has a plan"), "Waiting: " + sender.heard);
                })
                .thenSucceed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "slopPoiCheck", timeoutTicks = TIMEOUT)
    public void checkRunsOffTheServerThreadAndNamesBrokenFiles(GameTestHelper helper) {
        Sender sender = new Sender(helper, 80_000);
        sender.run("slop_poi check 20");
        // An answer from the server thread itself would be here by now.
        helper.assertTrue(sender.heard.size() == 1, "Answered at once: " + sender.heard);
        sender.run("slop_poi check");
        helper.assertTrue(sender.told("A check is still running"), "Twice: " + sender.heard);
        helper.startSequence()
                .thenWaitUntil(() -> {
                    letWorkHappen(helper);
                    helper.assertTrue(sender.told("Tried 20 plans"), "Waiting");
                })
                .thenExecute(() -> {
                    helper.assertTrue(
                            sender.told("room/broken_syntax.json is left out"),
                            "No broken file: " + sender.heard);
                    sender.run("slop_poi check 0");
                    helper.assertTrue(sender.told("must not be less than 1"), "0 plans taken");
                })
                .thenSucceed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "slopPoiExplainWorld", timeoutTicks = TIMEOUT)
    public void explainKnowsThePlacesTheWorldGenerated(GameTestHelper helper) {
        Sender sender = new Sender(helper, 90_000);
        ServerLevel nether = sender.level.getServer().getLevel(Level.NETHER);
        var structure =
                nether.registryAccess()
                        .registryOrThrow(Registries.STRUCTURE)
                        .getHolderOrThrow(
                                ResourceKey.create(
                                        Registries.STRUCTURE,
                                        ResourceLocation.fromNamespaceAndPath(
                                                "slop_poi", "below_ceiling")));
        var found =
                nether.getChunkSource()
                        .getGenerator()
                        .findNearestMapStructure(
                                nether,
                                HolderSet.direct(structure),
                                new BlockPos(-6000, 64, -6000),
                                100,
                                false);
        helper.assertTrue(found != null, "No place was found");
        ChunkPos chunk = new ChunkPos(found.getFirst());
        var start = nether.getChunk(chunk.x, chunk.z).getStartForStructure(structure.value());
        SavedPlace place = ((PlanPiece) start.getPieces().get(0)).saved();
        var room = place.plan().rooms().get(0);
        BlockPos inside =
                place.origin()
                        .offset(
                                room.box().from().x(),
                                room.box().from().y(),
                                room.box().from().z());
        // The chunk of the room has to know of the start.
        nether.getChunk(inside);
        sender.level
                .getServer()
                .getCommands()
                .performPrefixedCommand(
                        sender.stack(2)
                                .withLevel(nether)
                                .withPosition(Vec3.atBottomCenterOf(inside)),
                        "slop_poi explain");
        helper.assertTrue(
                sender.told("A place of slop_poi_test:nether_hall")
                        && sender.told("Spot " + room.spot() + " is "),
                "In a generated room: " + sender.heard);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "slopPoiNatural")
    public void naturalGroundIsNotTakenForBuiltUp(GameTestHelper helper) {
        for (Block natural :
                List.of(
                        Blocks.GRASS_BLOCK,
                        Blocks.STONE,
                        Blocks.DEEPSLATE,
                        Blocks.SHORT_GRASS,
                        Blocks.OAK_LOG,
                        Blocks.OAK_LEAVES,
                        Blocks.WATER,
                        Blocks.NETHERRACK,
                        Blocks.END_STONE,
                        Blocks.IRON_ORE,
                        Blocks.SNOW,
                        Blocks.BEDROCK)) {
            helper.assertFalse(BuiltUp.is(natural.defaultBlockState()), natural + " counts");
        }
        for (var built :
                List.of(
                        Blocks.OAK_PLANKS.defaultBlockState(),
                        Blocks.COBBLESTONE.defaultBlockState(),
                        Blocks.STONE_BRICKS.defaultBlockState(),
                        Blocks.TORCH.defaultBlockState(),
                        Blocks.CHEST.defaultBlockState(),
                        Blocks.OAK_LEAVES
                                .defaultBlockState()
                                .setValue(LeavesBlock.PERSISTENT, true))) {
            helper.assertTrue(BuiltUp.is(built), built + " doesn't count");
        }
        helper.succeed();
    }

    @SuppressWarnings("removal") // the only way to have a player who can leave
    @GameTest(template = EMPTY_STRUCTURE, batch = "slopPoiLeaves", timeoutTicks = TIMEOUT)
    public void placingStopsWhenThePlayerLeaves(GameTestHelper helper) {
        Sender sender = new Sender(helper, 100_000);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        sender.level
                .getServer()
                .getCommands()
                .performPrefixedCommand(
                        sender.stack(2).withEntity(player),
                        "slop_poi grid slop_poi_test:watchtower");
        helper.assertTrue(Jobs.current() != null, "No job: " + sender.heard);
        int[] built = {0};
        helper.startSequence()
                .thenWaitUntil(() -> {
                    letWorkHappen(helper);
                    helper.assertTrue(!built(sender).isEmpty(), "Nothing built yet");
                })
                .thenExecute(() -> {
                    built[0] = built(sender).size();
                    helper.assertTrue(built[0] < 25, "Done already");
                    player.connection.onDisconnect(
                            new DisconnectionDetails(Component.literal("gone")));
                })
                .thenIdle(20)
                .thenExecute(() -> {
                    helper.assertTrue(Jobs.current() == null, "Still building");
                    helper.assertTrue(built(sender).size() == built[0], "Went on");
                })
                .thenSucceed();
    }

    private static void asking(GameTestHelper helper) {
        letWorkHappen(helper);
        BuildJob job = Jobs.current();
        helper.assertTrue(job != null && job.state() == BuildJob.State.ASKING, "No question yet");
    }
}
