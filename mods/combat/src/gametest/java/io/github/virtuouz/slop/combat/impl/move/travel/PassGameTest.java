package io.github.virtuouz.slop.combat.impl.move.travel;

import io.github.virtuouz.slop.combat.SlopCombat;
import io.github.virtuouz.slop.combat.impl.move.Stand;
import io.github.virtuouz.slop.combat.impl.move.engine.Engine;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A step that goes past somebody ({@code pass}) and the turn to them ({@code face}), on the server
 * and in a player's own game over lines of 0, 100 and 200 milliseconds, also uneven ones. Both ends
 * must come to the same place and facing without anything being put right. The log has the numbers
 * of every one.
 */
public final class PassGameTest implements FabricGameTest {
    private static final ResourceLocation MOVE = ResourceLocation.parse("slop_combat_test:pass");
    private static final Vec3 START = new Vec3(4.5, 2, 1.5);
    private static final Vec3 AHEAD = new Vec3(4.5, 2, 3.5);
    private static final int LASTS = 60;
    private static final int[] DELAYS = {0, 2, 4};

    /** What a trial came to. */
    private static final class Seen {
        Line line;
        // Which way the move faced last, on the server and in their own game.
        double facing = Double.NaN;
        double own = Double.NaN;
        boolean passed;
        double turn;
        // How near the body's box came to anybody's: below 0 they overlap.
        double nearest = 10;
    }

    private static void floor(GameTestHelper helper, int deep) {
        for (int x = 0; x < 9; x++) {
            for (int z = 0; z < deep; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
            }
        }
    }

    private static Mob mob(GameTestHelper helper, EntityType<? extends Mob> type, Vec3 at) {
        Mob mob = helper.spawnWithNoFreeWill(type, at);
        mob.setNoAi(true);
        mob.setSilent(true);
        mob.setInvulnerable(true);
        mob.setPersistenceRequired();
        return mob;
    }

    private static double apart(AABB a, AABB b) {
        return Math.max(
                Math.max(a.minX - b.maxX, b.minX - a.maxX),
                Math.max(a.minZ - b.maxZ, b.minZ - a.maxZ));
    }

    private static Seen begin(
            GameTestHelper helper,
            ResourceLocation move,
            int delay,
            boolean uneven,
            List<? extends Entity> others) {
        return begin(helper, move, START, delay, uneven, others);
    }

    private static Seen begin(
            GameTestHelper helper,
            ResourceLocation move,
            Vec3 start,
            int delay,
            boolean uneven,
            List<? extends Entity> others) {
        Seen seen = new Seen();
        Line line = new Line(helper, start, delay, uneven, Line.phrase(tick -> Vec3.ZERO));
        line.move = move;
        line.others = others;
        line.world =
                () -> {
                    Engine.standing(line.player)
                            .map(Stand::yaw)
                            .ifPresent(yaw -> seen.facing = yaw);
                    Engine.of(line.player).ifPresent(run -> seen.passed |= run.passes());
                    if (line.own.run() != null) {
                        double yaw = line.own.stand().yaw();
                        if (!Double.isNaN(seen.own)) {
                            seen.turn =
                                    Math.max(seen.turn, Math.abs(Mth.wrapDegrees(yaw - seen.own)));
                        }
                        seen.own = yaw;
                    }
                    for (Entity other : line.others) {
                        seen.nearest =
                                Math.min(
                                        seen.nearest,
                                        apart(
                                                line.player.getBoundingBox(),
                                                other.getBoundingBox()));
                    }
                };
        seen.line = line;
        return seen;
    }

    /**
     * Every line once, one after another.
     *
     * @param before sets the scene for each
     * @param calm whether nothing at all may be put right in their own game
     */
    private static void each(
            GameTestHelper helper,
            String name,
            List<? extends Entity> others,
            Runnable before,
            boolean calm,
            Consumer<Seen> check) {
        each(helper, MOVE, name, others, before, calm, check);
    }

    private static void each(
            GameTestHelper helper,
            ResourceLocation move,
            String name,
            List<? extends Entity> others,
            Runnable before,
            boolean calm,
            Consumer<Seen> check) {
        int i = 0;
        for (boolean uneven : new boolean[] {false, true}) {
            for (int delay : DELAYS) {
                int at = 1 + i++ * (LASTS + 2);
                String trial = name + ", " + delay * 50 + " ms" + (uneven ? " uneven" : "");
                List<Seen> seen = new ArrayList<>();
                helper.runAfterDelay(
                        at,
                        () -> {
                            before.run();
                            seen.add(begin(helper, move, delay, uneven, others));
                        });
                helper.runAfterDelay(
                        at + LASTS,
                        () -> {
                            Seen done = seen.getFirst();
                            Line line = done.line;
                            line.close();
                            helper.assertTrue(!Double.isNaN(done.facing), trial + ": no move");
                            double turned = Mth.wrapDegrees(done.facing - done.own);
                            double looks =
                                    Mth.wrapDegrees(line.player.getYRot() - line.twin.getYRot());
                            String told =
                                    String.format(
                                            Locale.ROOT,
                                            "%s: passed %s, greatest correction %.3f, %d of them,"
                                                    + " %.3f apart at the end, %d put back, facing"
                                                    + " %.1f here and %.1f there, looks %.1f apart,"
                                                    + " nearest %.3f",
                                            trial,
                                            done.passed,
                                            line.greatest,
                                            line.corrections,
                                            line.apart(),
                                            line.teleports,
                                            done.facing,
                                            done.own,
                                            looks,
                                            done.nearest);
                            SlopCombat.LOGGER.info("PASS {}", told);
                            helper.assertTrue(line.teleports == 0, told);
                            helper.assertTrue(line.quickest <= Prediction.MOST + 1.0E-6, told);
                            helper.assertTrue(line.apart() < 0.12, told);
                            // Who walks is seen a little late in their own game, and so is where
                            // they are.
                            helper.assertTrue(Math.abs(turned) < (calm ? 1.5 : 4), told);
                            helper.assertTrue(Math.abs(looks) < 1.5, told);
                            // Nobody is ever walked into or pushed.
                            helper.assertTrue(done.nearest > 0.04, told);
                            if (calm) {
                                helper.assertTrue(line.corrections == 0, told);
                            }
                            check.accept(done);
                        });
            }
        }
        helper.runAfterDelay(2 + i * (LASTS + 2), helper::succeed);
    }

    private static Vec3 at(GameTestHelper helper, Seen seen) {
        return seen.line.player.position().subtract(helper.absoluteVec(Vec3.ZERO));
    }

    /** Behind them and turned to them, as the file says: 1.1 from their edge. */
    private static Consumer<Seen> behind(GameTestHelper helper, Mob mob) {
        return seen -> {
            Vec3 player = seen.line.player.position();
            Vec3 to = mob.position().subtract(player);
            String told = "ended at " + at(helper, seen) + ", facing " + seen.facing;
            helper.assertTrue(seen.passed, "not passed, " + told);
            helper.assertTrue(Math.abs(to.x) < 0.03, told);
            double edge = -to.z - mob.getBbWidth() / 2;
            helper.assertTrue(Math.abs(edge - 1.1) < 0.03, "behind by " + edge + ", " + told);
            double bearing = Math.toDegrees(Math.atan2(-to.x, to.z));
            helper.assertTrue(Math.abs(Mth.wrapDegrees(seen.facing - bearing)) < 2, told);
            // The look went with it, and nothing else turned it.
            helper.assertTrue(
                    Math.abs(Mth.wrapDegrees(seen.line.player.getYRot() - bearing)) < 2,
                    "looks " + seen.line.player.getYRot() + ", " + told);
        };
    }

    /** Still in front of them, facing as before: the step was the node's own. */
    private static Consumer<Seen> before(GameTestHelper helper, double z) {
        return seen -> {
            Vec3 at = at(helper, seen);
            String told = "ended at " + at + ", facing " + seen.facing;
            helper.assertTrue(!seen.passed, "passed, " + told);
            helper.assertTrue(Math.abs(at.x - START.x) < 0.03 && at.z < z, told);
            helper.assertTrue(Math.abs(Mth.wrapDegrees(seen.facing)) < 0.01, told);
        };
    }

    private static void passes(GameTestHelper helper, EntityType<? extends Mob> type) {
        floor(helper, 9);
        Mob mob = mob(helper, type, AHEAD);
        each(helper, type.toShortString(), List.of(mob), () -> {}, true, behind(helper, mob));
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
    public void itPassesAChicken(GameTestHelper helper) {
        passes(helper, EntityType.CHICKEN);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
    public void itPassesAZombie(GameTestHelper helper) {
        passes(helper, EntityType.ZOMBIE);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
    public void itPassesASpider(GameTestHelper helper) {
        passes(helper, EntityType.SPIDER);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
    public void itPassesAnIronGolem(GameTestHelper helper) {
        passes(helper, EntityType.IRON_GOLEM);
    }

    /** The sword's Passing Cut as it is shipped: 1 block behind them, turned to them. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
    public void theSwordsPassingCutIsTheSameAtBothEnds(GameTestHelper helper) {
        floor(helper, 9);
        Mob mob = mob(helper, EntityType.HUSK, AHEAD);
        each(
                helper,
                ResourceLocation.parse("slop_combat:passing_cut"),
                "passing cut",
                List.of(mob),
                () -> {},
                true,
                seen -> {
                    Vec3 to = mob.position().subtract(seen.line.player.position());
                    String told = "ended at " + at(helper, seen) + ", facing " + seen.facing;
                    helper.assertTrue(seen.passed, "not passed, " + told);
                    double edge = -to.z - mob.getBbWidth() / 2;
                    helper.assertTrue(Math.abs(to.x) < 0.03 && Math.abs(edge - 1) < 0.03, told);
                    double bearing = Math.toDegrees(Math.atan2(-to.x, to.z));
                    helper.assertTrue(Math.abs(Mth.wrapDegrees(seen.facing - bearing)) < 2, told);
                });
    }

    /** A ravager is wider than the file passes, as a boss is: the step ends before it. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
    public void itStopsBeforeSomebodyTooWide(GameTestHelper helper) {
        floor(helper, 9);
        Mob mob = mob(helper, EntityType.RAVAGER, new Vec3(4.5, 2, 5));
        each(helper, "ravager", List.of(mob), () -> {}, true, before(helper, 5 - 0.975 - 0.3));
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
    public void withNobodyAheadItGoesStraightOn(GameTestHelper helper) {
        floor(helper, 9);
        each(
                helper,
                "nobody",
                List.of(),
                () -> {},
                true,
                seen -> {
                    Vec3 at = at(helper, seen);
                    helper.assertTrue(
                            Math.abs(at.x - START.x) < 0.02 && Math.abs(at.z - START.z - 3) < 0.02,
                            "ended at " + at);
                });
    }

    /** Whoever walks meanwhile is seen later in their own game: both ends still agree. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
    public void itPassesSomebodyWhoWalks(GameTestHelper helper) {
        floor(helper, 9);
        Mob mob = mob(helper, EntityType.ZOMBIE, AHEAD);
        Vec3 from = helper.absoluteVec(AHEAD);
        long[] began = {-1};
        each(
                helper,
                "walking",
                List.of(mob),
                () -> {
                    began[0] = helper.getTick();
                    mob.setPos(from);
                },
                false,
                seen -> {
                    helper.assertTrue(seen.passed, "not passed");
                    helper.assertTrue(
                            seen.line.greatest < 0.5, "put right by " + seen.line.greatest);
                    Vec3 to = mob.position().subtract(seen.line.player.position());
                    double bearing = Math.toDegrees(Math.atan2(-to.x, to.z));
                    helper.assertTrue(
                            Math.abs(Mth.wrapDegrees(seen.facing - bearing)) < 3,
                            "facing " + seen.facing + ", they are at " + bearing);
                });
        // To the side and away, as fast as a zombie walks, from before the press on.
        helper.onEachTick(() -> {
            // Callbacks due together have no fixed order. Start at zero either way.
            long now = helper.getTick() - began[0];
            if (now < 16) {
                mob.setPos(from.add(-0.04 * now, 0, 0.03 * now));
            }
        });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
    public void aWallOnTheLeftSendsItRight(GameTestHelper helper) {
        floor(helper, 9);
        for (int z = 0; z < 9; z++) {
            helper.setBlock(new BlockPos(5, 2, z), Blocks.STONE);
            helper.setBlock(new BlockPos(5, 3, z), Blocks.STONE);
        }
        Mob mob = mob(helper, EntityType.ZOMBIE, AHEAD);
        Consumer<Seen> behind = behind(helper, mob);
        each(helper, "wall on the left", List.of(mob), () -> {}, true, behind);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
    public void aWallBehindThemKeepsItInFront(GameTestHelper helper) {
        floor(helper, 9);
        for (int x = 2; x < 8; x++) {
            helper.setBlock(new BlockPos(x, 2, 4), Blocks.STONE);
            helper.setBlock(new BlockPos(x, 3, 4), Blocks.STONE);
        }
        Mob mob = mob(helper, EntityType.ZOMBIE, AHEAD);
        each(helper, "wall behind", List.of(mob), () -> {}, true, before(helper, 3.5 - 0.6));
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
    public void aDropBehindThemKeepsItInFront(GameTestHelper helper) {
        floor(helper, 4);
        Mob mob = mob(helper, EntityType.ZOMBIE, AHEAD);
        each(helper, "ledge", List.of(mob), () -> {}, true, before(helper, 3.5 - 0.6));
    }

    /** They stand in a doorway one block wide: there is no way around. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
    public void inADoorwayItStaysInFront(GameTestHelper helper) {
        floor(helper, 9);
        for (int x = 1; x < 8; x++) {
            if (x != 4) {
                helper.setBlock(new BlockPos(x, 2, 3), Blocks.STONE);
                helper.setBlock(new BlockPos(x, 3, 3), Blocks.STONE);
            }
        }
        helper.setBlock(new BlockPos(4, 4, 3), Blocks.STONE);
        Mob mob = mob(helper, EntityType.ZOMBIE, AHEAD);
        each(helper, "doorway", List.of(mob), () -> {}, true, before(helper, 3.5 - 0.6));
    }

    private static void pool(GameTestHelper helper, int fromX, int toX) {
        for (int x = fromX; x <= toX; x++) {
            for (int z = 2; z <= 5; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.LAVA);
            }
        }
    }

    /** Lava where the left way goes: it takes the right one, and never touches the lava. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
    public void lavaOnTheLeftSendsItRight(GameTestHelper helper) {
        floor(helper, 9);
        for (int x = 5; x <= 8; x++) {
            for (int z = 0; z < 9; z++) {
                helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
            }
        }
        for (int z = 1; z <= 6; z++) {
            helper.setBlock(new BlockPos(8, 1, z), Blocks.STONE);
        }
        pool(helper, 5, 7);
        Mob mob = mob(helper, EntityType.ZOMBIE, AHEAD);
        mob.addEffect(
                new net.minecraft.world.effect.MobEffectInstance(
                        net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE, 100000));
        Consumer<Seen> behind = behind(helper, mob);
        each(
                helper,
                "lava on the left",
                List.of(mob),
                () -> {},
                true,
                seen -> {
                    behind.accept(seen);
                    helper.assertTrue(!seen.line.player.isOnFire(), "burning");
                });
    }

    /** Water behind them: it is nothing to stand on, and the step stays the node's own. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
    public void waterAroundThemKeepsItInFront(GameTestHelper helper) {
        floor(helper, 9);
        for (int x = 0; x < 9; x++) {
            for (int z = 0; z < 9; z++) {
                helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
            }
        }
        for (int x = 1; x <= 7; x++) {
            helper.setBlock(new BlockPos(x, 1, 6), Blocks.STONE);
        }
        // Half a block deep: a step would climb down there, but for the water.
        for (int x = 1; x <= 7; x++) {
            for (int z = 2; z <= 5; z++) {
                // They stand on a pier of stone, two blocks long.
                if (x != 4 || z >= 4) {
                    helper.setBlock(
                            new BlockPos(x, 1, z),
                            Blocks.STONE_SLAB
                                    .defaultBlockState()
                                    .setValue(SlabBlock.WATERLOGGED, true));
                }
            }
        }
        Mob mob = mob(helper, EntityType.ZOMBIE, AHEAD);
        each(helper, "water", List.of(mob), () -> {}, true, before(helper, 3.5 - 0.6));
    }

    /** The floor behind them is half a block higher, on slabs. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
    public void itClimbsSlabsOnItsWay(GameTestHelper helper) {
        floor(helper, 9);
        for (int x = 0; x < 9; x++) {
            for (int z = 4; z < 9; z++) {
                helper.setBlock(new BlockPos(x, 2, z), Blocks.STONE_SLAB);
            }
        }
        climbs(helper, "slabs", 2.5);
    }

    /** A whole block higher, up stairs. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
    public void itClimbsStairsOnItsWay(GameTestHelper helper) {
        floor(helper, 9);
        for (int x = 0; x < 9; x++) {
            helper.setBlock(
                    new BlockPos(x, 2, 4),
                    Blocks.STONE_STAIRS
                            .defaultBlockState()
                            .setValue(StairBlock.FACING, Direction.SOUTH));
            for (int z = 5; z < 9; z++) {
                helper.setBlock(new BlockPos(x, 2, z), Blocks.STONE);
            }
        }
        climbs(helper, "stairs", 3);
    }

    private static void climbs(GameTestHelper helper, String name, double height) {
        Mob mob = mob(helper, EntityType.ZOMBIE, AHEAD);
        Consumer<Seen> behind = behind(helper, mob);
        each(
                helper,
                name,
                List.of(mob),
                () -> {},
                true,
                seen -> {
                    behind.accept(seen);
                    helper.assertTrue(
                            Math.abs(at(helper, seen).y - height) < 0.01,
                            "not up there: " + at(helper, seen));
                });
    }

    /** A friend behind the enemy leaves no room there, and one beside it shuts that side. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
    public void inACrowdItNeedsRoomBehindTheFirst(GameTestHelper helper) {
        floor(helper, 9);
        Mob first = mob(helper, EntityType.ZOMBIE, AHEAD);
        Mob behind = mob(helper, EntityType.ZOMBIE, new Vec3(4.5, 2, 4.6));
        each(helper, "crowd", List.of(first, behind), () -> {}, true, before(helper, 3.5 - 0.6));
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
    public void somebodyOnTheLeftSendsItRight(GameTestHelper helper) {
        floor(helper, 9);
        Mob first = mob(helper, EntityType.ZOMBIE, AHEAD);
        Mob beside = mob(helper, EntityType.ZOMBIE, new Vec3(5.4, 2, 3.5));
        each(helper, "two", List.of(first, beside), () -> {}, true, behind(helper, first));
    }

    /** Measure the ticks themselves, including the turn and the first and last step. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
    public void passingBetweenThreeHasNoJump(GameTestHelper helper) {
        floor(helper, 9);
        each(
                helper,
                ResourceLocation.parse("slop_combat:passing_cut"),
                "three",
                List.of(
                        mob(helper, EntityType.HUSK, AHEAD),
                        mob(helper, EntityType.HUSK, AHEAD.add(1.6, 0, 0.6)),
                        mob(helper, EntityType.HUSK, AHEAD.add(-1.6, 0, 0.6))),
                () -> {},
                true,
                seen -> {
                    helper.assertTrue(seen.passed, "did not pass");
                    for (List<Vec3> way : List.of(seen.line.real, seen.line.way)) {
                        for (int i = 1; i < way.size(); i++) {
                            double step = way.get(i).distanceTo(way.get(i - 1));
                            helper.assertTrue(step < 0.7, "jump of " + step + " at " + i);
                        }
                    }
                    helper.assertTrue(seen.turn <= 20.001, "turned " + seen.turn);
                });
    }

    /** The game test server normally has PvP off. Give the two players a batch of their own. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600, batch = "passing_players")
    public void twoPlayersPassOneAnother(GameTestHelper helper) {
        floor(helper, 9);
        var server = helper.getLevel().getServer();
        boolean allowed = server.isPvpAllowed();
        ResourceLocation cut = ResourceLocation.parse("slop_combat:passing_cut");
        int i = 0;
        for (boolean uneven : new boolean[] {false, true}) {
            for (int delay : DELAYS) {
                int at = 1 + i++ * (LASTS + 2);
                List<Seen> pair = new ArrayList<>();
                helper.runAfterDelay(
                        at,
                        () -> {
                            server.setPvpAllowed(true);
                            Seen one = begin(helper, cut, AHEAD, delay, uneven, List.of());
                            Seen two =
                                    begin(
                                            helper,
                                            cut,
                                            AHEAD.add(0, 0, 2),
                                            delay,
                                            uneven,
                                            List.of(one.line.player));
                            one.line.others = List.of(two.line.player);
                            two.line.player.setYRot(180);
                            two.line.twin.setYRot(180);
                            pair.add(one);
                            pair.add(two);
                        });
                helper.runAfterDelay(
                        at + LASTS,
                        () -> {
                            server.setPvpAllowed(allowed);
                            pair.forEach(seen -> seen.line.close());
                            for (Seen seen : pair) {
                                Line line = seen.line;
                                String told =
                                        "pair "
                                                + delay * 50
                                                + " ms uneven "
                                                + uneven
                                                + " passed "
                                                + seen.passed
                                                + " nearest "
                                                + seen.nearest
                                                + " correction "
                                                + line.greatest
                                                + " end "
                                                + at(helper, seen);
                                SlopCombat.LOGGER.info("PASS {}", told);
                                helper.assertTrue(seen.passed && seen.nearest >= 0, told);
                                helper.assertTrue(
                                        line.greatest <= 0.4
                                                && line.teleports == 0
                                                && line.apart() < 0.12,
                                        told);
                                helper.assertTrue(line.quickest <= Prediction.MOST + 1.0E-6, told);
                            }
                            Line a = pair.getFirst().line;
                            Line b = pair.getLast().line;
                            helper.assertTrue(
                                    at(helper, pair.getFirst()).z > 5.5
                                            && at(helper, pair.getLast()).z < 3.5,
                                    "did not cross");
                            double width = a.twin.getBbWidth();
                            separated(helper, "predicted", width, a.way, b.way);
                            separated(helper, "server", width, a.real, b.real);
                        });
            }
        }
        helper.runAfterDelay(2 + i * (LASTS + 2), helper::succeed);
    }

    /** Between ticks the models travel along straight lines. Check their relative path too. */
    private static void separated(
            GameTestHelper helper, String side, double width, List<Vec3> one, List<Vec3> two) {
        helper.assertTrue(one.size() == two.size() && !one.isEmpty(), side + " clocks differ");
        AABB overlap = new AABB(-width, -1, -width, width, 1, width).deflate(1.0E-7);
        Vec3 last = one.getFirst().subtract(two.getFirst());
        for (int t = 0; t < one.size(); t++) {
            Vec3 gap = one.get(t).subtract(two.get(t));
            helper.assertTrue(
                    Math.max(Math.abs(gap.x), Math.abs(gap.z)) >= width
                            && overlap.clip(last, gap).isEmpty(),
                    side + " overlap at " + t);
            last = gap;
        }
    }
}
