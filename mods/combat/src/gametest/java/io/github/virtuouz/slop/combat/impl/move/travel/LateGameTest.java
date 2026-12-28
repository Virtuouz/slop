package io.github.virtuouz.slop.combat.impl.move.travel;

import io.github.virtuouz.slop.core.api.combat.MoveDriver;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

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
        return new Line(
                helper,
                BEFORE_IT,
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
        if (!lines.stream().allMatch(line -> line.sees(helper.absoluteVec(HUSK)))) {
            helper.runAfterDelay(1, () -> chop(helper, lines, begun));
            return;
        }
        Chopper chopper = new Chopper(helper);
        lines.forEach(line -> line.watched = chopper.mob.getId());
        helper.runAfterDelay(
                2,
                () -> {
                    helper.assertTrue(
                            MoveDriver.start(chopper.mob, CHOP, 1, chopper), "It doesn't begin");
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
                                helper.assertTrue(
                                        chopper.hits.isEmpty(), "Hit at " + chopper.hits);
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
