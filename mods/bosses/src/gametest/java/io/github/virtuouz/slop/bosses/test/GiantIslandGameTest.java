package io.github.virtuouz.slop.bosses.test;

import io.github.virtuouz.slop.bosses.ExitPortal;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.celophane.CelophaneBattle;
import io.github.virtuouz.slop.bosses.celophane.SkyShard;
import io.github.virtuouz.slop.bosses.config.GroupRules;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.BossPart;
import io.github.virtuouz.slop.bosses.entity.Bosses;
import io.github.virtuouz.slop.bosses.giant.GiantBehavior;
import io.github.virtuouz.slop.bosses.giant.GiantMotion;
import io.github.virtuouz.slop.bosses.giant.GiantMove;
import io.github.virtuouz.slop.bosses.giant.GiantMoves;
import io.github.virtuouz.slop.bosses.giant.GiantNumbers;
import io.github.virtuouz.slop.bosses.shatter.IslandBreaks;
import io.github.virtuouz.slop.bosses.test.IslandBreakGameTest.Island;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.ToDoubleFunction;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The blow of both fists on the real End island, which it leaves only the middle of. */
public final class GiantIslandGameTest implements FabricGameTest {
    private static final int LONG = 60_000;
    private static final ResourceLocation EAST = SlopBosses.id("end_east");
    private static final ResourceLocation WEST = SlopBosses.id("end_west");
    private static final double SPRINT = 5.612 / 20;
    // Half a second to understand it, and a delay of 150 ms.
    private static final int LATE = 13;

    /** The island's top is higher than this everywhere, the ledges in its cliffs are lower. */
    private static final int RIM = 54;

    private static final int SIZE = 128;
    private static final int HOP = 3;

    private static Boss giant(Island island) {
        Boss boss = Bosses.type("celophane").create(island.end);
        boss.moveTo(0.5, island.surface(8, 8).getY(), 0.5, 180, 0);
        boss.finalizeSpawn(
                island.end,
                island.end.getCurrentDifficultyAt(boss.blockPosition()),
                MobSpawnType.COMMAND,
                null);
        boss.setRules(new GroupRules(0, 0, 0, 5, 5));
        boss.changeForm(GiantBehavior.FORM, null);
        island.end.addFreshEntity(boss);
        return boss;
    }

    private static GiantBehavior of(Boss boss) {
        return (GiantBehavior) boss.behavior();
    }

    private static void shatter(Island island, Boss boss) {
        of(boss).rest(boss);
        of(boss).shatter(boss).ifPresent(reason -> island.check(false, reason));
    }

    private static ServerPlayer fighter(Island island, Boss boss, double x, double z) {
        BlockPos at = island.surface((int) x, (int) z);
        ServerPlayer player = island.player(x, at.getY(), z);
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        player.setHealth(1000);
        boss.fight().join(player.getUUID(), island.end.getGameTime());
        return player;
    }

    private static boolean missing(Island island, ResourceLocation side) {
        return IslandBreaks.isMissing(island.end, side);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "break_giant", timeoutTicks = LONG)
    public void bothSidesGoUnderBothFistsAndComeBackAfterAWin(GameTestHelper helper) {
        Island island = new Island(helper, 4030);
        ServerLevel end = island.end;
        Map<BlockPos, BlockState> before = new HashMap<>();
        Set<String> crystals = new TreeSet<>();
        Boss[] her = new Boss[1];
        ServerPlayer[] player = new ServerPlayer[1];
        ItemEntity[] things = new ItemEntity[3];
        int[] watched = new int[1];
        double[] farthest = new double[2];
        long[] done = new long[2];
        island.first(
                        () -> {
                            before.putAll(island.blocks());
                            crystals.addAll(island.crystals());
                            her[0] = giant(island);
                        })
                .after(
                        5,
                        () -> {
                            player[0] = fighter(island, her[0], 8.5, -19.5);
                            things[0] = item(island, 60, 20);
                            things[2] = item(island, -60, -30);
                            things[2].setItem(new ItemStack(SkyShard.item()));
                            things[1] = item(island, 10, 20);
                            shatter(island, her[0]);
                            island.check(
                                    of(her[0]).motion().warnsUntil()
                                            == IslandBreaks.warningTicks(EAST),
                                    "The ground warns as long as she does");
                        })
                .when(
                        () -> {
                            boolean east = missing(island, EAST);
                            boolean west = missing(island, WEST);
                            GiantMotion motion = of(her[0]).motion();
                            island.check(east == west, "Not in the same tick");
                            island.check(motion.move() == GiantMove.SHATTER, "Stopped");
                            boolean landed = motion.age() >= motion.warnsUntil();
                            island.check(
                                    landed == east
                                            // A test looks before or after the world ticks.
                                            || motion.age() == motion.warnsUntil(),
                                    "Broken " + east + " at " + motion.age());
                            return east;
                        },
                        () -> {
                            island.check(
                                    of(her[0]).shatter(her[0]).isPresent(), "Only once at a time");
                            island.check(missing(island, EAST), "That changes nothing");
                        })
                .when(
                        () -> {
                            for (int side = 0; side < 2; side++) {
                                if (done[side] == 0 && island.broken(side == 0 ? EAST : WEST)) {
                                    done[side] = end.getGameTime();
                                }
                            }
                            return done[0] > 0 && done[1] > 0;
                        },
                        () -> {
                            // The rim in the east is farther out, and the waves are equally fast.
                            long apart = Math.abs(done[0] - done[1]);
                            SlopBosses.LOGGER.info("MEASURED sides: {} ticks apart", apart);
                            island.check(apart <= 70, "One side falls longer by " + apart);
                            for (BlockPos pos : island.blocks().keySet()) {
                                island.check(
                                        !island.east.contains(pos.getX(), pos.getY(), pos.getZ())
                                                && !island.west.contains(
                                                        pos.getX(), pos.getY(), pos.getZ()),
                                        "Left at " + pos.toShortString());
                            }
                        })
                .when(
                        () -> of(her[0]).motion().move() == GiantMove.IDLE,
                        () -> {
                            GiantBehavior giants = of(her[0]);
                            island.check(giants.motion().narrow(), "Her hands on the middle");
                            for (int side = 0; side < 2; side++) {
                                island.check(
                                        !giants.start(her[0], GiantMove.SLAM, side)
                                                && !giants.start(her[0], GiantMove.SWEEP, side),
                                        "Nobody is left to be struck there");
                            }
                        })
                .after(80, () -> {})
                .when(
                        () -> {
                            // She breathes and moves her fingers, but stays within reach.
                            for (int arm = 0; watched[0] % 10 == 0 && arm < 2; arm++) {
                                String side = arm == 0 ? "right" : "left";
                                farthest[arm] =
                                        Math.max(farthest[arm], reach(island, her[0], side));
                            }
                            return watched[0]++ >= 300;
                        },
                        () -> {
                            SlopBosses.LOGGER.info(
                                    "MEASURED reach: {} and {} blocks at most",
                                    farthest[0],
                                    farthest[1]);
                            island.check(CelophaneBattle.goesOn(end), "The fight goes on");
                            island.check(player[0].isAlive(), "The middle is safe");
                            island.check(things[1].isAlive(), "What lies in the middle stays");
                            island.check(
                                    !things[0].isAlive() || things[0].getY() < 40,
                                    "What lay on a side falls");
                            island.check(
                                    farthest[0] < 2.5 && farthest[1] < 2.5,
                                    "Her hands: " + farthest[0] + " and " + farthest[1]);
                            for (String side : List.of("right", "left")) {
                                BossPart near = reachable(island, her[0], side);
                                island.check(near != null, "Out of reach: her " + side + " hand");
                                float health = her[0].getHealth();
                                her[0].invulnerableTime = 0;
                                player[0].attack(near);
                                island.check(her[0].getHealth() < health, "It feels a blow");
                            }
                            her[0].invulnerableTime = 0;
                            // Only what is seen of her can be hurt.
                            reachable(island, her[0], "left")
                                    .hurt(end.damageSources().playerAttack(player[0]), 1_000_000);
                            island.check(her[0].isDeadOrDying(), "Won");
                        })
                .after(
                        30,
                        () -> {
                            int found = 0;
                            int shards = 0;
                            for (Entity left : island.all(Entity.class)) {
                                if (left instanceof ItemEntity item && left != things[1]
                                        || left instanceof ExperienceOrb) {
                                    found++;
                                    if (left instanceof ItemEntity item
                                            && item.getItem().is(SkyShard.item())) {
                                        shards++;
                                    }
                                    String where = left.getName().getString() + left.position();
                                    island.check(
                                            !ExitPortal.isNear(end, left.getX(), left.getZ()),
                                            "Over the portal: " + where);
                                    island.check(left.onGround(), "Not on the ground: " + where);
                                }
                            }
                            // The dead game would have lost it by now.
                            island.check(found >= 3, "She leaves something: " + found);
                            // Hers, and the one that lay on a side.
                            island.check(shards == 2, "Shards: " + shards);
                        })
                .when(
                        () -> island.whole() && her[0].isRemoved(),
                        () -> {
                            island.same(before, "Back after a win");
                            island.check(island.crystals().equals(crystals), "With the crystals");
                            island.finish();
                        });
    }

    private static ItemEntity item(Island island, int x, int z) {
        BlockPos at = island.surface(x, z);
        ItemEntity item =
                new ItemEntity(
                        island.end, x + 0.5, at.getY(), z + 0.5, new ItemStack(Items.EMERALD));
        item.setNeverPickUp();
        island.end.addFreshEntity(item);
        return item;
    }

    /** How far the nearest point of one of her hands is from the eyes of who stands best for it. */
    private static double reach(Island island, Boss boss, String side) {
        double best = Double.MAX_VALUE;
        for (BossPart part : boss.parts()) {
            if (part.partName().contains(side)) {
                best = Math.min(best, reach(island, part));
            }
        }
        return best;
    }

    private static double reach(Island island, BossPart part) {
        double best = Double.MAX_VALUE;
        AABB box = part.getBoundingBox();
        for (int x = -26; x <= 26; x++) {
            for (int z = -80; z <= 80; z++) {
                BlockPos at = island.surface(x, z);
                if (at.getY() > 40 && at.getY() < 80) {
                    Vec3 eyes = Vec3.atBottomCenterOf(at).add(0, 1.62, 0);
                    best = Math.min(best, box.distanceToSqr(eyes));
                }
            }
        }
        return Math.sqrt(best);
    }

    /** A part of this arm that somebody on what is left can strike with a sword. */
    private static BossPart reachable(Island island, Boss boss, String side) {
        for (BossPart part : boss.parts()) {
            if (part.partName().contains(side) && reach(island, part) < 2.5) {
                return part;
            }
        }
        return null;
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "break_giant_off", timeoutTicks = LONG)
    public void nothingBreaksIfSheIsStopped(GameTestHelper helper) {
        Island island = new Island(helper, 4031);
        ServerLevel end = island.end;
        Map<BlockPos, BlockState> before = new HashMap<>();
        Boss[] her = new Boss[1];
        island.first(
                        () -> {
                            before.putAll(island.blocks());
                            her[0] = giant(island);
                        })
                .after(5, () -> shatter(island, her[0]))
                .after(
                        350,
                        () -> {
                            island.check(!island.whole(), "Announced");
                            // Another move, such as when she is hurt enough to be weak.
                            of(her[0]).start(her[0], GiantMove.WEAK, 0);
                            island.check(island.whole(), "Called off with the blow");
                        })
                .after(
                        60,
                        () -> {
                            island.same(before, "Nothing broke");
                            shatter(island, her[0]);
                        })
                .after(
                        350,
                        () -> {
                            her[0].kill();
                            island.check(her[0].isDeadOrDying(), "Dead with her fists up");
                        })
                .after(
                        60,
                        () -> {
                            island.check(island.whole(), "She takes it back");
                            her[0].discard();
                            her[0] = giant(island);
                        })
                .after(5, () -> shatter(island, her[0]))
                // The server stops during the warning: she is gone with it, and so is all of it.
                .after(350, () -> her[0].discard())
                .after(
                        60,
                        () -> {
                            island.check(island.whole(), "Nothing is left of it");
                            IslandBreaks.reload(end);
                            island.check(island.whole(), "Nor on the disk");
                            island.same(before, "Nothing broke at all");
                            island.finish();
                        });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "break_giant_restart", timeoutTicks = LONG)
    public void itComesBackAfterARestartInTheMiddleOfTheBlow(GameTestHelper helper) {
        Island island = new Island(helper, 4032);
        ServerLevel end = island.end;
        Map<BlockPos, BlockState> before = new HashMap<>();
        Set<String> crystals = new TreeSet<>();
        Boss[] her = new Boss[1];
        island.first(
                        () -> {
                            before.putAll(island.blocks());
                            crystals.addAll(island.crystals());
                            her[0] = giant(island);
                        })
                .after(5, () -> shatter(island, her[0]))
                .when(
                        () -> island.changed(EAST) > 2000 && island.changed(WEST) > 2000,
                        () -> {
                            island.check(!island.broken(EAST), "Still falling");
                            her[0].discard();
                            // First so that the disk has it half broken.
                            island.restart(() -> {});
                        })
                .first(() -> {
                    island.check(missing(island, EAST) && missing(island, WEST), "Known again");
                    her[0] = giant(island);
                })
                .after(
                        70,
                        () -> {
                            of(her[0]).rest(her[0]);
                            island.check(
                                    of(her[0]).shatter(her[0]).isPresent(), "It is broken already");
                            her[0].discard();
                            IslandBreaks.restore(end);
                        })
                .when(
                        island::whole,
                        () -> {
                            island.same(before, "Back after a restart");
                            island.check(island.crystals().equals(crystals), "With the crystals");
                            island.finish();
                        });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "break_giant_lost", timeoutTicks = LONG)
    public void itComesBackAfterALoss(GameTestHelper helper) {
        Island island = new Island(helper, 4033);
        Map<BlockPos, BlockState> before = new HashMap<>();
        Boss[] her = new Boss[1];
        ServerPlayer[] player = new ServerPlayer[1];
        island.first(
                        () -> {
                            before.putAll(island.blocks());
                            her[0] = giant(island);
                        })
                .after(
                        5,
                        () -> {
                            player[0] = fighter(island, her[0], 60.5, -10.5);
                            shatter(island, her[0]);
                        })
                .when(
                        () -> island.broken(EAST) && island.broken(WEST),
                        () -> {
                            // Whoever stays on a side falls with it, or was under the fist.
                            island.end.getServer().getPlayerList().remove(player[0]);
                        })
                .when(
                        island::whole,
                        () -> {
                            island.check(!CelophaneBattle.goesOn(island.end), "Lost");
                            island.same(before, "Back after a loss");
                        })
                .after(
                        70,
                        () -> {
                            island.check(
                                    her[0].isRemoved()
                                            // Back to her own size, or at rest beside it.
                                            || !(her[0].behavior() instanceof GiantBehavior giants)
                                            || !giants.motion().narrow(),
                                    "Her hands are back beside the island");
                            island.finish();
                        });
    }

    // The ground

    private record Spot(int x, int z) {}

    /**
     * From wherever one stands on a side there is time to run to what stays: over the ground as it
     * is, round towers and holes, with half a second to react. Nearly all are there before the
     * blow, and those with a long way round at least before the wave. And what stays is one place.
     */
    @GameTest(template = EMPTY_STRUCTURE, batch = "break_giant_run", timeoutTicks = LONG)
    public void theMiddleCanBeReachedFromEitherEdge(GameTestHelper helper) {
        Island island = new Island(helper, 4034);
        island.first(() -> {
            Map<Spot, Integer> ground = new HashMap<>();
            Set<Spot> stays = new HashSet<>();
            for (int x = -SIZE; x <= SIZE; x++) {
                for (int z = -SIZE; z <= SIZE; z++) {
                    int y = island.surface(x, z).getY();
                    // The towers' tops and what floats far below are no ground.
                    if (y < 45 || y > 75) {
                        continue;
                    }
                    Spot spot = new Spot(x, z);
                    ground.put(spot, y);
                    if (!island.east.contains(x, y - 1, z) && !island.west.contains(x, y - 1, z)) {
                        stays.add(spot);
                    }
                }
            }
            middle(island, ground, stays);
            int[] lengths = GiantNumbers.get().lengths(GiantMove.SHATTER);
            int warned = lengths[0] + lengths[1] + lengths[2];
            for (int side = -1; side <= 1; side += 2) {
                int way = side;
                Map<Spot, Double> away = flee(ground, stays, spot -> Double.MAX_VALUE);
                // When at the latest one has to be there, so as to be ahead of the wave.
                Map<Spot, Double> late =
                        flee(
                                ground,
                                stays,
                                spot ->
                                        warned
                                                + Math.abs(
                                                                Math.abs(spot.x)
                                                                        - GiantMoves.FIST_MIDDLE_X)
                                                        / island.east.breakSpeed()
                                                        * 20);
                List<Spot> top =
                        ground.keySet().stream()
                                .filter(spot -> spot.x * way > 0 && !stays.contains(spot))
                                .filter(spot -> ground.get(spot) >= RIM)
                                .toList();
                List<Spot> all = top.stream().filter(away::containsKey).toList();
                // Single blocks that stick out of the cliff, two or more below the next.
                List<Spot> alone = top.stream().filter(spot -> !away.containsKey(spot)).toList();
                island.check(alone.size() <= 3, "There is no way at all from " + alone);
                // Under the rim one hangs on a cliff and has to climb up first, blow or not.
                List<Spot> ledges =
                        ground.keySet().stream()
                                .filter(spot -> spot.x * way > 0 && !stays.contains(spot))
                                .filter(spot -> ground.get(spot) < RIM)
                                .toList();
                SlopBosses.LOGGER.info(
                        "MEASURED ledges {}: {} spots, from {} one can't run away in time",
                        way > 0 ? "east" : "west",
                        ledges.size(),
                        ledges.stream()
                                .filter(spot -> late.getOrDefault(spot, -Double.MAX_VALUE) < LATE)
                                .count());
                double farthest = -all.stream().mapToDouble(away::get).min().orElseThrow();
                long before = all.stream().filter(spot -> LATE - away.get(spot) <= warned).count();
                long lost = all.stream().filter(spot -> late.get(spot) < LATE).count();
                double share = 100.0 * before / all.size();
                SlopBosses.LOGGER.info(
                        "MEASURED run {}: {} spots, {} % in the middle before the blow, the longest"
                                + " way takes {} ticks, {} fall, such as {}",
                        way > 0 ? "east" : "west",
                        all.size(),
                        share,
                        farthest + LATE,
                        lost,
                        all.stream()
                                .filter(spot -> late.get(spot) < LATE)
                                .sorted(Comparator.comparingDouble(late::get))
                                .limit(6)
                                .map(spot -> spot + " " + late.get(spot))
                                .toList());
                island.check(lost == 0, "From " + lost + " places nobody gets away");
                island.check(share >= 97, "Only " + share + " % are there before the blow");
            }
            island.finish();
        });
    }

    /**
     * At what moment one has to set out from each place at the latest, on the best way to what
     * stays, running. If no place ever goes, that is as long before 0 as the way takes.
     *
     * @param until when each place is gone
     */
    private static Map<Spot, Double> flee(
            Map<Spot, Integer> ground, Set<Spot> stays, ToDoubleFunction<Spot> until) {
        boolean free = until.applyAsDouble(new Spot(0, 0)) == Double.MAX_VALUE;
        Map<Spot, Double> latest = new HashMap<>();
        PriorityQueue<Map.Entry<Spot, Double>> next =
                new PriorityQueue<>(Map.Entry.<Spot, Double>comparingByValue().reversed());
        for (Spot spot : stays) {
            if (Math.abs(spot.x) < 40) {
                // Whoever has got there is safe for good.
                double end = free ? 0 : 1e6;
                latest.put(spot, end);
                next.add(Map.entry(spot, end));
            }
        }
        while (!next.isEmpty()) {
            var one = next.poll();
            Spot to = one.getKey();
            if (one.getValue() < latest.get(to)) {
                continue;
            }
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    for (int far = 1; far <= HOP; far++) {
                        Spot from = new Spot(to.x + far * dx, to.z + far * dz);
                        if (!steps(ground, from, to, far)) {
                            continue;
                        }
                        double at = one.getValue() - far * Math.hypot(dx, dz) / SPRINT;
                        if (!stays.contains(from)) {
                            at = Math.min(at, until.applyAsDouble(from));
                        }
                        if (at > latest.getOrDefault(from, -Double.MAX_VALUE)) {
                            latest.put(from, at);
                            next.add(Map.entry(from, at));
                        }
                    }
                }
            }
        }
        return latest;
    }

    /**
     * Whether somebody who runs gets from one place to the other: a block up at a time, up to three
     * down, and over a gap of two.
     */
    private static boolean steps(Map<Spot, Integer> ground, Spot from, Spot to, int far) {
        Integer low = ground.get(from);
        if (low == null || ground.get(to) - low > (far < HOP ? 1 : 0) || low - ground.get(to) > 3) {
            return false;
        }
        for (int i = 1; i < far; i++) {
            int x = from.x + (to.x - from.x) * i / far;
            int z = from.z + (to.z - from.z) * i / far;
            if (ground.getOrDefault(new Spot(x, z), 0) > low) {
                return false;
            }
        }
        return true;
    }

    /** One place, as broad as the README says, without anything in it that falls. */
    private static void middle(Island island, Map<Spot, Integer> ground, Set<Spot> stays) {
        Set<Spot> one = new HashSet<>();
        List<Spot> open = new ArrayList<>(List.of(new Spot(10, 0)));
        while (!open.isEmpty()) {
            Spot spot = open.removeLast();
            if (!stays.contains(spot) || !one.add(spot)) {
                continue;
            }
            for (int[] step : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                Spot to = new Spot(spot.x + step[0], spot.z + step[1]);
                Integer high = ground.get(to);
                if (high != null && Math.abs(high - ground.get(spot)) <= 1) {
                    open.add(to);
                }
            }
        }
        int narrowest = Integer.MAX_VALUE;
        int broadest = 0;
        for (int z = -60; z <= 60; z++) {
            int row = z;
            int broad = (int) one.stream().filter(spot -> spot.z == row).count();
            narrowest = Math.min(narrowest, broad);
            broadest = Math.max(broadest, broad);
        }
        SlopBosses.LOGGER.info(
                "MEASURED middle: {} spots in one, x {} to {}, z {} to {}, {} to {} standable in a"
                        + " row within 60 blocks",
                one.size(),
                one.stream().mapToInt(Spot::x).min().orElseThrow(),
                one.stream().mapToInt(Spot::x).max().orElseThrow(),
                one.stream().mapToInt(Spot::z).min().orElseThrow(),
                one.stream().mapToInt(Spot::z).max().orElseThrow(),
                narrowest,
                broadest);
        island.check(one.size() > 5000, "Only " + one.size() + " blocks to fight on");
        island.check(narrowest >= 20, "Only " + narrowest + " broad somewhere");
    }
}
