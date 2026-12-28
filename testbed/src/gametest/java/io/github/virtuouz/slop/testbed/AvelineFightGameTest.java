package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.core.api.combat.MoveDriver;
import io.github.virtuouz.slop.testbed.BossMovesGameTest.Place;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;

/** The first stage of Aveline's fight, with the combat engine. */
public final class AvelineFightGameTest implements FabricGameTest {
    private static final Set<String> WIDE = Set.of("measure", "waltz", "parting", "fullmoon");

    private static final int FIGHTS = 6;
    private static final double LONGEST = 13.4;

    /** A move, how far away its blade is meant to meet somebody, and how often. */
    private record Aimed(String move, double blocks, int hits) {}

    private static final List<Aimed> MOVES =
            List.of(
                    new Aimed("first", 4.9, 1),
                    new Aimed("answer", 4.3, 1),
                    new Aimed("shaft", 4, 1),
                    new Aimed("reap", 3.8, 1),
                    new Aimed("moon", 2.9, 1),
                    new Aimed("verdict", 5.7, 1),
                    new Aimed("measure", 5.2, 1),
                    new Aimed("waltz", 4, 1),
                    new Aimed("parting", 4.9, 1),
                    new Aimed("fullmoon", 3.2, 1),
                    new Aimed("leap", 8.2, 1),
                    new Aimed("long_leap", 11, 1));

    /**
     * Whoever stands still where a move is meant to go is hit by it. Only once by those with
     * several blows: she strides past him, or the next circle is wider.
     */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 2000)
    public void eachMoveMeetsItsTarget(GameTestHelper helper) {
        Place place = new Place(helper, 10);
        ServerPlayer player = place.player(0, 5);
        place.spawn("aveline");
        // Nothing by herself.
        place.boss.attacks().setChance(most -> 0);
        List<String> missed = new ArrayList<>();
        int[] at = {0, -1};
        // How high her head's hitbox gets.
        double[] high = new double[1];
        helper.onEachTick(() -> {
            Boss boss = place.boss;
            if (boss.isArriving()) {
                return;
            }
            high[0] = Math.max(high[0], boss.part("head").getY() - boss.getY());
            Aimed now = MOVES.get(at[0]);
            if (at[1] < 0) {
                MoveDriver.stop(boss);
                boss.moveTo(place.spot(0, 0).x, place.spot(0, 0).y, place.spot(0, 0).z, 0, 0);
                var spot = place.spot(0, now.blocks);
                player.teleportTo(place.level, spot.x, spot.y, spot.z, 0, 0);
                place.hits.clear();
                String refused = boss.attacks().castOver(now.move);
                place.check(refused == null, now.move + ": " + refused);
                at[1] = (int) helper.getTick();
            } else if (!running(boss).equals(now.move)) {
                if (place.hits(player) != now.hits) {
                    missed.add(now.move + " " + place.hits(player));
                }
                at[1] = -1;
                if (now.move.equals("leap")) {
                    place.check(high[0] > 3.7, "Her head was only at " + high[0]);
                } else if (!now.move.contains("leap")) {
                    place.check(high[0] < 3.7, "Her head was at " + high[0] + " in " + now.move);
                }
                high[0] = 0;
                if (++at[0] == MOVES.size()) {
                    place.check(missed.isEmpty(), "Other hits: " + missed);
                    place.end();
                }
            }
        });
    }

    private static String running(Boss boss) {
        List<String> running = boss.attacks().running();
        return running.isEmpty() ? "" : running.getFirst();
    }

    /** One player, who stands still. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 2000)
    public void sheNeverIdlesAlone(GameTestHelper helper) {
        fights(helper, 20, 1);
    }

    /** Four, on all sides of her. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 2000)
    public void sheNeverIdlesAgainstFour(GameTestHelper helper) {
        fights(helper, 30, 4);
    }

    /** Several at once, each with a luck of its own that is the same in every run. */
    private static void fights(GameTestHelper helper, int number, int count) {
        int[] left = {FIGHTS};
        for (int i = 0; i < FIGHTS; i++) {
            fight(
                    helper,
                    number + i,
                    count,
                    () -> {
                        if (--left[0] == 0) {
                            helper.succeed();
                        }
                    });
        }
    }

    private static void fight(GameTestHelper helper, int number, int count, Runnable over) {
        Place place = new Place(helper, number);
        List<ServerPlayer> players = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            double angle = Math.PI / 2 * i;
            players.add(place.player(4.5 * Math.sin(angle), 4.5 * Math.cos(angle)));
        }
        place.spawn("aveline");
        place.boss.attacks().setChance(new Random(number)::nextInt);
        List<String> moves = new ArrayList<>();
        // Since when she has done nothing, the longest she did, and when she began to fight.
        int[] idle = new int[3];
        Object[] last = new Object[1];
        List<String> why = new ArrayList<>();
        boolean[] done = new boolean[1];
        helper.onEachTick(() -> {
            Boss boss = place.boss;
            if (done[0] || boss.isRemoved() || boss.isArriving()) {
                return;
            }
            players.forEach(player -> player.setHealth(player.getMaxHealth()));
            String now = running(boss);
            if (!now.isEmpty() && !now.equals(last[0])) {
                moves.add(now);
            }
            last[0] = now;
            if (moves.isEmpty()) {
                return;
            }
            // Beyond her longest move she runs to them, which is no standing about.
            boolean far = boss.getTarget() != null && boss.distanceTo(boss.getTarget()) > LONGEST;
            idle[0] = MoveDriver.busy(boss) || far ? 0 : idle[0] + 1;
            idle[1] = Math.max(idle[1], idle[0]);
            if (idle[0] == 5) {
                why.addAll(boss.attacks().describe());
            }
            if (idle[2]++ < 900) {
                return;
            }
            place.check(idle[1] <= 4, "Idle for " + idle[1] + " ticks in " + moves + why);
            int wide = 0;
            for (int i = 2; i < moves.size(); i++) {
                long of = moves.subList(i - 2, i + 1).stream().filter(WIDE::contains).count();
                // Out of reach of all wide ones but the last she leaps, and the rule waits.
                boolean leapt = moves.subList(i - 2, i + 1).contains("long_leap");
                wide += leapt || of >= (count > 2 ? 2 : 1) ? 0 : 1;
                place.check(!moves.get(i).equals(moves.get(i - 1)), "Twice: " + moves);
            }
            place.check(wide == 0, "Too few wide moves: " + moves);
            for (ServerPlayer player : players) {
                place.check(place.hits(player) > 0, "Somebody was left alone in " + moves);
            }
            done[0] = true;
            place.leave();
            over.run();
        });
    }

    /**
     * Her own moves, each at a moment of its own: nothing may be read or moved as her chunk goes.
     */
    @GameTest(template = EMPTY_STRUCTURE, batch = "aveline_unload", timeoutTicks = 4000)
    public void herChunkUnloadsInTheMiddleOfAMove(GameTestHelper helper) {
        Place place = new Place(helper, 13);
        ServerPlayer player = place.player(0, 5);
        place.spawn("aveline");
        List<String> moves = List.of("first", "waltz", "leap");
        int[] moments = {3, 20, 30};
        // Which one it is, what is waited for, and until when.
        int[] at = {0, 0, 0};
        helper.onEachTick(() -> {
            Boss boss = place.boss;
            switch (at[1]) {
                case 0 -> {
                    if (!boss.isArriving() && boss.attacks().castOver(moves.get(at[0])) == null) {
                        at[1] = 1;
                        at[2] = (int) helper.getTick() + moments[at[0]];
                    }
                }
                case 1 -> {
                    if (helper.getTick() >= at[2]) {
                        place.check(MoveDriver.busy(boss), "No move " + moves.get(at[0]));
                        var far = place.spot(0, 5000);
                        player.teleportTo(place.level, far.x, 200, far.z, 0, 0);
                        player.setNoGravity(true);
                        place.level.getChunkSource().move(player);
                        place.force(false);
                        at[1] = 2;
                    }
                }
                case 2 -> {
                    if (boss.isRemoved()) {
                        place.check(!MoveDriver.busy(boss), "She goes on without a world");
                        place.force(true);
                        at[1] = 3;
                    }
                }
                default -> {
                    if (place.level.getEntity(boss.getUUID()) instanceof Boss again
                            && again != boss) {
                        place.check(!MoveDriver.busy(again), "She came back in a move");
                        place.boss = again;
                        // With nobody near she would give up the fight, and the next move with it.
                        var near = place.spot(0, 5);
                        player.setNoGravity(false);
                        player.teleportTo(place.level, near.x, near.y, near.z, 0, 0);
                        place.level.getChunkSource().move(player);
                        at[1] = 0;
                        if (++at[0] == moves.size()) {
                            place.end();
                        }
                    }
                }
            }
        });
    }
}
