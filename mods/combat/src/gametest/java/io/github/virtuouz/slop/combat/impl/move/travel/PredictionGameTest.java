package io.github.virtuouz.slop.combat.impl.move.travel;

import io.github.virtuouz.slop.combat.SlopCombat;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.engine.Engine;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A step in a player's own game and on the server, over lines of 0, 100 and 200 milliseconds, also
 * uneven ones. The log has the numbers of every one.
 */
public final class PredictionGameTest implements FabricGameTest {
    private static final Vec3 START = new Vec3(3.5, 2, 1);
    private static final Vec3 STILL = Vec3.ZERO;
    private static final Vec3 AHEAD = new Vec3(0, 0, 1);
    private static final int LASTS = 70;

    /** One line to try, and what must come of it. */
    private record Trial(int delay, boolean uneven) {
        @Override
        public String toString() {
            return delay * 50 + " ms" + (uneven ? " uneven" : "");
        }
    }

    private static final List<Trial> TRIALS =
            List.of(
                    new Trial(0, false),
                    new Trial(2, false),
                    new Trial(4, false),
                    new Trial(0, true),
                    new Trial(2, true),
                    new Trial(4, true));

    private static void floor(GameTestHelper helper, Block block) {
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                helper.setBlock(new BlockPos(x, 1, z), block);
            }
        }
    }

    /** One trial after another, as players would stand in each other's way. */
    private static void each(
            GameTestHelper helper,
            String name,
            Function<Trial, Line> begin,
            BiConsumer<Trial, Line> check) {
        for (int i = 0; i < TRIALS.size(); i++) {
            Trial trial = TRIALS.get(i);
            List<Line> line = new ArrayList<>();
            helper.runAfterDelay(1 + i * (LASTS + 2), () -> line.add(begin.apply(trial)));
            helper.runAfterDelay(
                    1 + i * (LASTS + 2) + LASTS,
                    () -> {
                        Line done = line.getFirst();
                        done.close();
                        String told =
                                String.format(
                                        Locale.ROOT,
                                        "%s, %s: greatest correction %.3f, %d of them, at most"
                                                + " %.3f in a tick, %.3f apart at the end, %d put"
                                                + " back",
                                        name,
                                        trial,
                                        done.greatest,
                                        done.corrections,
                                        done.quickest,
                                        done.apart(),
                                        done.teleports);
                        SlopCombat.LOGGER.info("STEP {}", told);
                        if (done.apart() >= 0.12) {
                            SlopCombat.LOGGER.info(
                                    "STEP way {} real {} runs {}", done.way, done.real, done.runs);
                        }
                        helper.assertTrue(done.teleports == 0, told);
                        helper.assertTrue(done.quickest <= Prediction.MOST + 1.0E-6, told);
                        helper.assertTrue(done.apart() < 0.12, told);
                        check.accept(trial, done);
                    });
        }
        helper.runAfterDelay(2 + TRIALS.size() * (LASTS + 2), helper::succeed);
    }

    private static Vec3 went(GameTestHelper helper, Line line) {
        return line.player.position().subtract(helper.absoluteVec(START));
    }

    private static void calm(GameTestHelper helper, Trial trial, Line line) {
        helper.assertTrue(
                line.corrections == 0,
                trial + ": " + line.corrections + " corrections, up to " + line.greatest);
    }

    private static void near(GameTestHelper helper, double is, double should, String what) {
        helper.assertTrue(Math.abs(is - should) < 0.02, what + " " + is + ", not " + should);
    }

    private static void walk(GameTestHelper helper, String name, Vec3 keys, Consumer<Vec3> check) {
        each(
                helper,
                name,
                trial ->
                        new Line(
                                helper,
                                START,
                                trial.delay,
                                trial.uneven,
                                Line.phrase(tick -> tick > 45 ? STILL : keys)),
                (trial, line) -> {
                    calm(helper, trial, line);
                    // A click that an uneven line brings too early or too late doesn't count, and
                    // the phrase is shorter then. Both sides still have to agree.
                    if (!trial.uneven) {
                        check.accept(went(helper, line));
                    }
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
    public void aPhraseGoesExactlyAsFarAsItsStepsSay(GameTestHelper helper) {
        floor(helper, Blocks.STONE);
        walk(
                helper,
                "flat",
                STILL,
                went -> {
                    near(helper, went.z, 3.5, "Ahead");
                    near(helper, went.x, 0.3, "To the left");
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
    public void iceDoesNotCarryItFurther(GameTestHelper helper) {
        floor(helper, Blocks.BLUE_ICE);
        walk(helper, "ice", STILL, went -> near(helper, went.z, 3.5, "Ahead"));
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
    public void soulSandDoesNotShortenIt(GameTestHelper helper) {
        floor(helper, Blocks.SOUL_SAND);
        walk(helper, "soul sand", STILL, went -> near(helper, went.z, 3.5, "Ahead"));
    }

    /** The keys add only what is walked before, between and after the steps. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
    public void walkingOnBetweenStepsIsNoSlip(GameTestHelper helper) {
        for (int z = 0; z < 16; z++) {
            for (int x = 2; x < 6; x++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
            }
        }
        walk(
                helper,
                "holding forward",
                AHEAD,
                went -> helper.assertTrue(went.z > 4.5, "It went " + went));
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
    public void waterMakesItSluggish(GameTestHelper helper) {
        floor(helper, Blocks.STONE);
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                boolean rim = x == 0 || z == 0 || x == 7 || z == 7;
                helper.setBlock(new BlockPos(x, 2, z), rim ? Blocks.STONE : Blocks.WATER);
            }
        }
        // The water itself carries nobody, as all of it is still.
        walk(helper, "water", STILL, went -> near(helper, went.z, 3.5 * 0.6, "Ahead"));
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
    public void itClimbsStairsAndSlabs(GameTestHelper helper) {
        floor(helper, Blocks.STONE);
        for (int x = 0; x < 8; x++) {
            helper.setBlock(new BlockPos(x, 2, 2), Blocks.STONE_SLAB);
            helper.setBlock(
                    new BlockPos(x, 2, 3),
                    Blocks.STONE_STAIRS
                            .defaultBlockState()
                            .setValue(StairBlock.FACING, Direction.SOUTH));
            helper.setBlock(new BlockPos(x, 2, 4), Blocks.STONE);
            helper.setBlock(new BlockPos(x, 2, 5), Blocks.STONE);
        }
        walk(
                helper,
                "stairs up",
                STILL,
                went -> {
                    near(helper, went.z, 3.5, "Ahead");
                    near(helper, went.y, 1, "Up");
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
    public void itGoesDownStairs(GameTestHelper helper) {
        floor(helper, Blocks.STONE);
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 2; z++) {
                helper.setBlock(new BlockPos(x, 2, z), Blocks.STONE);
            }
            helper.setBlock(
                    new BlockPos(x, 2, 2),
                    Blocks.STONE_STAIRS
                            .defaultBlockState()
                            .setValue(StairBlock.FACING, Direction.NORTH));
        }
        each(
                helper,
                "stairs down",
                trial ->
                        new Line(
                                helper,
                                START.add(0, 1, 0),
                                trial.delay,
                                trial.uneven,
                                Line.phrase(tick -> STILL)),
                (trial, line) -> {
                    calm(helper, trial, line);
                    if (!trial.uneven) {
                        near(helper, went(helper, line).z, 3.5, "Ahead");
                        near(helper, went(helper, line).y, 0, "Down");
                    }
                });
    }

    /** One block wide and four long, high above the ground. */
    private static void edge(GameTestHelper helper, boolean sneaks) {
        for (int z = 0; z < 4; z++) {
            helper.setBlock(new BlockPos(3, 5, z), Blocks.STONE);
        }
        each(
                helper,
                sneaks ? "sneaking to an edge" : "edge",
                trial -> {
                    Line line =
                            new Line(
                                    helper,
                                    START.add(0, 4, 0),
                                    trial.delay,
                                    trial.uneven,
                                    Line.phrase(tick -> STILL));
                    line.twin.setShiftKeyDown(sneaks);
                    line.player.setShiftKeyDown(sneaks);
                    return line;
                },
                (trial, line) -> {
                    calm(helper, trial, line);
                    Vec3 went = went(helper, line);
                    near(helper, went.y, 4, "Up");
                    helper.assertTrue(trial.uneven || went.z > 3.1, "It went " + went);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
    public void itStopsWhereTheGroundEnds(GameTestHelper helper) {
        edge(helper, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
    public void sneakingItStopsThereToo(GameTestHelper helper) {
        edge(helper, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
    public void itStopsAtAWall(GameTestHelper helper) {
        floor(helper, Blocks.STONE);
        for (int x = 0; x < 8; x++) {
            helper.setBlock(new BlockPos(x, 2, 3), Blocks.STONE);
            helper.setBlock(new BlockPos(x, 3, 3), Blocks.STONE);
        }
        walk(helper, "wall", STILL, went -> near(helper, went.z, 1.7, "Ahead"));
    }

    /** On a ladder a player holds on, and no step has them. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
    public void nothingCarriesWhoIsOnALadder(GameTestHelper helper) {
        floor(helper, Blocks.STONE);
        for (int y = 2; y < 6; y++) {
            helper.setBlock(new BlockPos(3, y, 0), Blocks.STONE);
            helper.setBlock(
                    new BlockPos(3, y, 1),
                    Blocks.LADDER
                            .defaultBlockState()
                            .setValue(LadderBlock.FACING, Direction.SOUTH));
        }
        walk(helper, "ladder", STILL, went -> near(helper, went.horizontalDistance(), 0, "Aside"));
    }

    private static Mob husk(GameTestHelper helper, Vec3 at) {
        Mob husk = helper.spawnWithNoFreeWill(EntityType.HUSK, at);
        husk.setNoAi(true);
        husk.setSilent(true);
        return husk;
    }

    /** The room between two bodies seen from above, below 0 if one stands in the other. */
    private static double between(AABB a, AABB b) {
        double x = Math.max(a.minX - b.maxX, b.minX - a.maxX);
        double z = Math.max(a.minZ - b.maxZ, b.minZ - a.maxZ);
        return Math.max(x, z);
    }

    private static void toward(
            GameTestHelper helper, String name, Vec3 at, Vec3 walks, double most, double close) {
        floor(helper, Blocks.STONE);
        each(
                helper,
                name,
                trial -> {
                    Mob husk = husk(helper, at);
                    Line line =
                            new Line(
                                    helper,
                                    START,
                                    trial.delay,
                                    trial.uneven,
                                    Line.phrase(tick -> STILL));
                    line.others = List.of(husk);
                    int[] tick = {0};
                    line.world =
                            () -> {
                                // As long as nobody is right before it.
                                if (tick[0]++ < 40
                                        && between(
                                                        husk.getBoundingBox().move(walks),
                                                        line.player.getBoundingBox())
                                                > 0.1) {
                                    husk.move(MoverType.SELF, walks);
                                }
                            };
                    return line;
                },
                (trial, line) -> {
                    AABB husk = line.others.getFirst().getBoundingBox();
                    line.others.getFirst().discard();
                    double here = between(line.player.getBoundingBox(), husk);
                    double there = between(line.twin.getBoundingBox(), husk);
                    String told =
                            String.format(
                                    Locale.ROOT,
                                    "%s, %s: %.3f from the enemy, %.3f in their own game",
                                    name,
                                    trial,
                                    here,
                                    there);
                    SlopCombat.LOGGER.info("STEP {}", told);
                    helper.assertTrue(here > close && there > close, told);
                    helper.assertTrue(line.greatest <= most, told + ", " + line.greatest);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
    public void itStopsBeforeAnEnemy(GameTestHelper helper) {
        toward(helper, "enemy", new Vec3(3.5, 2, 3.5), STILL, 0, 0.09);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
    public void itStopsBeforeAnEnemyWhoComes(GameTestHelper helper) {
        toward(helper, "enemy who comes", new Vec3(3.5, 2, 6.5), new Vec3(0, 0, -0.12), 0.8, 0.0);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
    public void itStopsBeforeAnEnemyWhoCrosses(GameTestHelper helper) {
        toward(helper, "enemy who crosses", new Vec3(0.6, 2, 3.4), new Vec3(0.12, 0, 0), 0.8, 0.0);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
    public void itFollowsAnEnemyWhoLeaves(GameTestHelper helper) {
        toward(helper, "enemy who leaves", new Vec3(3.5, 2, 3), new Vec3(0, 0, 0.12), 0.8, 0.0);
    }

    /** From the middle of a body to somebody's edge, seen from above. */
    private static double away(Vec3 at, AABB other) {
        double x = Math.max(0, Math.max(other.minX - at.x, at.x - other.maxX));
        double z = Math.max(0, Math.max(other.minZ - at.z, at.z - other.maxZ));
        return Math.hypot(x, z);
    }

    /** Three cuts that each want to end 1 block from whoever stands ahead. */
    private static void keeps(
            GameTestHelper helper,
            String name,
            EntityType<? extends Mob> type,
            Vec3 at,
            double walks,
            double went) {
        floor(helper, Blocks.STONE);
        Map<Trial, double[]> nearest = new LinkedHashMap<>();
        each(
                helper,
                name,
                trial -> {
                    Mob enemy = helper.spawnWithNoFreeWill(type, at);
                    enemy.setNoAi(true);
                    enemy.setSilent(true);
                    Line line =
                            new Line(
                                    helper,
                                    START,
                                    trial.delay,
                                    trial.uneven,
                                    Line.phrase(tick -> STILL));
                    line.move = ResourceLocation.parse("slop_combat_test:keeps");
                    line.others = List.of(enemy);
                    double[] found = {10, 10, 0, 0};
                    nearest.put(trial, found);
                    Vec3[] last = {line.player.position(), line.twin.position()};
                    line.world =
                            () -> {
                                Vec3 here = line.player.position();
                                Vec3 there = line.twin.position();
                                // After the step the server goes by their word again.
                                Run run = Engine.of(line.player).orElse(null);
                                boolean steps =
                                        run != null
                                                && Stride.carries(run, line.server())
                                                && Stride.carries(run, line.server() - 1);
                                // Only a tick that brings it nearer has to keep the distance.
                                if (steps && here.z > last[0].z + 1.0E-4) {
                                    found[0] =
                                            Math.min(found[0], away(here, enemy.getBoundingBox()));
                                }
                                if (there.z > last[1].z + 1.0E-4) {
                                    for (AABB box : line.seenNow()) {
                                        found[1] = Math.min(found[1], away(there, box));
                                    }
                                }
                                if (steps) {
                                    found[2] = Math.max(found[2], last[0].z - here.z);
                                }
                                found[3] = Math.max(found[3], last[1].z - there.z);
                                last[0] = here;
                                last[1] = there;
                                if (away(here, enemy.getBoundingBox()) > 0.5) {
                                    enemy.setPos(enemy.position().add(0, 0, -walks));
                                }
                            };
                    return line;
                },
                (trial, line) -> {
                    line.others.getFirst().discard();
                    double[] found = nearest.get(trial);
                    boolean beside = at.x != START.x;
                    double way = went(helper, line).z;
                    String told =
                            String.format(
                                    Locale.ROOT,
                                    "%s, %s: it went %.3f, and stepped up to %.3f from them, %.3f"
                                            + " in their own game, and back by %.3f and %.3f."
                                            + " %d corrections, up to %.3f",
                                    name,
                                    trial,
                                    way,
                                    found[0],
                                    found[1],
                                    found[2],
                                    found[3],
                                    line.corrections,
                                    line.greatest);
                    SlopCombat.LOGGER.info("STEP {}", told);
                    // They walk on in the same tick.
                    double least = beside ? 0.4 : 1 - walks - 0.001;
                    helper.assertTrue(found[0] >= least && found[1] >= least, told);
                    helper.assertTrue(found[2] < 1.0E-4, told);
                    // Who comes is seen late, so their game may have to come back a little.
                    helper.assertTrue(
                            walks > 0 || line.corrections == 0 && found[3] < 1.0E-4, told);
                    if (went >= 0 && !trial.uneven) {
                        near(helper, way, went, "Ahead");
                    }
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
    public void threeCutsLeaveTheBladeRoom(GameTestHelper helper) {
        keeps(helper, "room", EntityType.HUSK, new Vec3(3.5, 2, 4.5), 0, 2.2);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
    public void beforeSomebodyWideItEndsSooner(GameTestHelper helper) {
        keeps(helper, "room, wide", EntityType.RAVAGER, new Vec3(3.5, 2, 4.5), 0, 1.525);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
    public void nobodyIsPushedBackForTheRoom(GameTestHelper helper) {
        keeps(helper, "room, near", EntityType.HUSK, new Vec3(3.5, 2, 2), 0, 0);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
    public void thereIsRoomForWhoComesToo(GameTestHelper helper) {
        keeps(helper, "room, comes", EntityType.HUSK, new Vec3(3.5, 2, 6.5), 0.12, -1);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
    public void whoStandsBesideTheWayShortensNothing(GameTestHelper helper) {
        keeps(helper, "room, beside", EntityType.HUSK, new Vec3(4.5, 2, 3), 0, 3.5);
    }

    private static final int FIGHTS = 12;

    /** So long an enemy walks about, and so long they stand still after it. */
    private static final int WALKS = 50;

    private static final int SETTLES = 40;

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 9000)
    public void aCrowdedFightIsMendedSoftly(GameTestHelper helper) {
        fights(helper, 1000);
    }

    // In these, on an uneven line, a place was refused and the player stood there for good.
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 9000)
    public void whoStandsWhereTheyCannotIsToldSo(GameTestHelper helper) {
        fights(helper, 12700);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 9000)
    public void theyAreToldAfterAHitchToo(GameTestHelper helper) {
        fights(helper, 11800);
    }

    /**
     * Phrases against somebody who walks about before the player, at a zombie's pace and faster:
     * their own game sees them late, so it can't always stop at the same place as the server. Once
     * the enemy stands still, both have to agree.
     */
    private static void fights(GameTestHelper helper, int seed) {
        floor(helper, Blocks.STONE);
        Map<Trial, List<Double>> greatest = new LinkedHashMap<>();
        Map<Trial, double[]> worst = new LinkedHashMap<>();
        int start = 1;
        for (Trial trial : TRIALS) {
            greatest.put(trial, new ArrayList<>());
            worst.put(trial, new double[] {0, 10, 10, 0, 0, 10, 0});
            for (int i = 0; i < FIGHTS; i++) {
                Random random = new Random(seed + i);
                Random stalls = trial.uneven ? new Random(77 * i + trial.delay) : null;
                List<Line> lines = new ArrayList<>();
                helper.runAfterDelay(start, () -> lines.add(fight(helper, trial, random, stalls)));
                start += WALKS + SETTLES;
                helper.runAfterDelay(
                        start - 1, () -> judge(lines, greatest.get(trial), worst.get(trial)));
            }
        }
        helper.runAfterDelay(
                start,
                () -> {
                    Map<Trial, String> told = new LinkedHashMap<>();
                    greatest.forEach(
                            (trial, all) -> told.put(trial, report(trial, all, worst.get(trial))));
                    told.forEach((trial, line) -> judge(helper, line, worst.get(trial)));
                    helper.succeed();
                });
    }

    private static Line fight(GameTestHelper helper, Trial trial, Random random, Random stalls) {
        Mob husk =
                husk(
                        helper,
                        new Vec3(1.5 + 4 * random.nextDouble(), 2, 3.5 + 3 * random.nextDouble()));
        Line line = new Line(helper, START, trial.delay, stalls, Line.phrase(tick -> STILL));
        line.others = List.of(husk);
        double pace = 0.1 + 0.15 * random.nextDouble();
        Vec3[] way = {STILL};
        int[] tick = {0};
        line.world =
                () -> {
                    if (tick[0] >= WALKS) {
                        way[0] = STILL;
                    } else if (tick[0]++ % 8 == 0) {
                        // Mostly toward the player, as those who attack do.
                        Vec3 there = line.player.position().subtract(husk.position());
                        double turn = (random.nextDouble() - 0.5) * 2.4;
                        way[0] = there.multiply(1, 0, 1).normalize().yRot((float) turn).scale(pace);
                    }
                    AABB next = husk.getBoundingBox().move(way[0]);
                    if (between(next, line.player.getBoundingBox()) > 0.1) {
                        husk.setPos(husk.position().add(way[0]));
                    }
                    // Seldom are two bodies nearer to each other than this at the end of a tick.
                    line.nearest(
                            between(line.player.getBoundingBox(), husk.getBoundingBox()),
                            line.seenNow().stream()
                                    .mapToDouble(box -> between(line.twin.getBoundingBox(), box))
                                    .min()
                                    .orElse(10));
                };
        return line;
    }

    private static void judge(List<Line> lines, List<Double> greatest, double[] worst) {
        Line line = lines.getFirst();
        line.close();
        line.others.getFirst().discard();
        greatest.addAll(line.mended);
        worst[0] = Math.max(worst[0], line.quickest);
        worst[1] = Math.min(worst[1], line.nearestHere);
        worst[2] = Math.min(worst[2], line.nearestThere);
        worst[3] = Math.max(worst[3], line.teleports);
        worst[4] = Math.max(worst[4], line.longest);
        worst[5] = Math.min(worst[5], line.lastThere);
        worst[6] = Math.max(worst[6], line.apart());
    }

    private static String report(Trial trial, List<Double> all, double[] worst) {
        String told =
                String.format(
                        Locale.ROOT,
                        "fights, %s: %d corrections in %d phrases, the greatest %.3f, at most %.3f"
                                + " in a tick, %.0f put back, nearest %.3f, in their own game %.3f,"
                                + " overlapping for %.0f ticks at most, %.3f at the end and %.3f"
                                + " apart",
                        trial,
                        all.size(),
                        FIGHTS,
                        all.stream().mapToDouble(d -> d).max().orElse(0),
                        worst[0],
                        worst[3],
                        worst[1],
                        worst[2],
                        worst[4],
                        worst[5],
                        worst[6]);
        SlopCombat.LOGGER.info("STEP {}", told);
        return told;
    }

    /**
     * Their own game shows the enemy late, so a step may go too far there until the server's word
     * comes. What counts is that it never happens on the server, and that it is over soon.
     */
    private static void judge(GameTestHelper helper, String told, double[] worst) {
        helper.assertTrue(worst[0] <= Prediction.MOST + 1.0E-6, told);
        helper.assertTrue(worst[1] > 0, told);
        helper.assertTrue(worst[3] == 0, told);
        helper.assertTrue(worst[5] > 0, told);
        helper.assertTrue(worst[6] < 0.12, told);
    }
}
