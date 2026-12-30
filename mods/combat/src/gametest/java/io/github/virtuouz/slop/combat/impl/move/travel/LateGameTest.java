package io.github.virtuouz.slop.combat.impl.move.travel;

import io.github.virtuouz.slop.core.api.combat.MoveDriver;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.scores.Team;

/** A creature's blow counts for each player as they saw it, however slow their line. */
public final class LateGameTest implements FabricGameTest {
    private static final Vec3 HUSK = new Vec3(3.5, 2, 1);
    private static final Vec3 BEFORE_IT = new Vec3(3.5, 2, 2.2);
    private static final ResourceLocation CHOP =
            ResourceLocation.fromNamespaceAndPath("slop_combat_test", "chop");

    /** Never acts. */
    private static final int STANDS = 1000;

    /** A husk that chops once, straight ahead. */
    private static final class Chopper implements MoveDriver.Doer {
        final Mob mob;
        final Map<Integer, List<Integer>> hits = new HashMap<>();
        boolean over;
        Consumer<Entity> onStrike = victim -> {};

        Chopper(GameTestHelper helper) {
            mob = helper.spawnWithNoFreeWill(EntityType.HUSK, HUSK);
            mob.setNoAi(true);
            mob.setLeftHanded(false);
            mob.setYRot(0);
            mob.setOnGround(true);
        }

        @Override
        public boolean mayHit(Entity target) {
            return true;
        }

        @Override
        public boolean strike(MoveDriver.Strike strike) {
            onStrike.accept(strike.victim());
            hits.computeIfAbsent(strike.victim().getId(), id -> new ArrayList<>())
                    .add(mob.getServer().getTickCount());
            return true;
        }

        @Override
        public void over(boolean finished) {
            over = finished;
        }
    }

    /** Steps aside so many ticks after the chop begins on their own screen. */
    private static Line player(GameTestHelper helper, int delay, int acts) {
        return player(helper, BEFORE_IT, delay, acts);
    }

    private static Line player(GameTestHelper helper, Vec3 at, int delay, int acts) {
        return new Line(
                helper,
                at,
                delay,
                false,
                (line, tick) -> {
                    boolean goes = line.heard >= 0 && line.now() - line.heard >= acts;
                    line.keys = goes ? new Vec3(0.98, 0, 0) : Vec3.ZERO;
                });
    }

    private static void floor(GameTestHelper helper) {
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
            }
        }
    }

    /** Chops as soon as all of them can see it. */
    private static void chop(
            GameTestHelper helper, List<Line> lines, BiConsumer<Chopper, Integer> begun) {
        begin(helper, CHOP, lines, begun);
    }

    private static void begin(
            GameTestHelper helper,
            ResourceLocation move,
            List<Line> lines,
            BiConsumer<Chopper, Integer> begun) {
        if (!lines.stream().allMatch(line -> line.sees(helper.absoluteVec(HUSK)))) {
            helper.runAfterDelay(1, () -> begin(helper, move, lines, begun));
            return;
        }
        Chopper chopper = new Chopper(helper);
        lines.forEach(line -> line.watched = chopper.mob.getId());
        helper.runAfterDelay(
                2,
                () -> {
                    helper.assertTrue(
                            MoveDriver.start(chopper.mob, move, 1, chopper), "It doesn't begin");
                    begun.accept(chopper, helper.getLevel().getServer().getTickCount());
                });
    }

    /**
     * Players side by side with lines of 0, 100 and 200 ms, who step aside at every possible
     * moment. Who acts at the same moment of the picture has the same luck, to the tick.
     */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
    public void whatCountsIsWhatTheySaw(GameTestHelper helper) {
        floor(helper);
        record Case(int acts, Line line) {}
        List<Case> cases = new ArrayList<>();
        for (int delay : new int[] {0, 2, 4}) {
            for (int acts = 5; acts <= 14; acts++) {
                cases.add(new Case(acts, player(helper, delay, acts)));
            }
            cases.add(new Case(STANDS, player(helper, delay, STANDS)));
        }
        List<Line> lines = cases.stream().map(Case::line).toList();
        chop(
                helper,
                lines,
                (chopper, start) ->
                        helper.runAfterDelay(
                                25,
                                () -> {
                                    Map<Integer, List<Object>> seen = new TreeMap<>();
                                    for (Case one : cases) {
                                        int delay = one.line.player.connection.latency() / 50;
                                        List<Integer> hits =
                                                chopper
                                                        .hits
                                                        .getOrDefault(
                                                                one.line.player.getId(), List.of())
                                                        .stream()
                                                        .map(tick -> tick - start - delay)
                                                        .toList();
                                        seen.computeIfAbsent(one.acts, acts -> new ArrayList<>())
                                                .add(hits);
                                    }
                                    lines.forEach(Line::close);
                                    chopper.mob.discard();
                                    seen.forEach((acts, hits) ->
                                            helper.assertTrue(
                                                    hits.stream().distinct().count() == 1,
                                                    "Who acts after "
                                                            + acts
                                                            + " ticks is hit at "
                                                            + hits));
                                    helper.assertTrue(
                                            seen.get(5).getFirst().equals(List.of()),
                                            "Nobody gets away: " + seen);
                                    helper.assertTrue(
                                            seen.get(STANDS).getFirst() instanceof List<?> hits
                                                    && hits.size() == 1,
                                            "Who stands still is hit once: " + seen);
                                    helper.assertTrue(
                                            !seen.get(14).getFirst().equals(List.of()),
                                            "Too late: " + seen);
                                    helper.succeed();
                                }));
    }

    /**
     * The same with a move of Aveline's, for one of its blows. Everybody stands in the same place
     * so far before her, and walks off sideways, from well before the blow until it is over.
     */
    private static void sameLuck(
            GameTestHelper helper, String name, double blocks, int first, int last, int over) {
        floor(helper);
        // For throws that go beyond it.
        List<BlockPos> beyond =
                BlockPos.betweenClosedStream(0, 1, 8, 7, 1, (int) blocks + 6)
                        .map(BlockPos::immutable)
                        .filter(pos -> blocks > 6)
                        .toList();
        beyond.forEach(pos -> helper.setBlock(pos, Blocks.STONE));
        if (!beyond.isEmpty()) {
            // The invisible wall round each test would shield them.
            BlockPos.betweenClosed(0, 2, 8, 7, 7, 8)
                    .forEach(pos -> helper.setBlock(pos, Blocks.AIR));
        }
        record Case(int acts, int delay, Line line) {}
        List<Case> cases = new ArrayList<>();
        for (int delay : new int[] {0, 2, 4}) {
            for (int acts = first; acts <= last; acts += 2) {
                Line line = player(helper, HUSK.add(0, 0, blocks), delay, acts);
                cases.add(new Case(acts, delay, line));
            }
        }
        List<Line> lines = cases.stream().map(Case::line).toList();
        // So many in one place would shove each other away before a late blow. They all have one
        // name, so these
        // tests run one after the other.
        Scoreboard board = helper.getLevel().getScoreboard();
        PlayerTeam team = board.addPlayerTeam("late_" + name);
        team.setCollisionRule(Team.CollisionRule.NEVER);
        lines.forEach(line -> board.addPlayerToTeam(line.player.getScoreboardName(), team));
        begin(
                helper,
                ResourceLocation.fromNamespaceAndPath("slop_bosses", "aveline/" + name),
                lines,
                (chopper, start) ->
                        helper.runAfterDelay(
                                over + 8,
                                () -> {
                                    Map<Integer, List<List<Integer>>> seen = new TreeMap<>();
                                    for (Case one : cases) {
                                        List<Integer> hits =
                                                chopper
                                                        .hits
                                                        .getOrDefault(
                                                                one.line.player.getId(), List.of())
                                                        .stream()
                                                        .map(tick -> tick - start - one.delay)
                                                        .toList();
                                        seen.computeIfAbsent(one.acts, acts -> new ArrayList<>())
                                                .add(hits);
                                    }
                                    lines.forEach(Line::close);
                                    board.removePlayerTeam(team);
                                    chopper.mob.discard();
                                    beyond.forEach(pos -> helper.setBlock(pos, Blocks.AIR));
                                    helper.assertTrue(
                                            seen.values().stream()
                                                    .allMatch(hits ->
                                                            hits.stream().distinct().count() == 1),
                                            name + " treats slow lines otherwise: " + seen);
                                    helper.assertTrue(
                                            seen.values().stream().distinct().count() > 1,
                                            name + " leaves no choice: " + seen);
                                    helper.succeed();
                                }));
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600, batch = "guard_first")
    public void guardCatchesTheDelayedFirstCut(GameTestHelper helper) {
        floor(helper);
        Vec3 at = HUSK.add(0, 0, 4.5);
        Line quick = player(helper, at, 0, STANDS);
        Line slow = player(helper, at, 3, STANDS);
        var defender = slow.player;
        defender.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
        Scoreboard board = helper.getLevel().getScoreboard();
        PlayerTeam team = board.addPlayerTeam("guard_first");
        team.setCollisionRule(Team.CollisionRule.NEVER);
        board.addPlayerToTeam(quick.player.getScoreboardName(), team);
        board.addPlayerToTeam(defender.getScoreboardName(), team);
        // Let spawn protection expire. Raise between contact and the delayed judgment.
        helper.runAfterDelay(
                65,
                () ->
                        begin(
                                helper,
                                ResourceLocation.parse("slop_bosses:aveline/first"),
                                List.of(quick, slow),
                                (chopper, start) -> {
                                    chopper.onStrike =
                                            victim -> {
                                                if (victim == quick.player) {
                                                    helper.runAfterDelay(
                                                            1,
                                                            () ->
                                                                    helper.assertTrue(
                                                                            io.github.virtuouz.slop
                                                                                    .combat.impl
                                                                                    .Blocks.raise(
                                                                                    defender, 1),
                                                                            "guard refused"));
                                                }
                                                if (victim == defender || victim == quick.player) {
                                                    victim.setYHeadRot(180);
                                                    victim.hurt(
                                                            chopper.mob
                                                                    .damageSources()
                                                                    .mobAttack(chopper.mob),
                                                            6);
                                                }
                                            };
                                    helper.runAfterDelay(
                                            28,
                                            () -> {
                                                var hits = chopper.hits;
                                                helper.assertTrue(
                                                        hits.containsKey(defender.getId())
                                                                && hits.containsKey(
                                                                        quick.player.getId())
                                                                && hits.get(defender.getId())
                                                                                        .getFirst()
                                                                                - hits.get(
                                                                                                quick
                                                                                                        .player
                                                                                                        .getId())
                                                                                        .getFirst()
                                                                        == 3,
                                                        "expected 150 ms delay " + hits);
                                                helper.assertTrue(
                                                        quick.player.getHealth()
                                                                        < quick.player
                                                                                .getMaxHealth()
                                                                && defender.getHealth()
                                                                        == defender.getMaxHealth(),
                                                        "guard missed delayed hit");
                                                quick.close();
                                                slow.close();
                                                board.removePlayerTeam(team);
                                                helper.succeed();
                                            });
                                }));
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600, batch = "late_first")
    public void herFirstCut(GameTestHelper helper) {
        sameLuck(helper, "first", 4.5, 2, 16, 19);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600, batch = "late_split")
    public void herScytheTornFree(GameTestHelper helper) {
        sameLuck(helper, "split", 4.8, 50, 72, 75);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600, batch = "late_phrase")
    public void theCutInHerPhrase(GameTestHelper helper) {
        sameLuck(helper, "phrase", 4, 34, 52, 76);
    }

    /** The scythe on its own: both rounds of the ring, and both shears. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600, batch = "late_ring")
    public void theRingRoundHer(GameTestHelper helper) {
        sameLuck(helper, "ring", 5.2, 14, 42, 47);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600, batch = "late_shears")
    public void herShears(GameTestHelper helper) {
        sameLuck(helper, "shears", 11.4, 14, 40, 46);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600, batch = "late_raked")
    public void herRakeAndItsFurrows(GameTestHelper helper) {
        sameLuck(helper, "raked", 4.9, 4, 28, 40);
    }

    /** With a line of a whole second it still comes after 4 ticks. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
    public void nobodyIsWaitedForLonger(GameTestHelper helper) {
        floor(helper);
        Line quick = player(helper, 0, STANDS);
        Line slow = player(helper, 4, STANDS);
        Line.latency(slow.player, 1000);
        chop(
                helper,
                List.of(quick, slow),
                (chopper, start) ->
                        helper.runAfterDelay(
                                25,
                                () -> {
                                    List<Integer> first = chopper.hits.get(quick.player.getId());
                                    List<Integer> last = chopper.hits.get(slow.player.getId());
                                    quick.close();
                                    slow.close();
                                    helper.assertTrue(
                                            first != null
                                                    && last != null
                                                    && last.getFirst() - first.getFirst() == 4,
                                            "Hit at " + first + " and " + last);
                                    helper.succeed();
                                }));
    }

    private interface Event {
        void happens(Chopper chopper, Line line);
    }

    /** Something happens after the blow and the end of the move, but before it counts. */
    private static void dropped(GameTestHelper helper, Event event) {
        floor(helper);
        Line line = player(helper, 4, STANDS);
        chop(
                helper,
                List.of(line),
                (chopper, start) -> {
                    helper.runAfterDelay(
                            16,
                            () -> {
                                helper.assertTrue(chopper.over, "The move still runs");
                                helper.assertTrue(chopper.hits.isEmpty(), "Hit at " + chopper.hits);
                                event.happens(chopper, line);
                            });
                    helper.runAfterDelay(
                            25,
                            () -> {
                                line.close();
                                helper.assertTrue(
                                        chopper.hits.isEmpty(), "Still hit at " + chopper.hits);
                                helper.succeed();
                            });
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
    public void notIfItIsStopped(GameTestHelper helper) {
        dropped(helper, (chopper, line) -> MoveDriver.stop(chopper.mob));
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
    public void notIfItDies(GameTestHelper helper) {
        dropped(helper, (chopper, line) -> chopper.mob.kill());
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
    public void notIfItUnloads(GameTestHelper helper) {
        dropped(
                helper,
                (chopper, line) -> chopper.mob.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK));
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
    public void notIfThePlayerDies(GameTestHelper helper) {
        dropped(helper, (chopper, line) -> line.player.setHealth(0));
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
    public void notIfThePlayerLeaves(GameTestHelper helper) {
        dropped(helper, (chopper, line) -> line.player.server.getPlayerList().remove(line.player));
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
    public void notInAnotherDimension(GameTestHelper helper) {
        dropped(
                helper,
                (chopper, line) -> {
                    Vec3 at = line.player.position();
                    var nether = line.player.server.getLevel(Level.NETHER);
                    line.player.teleportTo(nether, at.x, 100, at.z, 0, 0);
                });
    }
}
