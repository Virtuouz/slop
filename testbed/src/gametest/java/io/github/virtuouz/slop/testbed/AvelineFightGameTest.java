package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.core.api.combat.Downed;
import io.github.virtuouz.slop.core.api.combat.MoveDriver;
import io.github.virtuouz.slop.testbed.BossMovesGameTest.Place;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** The first two stages of Aveline's fight, with the combat engine. */
public final class AvelineFightGameTest implements FabricGameTest {
    private static final Set<String> WIDE =
            Set.of(
                    "measure",
                    "waltz",
                    "parting",
                    "fullmoon",
                    "dragged",
                    "quarrel",
                    "raked",
                    "minds",
                    "harvest",
                    "own_measure");

    /** What gets her stuck in her second stage, and what she can do without her claw. */
    private static final Set<String> OPENINGS =
            Set.of("leash", "split", "anchor", "minds", "harvest");

    private static final Set<String> OWN =
            Set.of("anchor", "own_first", "own_answer", "own_measure");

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

    /** Of blows that count as one, such as claw and furrow, only the first. */
    private static final List<Aimed> SECOND =
            List.of(
                    new Aimed("leash", 7, 1),
                    new Aimed("split", 4.8, 2),
                    new Aimed("anchor", 3.3, 1),
                    // Her cut goes over those the hook has brought close.
                    new Aimed("phrase", 4, 3),
                    // The claw is for those who step in, past the cut.
                    new Aimed("wrong", 5.2, 1),
                    new Aimed("dragged", 4.6, 2),
                    // The claw only gets those near her.
                    new Aimed("quarrel", 4.4, 1),
                    new Aimed("raked", 4.9, 1),
                    // So close that claw and furrow both meet them.
                    new Aimed("raked", 1.8, 1),
                    // Both blows are for the only one there.
                    new Aimed("minds", 4.9, 2),
                    new Aimed("harvest", 4.8, 2),
                    new Aimed("own_first", 4.9, 1),
                    new Aimed("own_answer", 4.3, 1),
                    new Aimed("own_measure", 5.2, 1));

    /**
     * Whoever stands still where a move is meant to go is hit by it. Only once by those with
     * several blows: she strides past him, or the next circle is wider.
     */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 2000)
    public void eachMoveMeetsItsTarget(GameTestHelper helper) {
        meets(new Place(helper, 10), MOVES);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 2400)
    public void eachMoveOfHerSecondStageMeetsItsTarget(GameTestHelper helper) {
        meets(new Place(helper, 14), SECOND);
    }

    private static void meets(Place place, List<Aimed> moves) {
        GameTestHelper helper = place.helper;
        ServerPlayer player = place.player(0, 5);
        place.spawn("aveline");
        boolean second = moves == SECOND;
        // Nothing by herself.
        place.boss.attacks().setChance(most -> 0);
        List<String> missed = new ArrayList<>();
        int[] at = {0, -1};
        // How high her head's hitbox gets.
        double[] high = new double[1];
        helper.onEachTick(() -> {
            Boss boss = place.boss;
            if (second) {
                inHerSecond(boss);
            }
            if (boss.isArriving() || boss.isChanging() || second && boss.stage() < 2) {
                return;
            }
            if (second) {
                // Blows that count as one do so by themselves, not because a hit protects a while.
                player.invulnerableTime = 0;
            }
            high[0] = Math.max(high[0], boss.part("head").getY() - boss.getY());
            Aimed now = moves.get(at[0]);
            if (at[1] < 0) {
                MoveDriver.stop(boss);
                boss.moveTo(place.spot(0, 0).x, place.spot(0, 0).y, place.spot(0, 0).z, 0, 0);
                var spot = place.spot(0, now.blocks);
                player.setDeltaMovement(0, 0, 0);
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
                if (second) {
                    player.setHealth(player.getMaxHealth());
                } else if (now.move.equals("leap")) {
                    place.check(high[0] > 3.7, "Her head was only at " + high[0]);
                } else if (!now.move.contains("leap")) {
                    place.check(high[0] < 3.7, "Her head was at " + high[0] + " in " + now.move);
                }
                high[0] = 0;
                if (++at[0] == moves.size()) {
                    place.check(missed.isEmpty(), "Other hits: " + missed);
                    place.end();
                }
            }
        });
    }

    /** Between two thirds and one of her health. */
    private static void inHerSecond(Boss boss) {
        if (!boss.isArriving()) {
            boss.setHealth(boss.getMaxHealth() * 0.6F);
        }
    }

    private static String running(Boss boss) {
        List<String> running = boss.attacks().running();
        return running.isEmpty() ? "" : running.getFirst();
    }

    /** One player, who stands still. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 2000)
    public void sheNeverIdlesAlone(GameTestHelper helper) {
        fights(helper, 20, 1, false);
    }

    /** Four, on all sides of her. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 2000)
    public void sheNeverIdlesAgainstFour(GameTestHelper helper) {
        fights(helper, 30, 4, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 2400)
    public void sheNeverIdlesAloneInHerSecondStage(GameTestHelper helper) {
        fights(helper, 40, 1, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 2400)
    public void sheNeverIdlesAgainstFourInHerSecondStage(GameTestHelper helper) {
        fights(helper, 50, 4, true);
    }

    /** Several at once, each with a luck of its own that is the same in every run. */
    private static void fights(GameTestHelper helper, int number, int count, boolean second) {
        int[] left = {FIGHTS};
        for (int i = 0; i < FIGHTS; i++) {
            fight(
                    helper,
                    number + i,
                    count,
                    second,
                    () -> {
                        if (--left[0] == 0) {
                            helper.succeed();
                        }
                    });
        }
    }

    private static void fight(
            GameTestHelper helper, int number, int count, boolean second, Runnable over) {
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
            if (second) {
                inHerSecond(boss);
                if (boss.isChanging() || boss.stage() < 2) {
                    return;
                }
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
            for (int i = 4; second && i < moves.size(); i++) {
                List<String> four = moves.subList(i - 3, i + 1);
                place.check(four.stream().anyMatch(OPENINGS::contains), "No opening: " + moves);
            }
            for (ServerPlayer player : players) {
                place.check(place.hits(player) > 0, "Somebody was left alone in " + moves);
            }
            done[0] = true;
            place.leave();
            over.run();
        });
    }

    /** In Two Minds she cuts at one, and the claw goes for the one behind her, not the nearest. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 800)
    public void theClawTurnsOnTheOneBehindHer(GameTestHelper helper) {
        Place place = new Place(helper, 18);
        ServerPlayer before = place.player(0, 4.9);
        ServerPlayer beside = place.player(3.3, 1);
        ServerPlayer behind = place.player(0, -4.1);
        place.spawn("aveline");
        place.boss.attacks().setChance(most -> 0);
        int[] at = {-1, 0, 0};
        helper.onEachTick(() -> {
            Boss boss = place.boss;
            inHerSecond(boss);
            place.players.forEach(player -> player.setHealth(player.getMaxHealth()));
            if (boss.isArriving() || boss.isChanging() || boss.stage() < 2) {
                return;
            }
            if (at[0] < 0) {
                MoveDriver.stop(boss);
                boss.setTarget(before);
                boss.moveTo(place.spot(0, 0).x, place.spot(0, 0).y, place.spot(0, 0).z, 0, 0);
                place.hits.clear();
                String refused = boss.attacks().castOver("minds");
                place.check(refused == null, "minds: " + refused);
                at[0] = (int) helper.getTick();
            } else if (helper.getTick() == at[0] + 18) {
                at[1] = place.hits(before);
                at[2] = place.hits(beside);
                place.check(place.hits(behind) == 0, "Her cut gets the one behind her");
            } else if (helper.getTick() == at[0] + 40) {
                place.check(at[1] == 1 && place.hits(before) == 1, "Before: " + at[1]);
                place.check(place.hits(behind) == 1, "Behind: " + place.hits(behind));
                place.check(place.hits(beside) == at[2], "The claw goes for the one beside her");
                place.end();
            }
        });
    }

    /** The hook takes whom it meets along, but not through a wall, over an edge or on the floor. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1200)
    public void theHookHaulsThemIn(GameTestHelper helper) {
        Place place = new Place(helper, 15);
        // Out of reach over their head, so that she turns that way.
        ServerPlayer player = place.player(0, 4);
        player.teleportTo(place.level, player.getX(), player.getY() + 7, player.getZ(), 0, 0);
        player.setNoGravity(true);
        Mob free = hooked(place);
        place.spawn("aveline");
        place.boss.attacks().setChance(most -> 0);
        // What stands in the way: nothing, a wall, a gap in the floor.
        List<String> ways = List.of("free", "wall", "gap");
        int[] at = {0, -1};
        helper.onEachTick(() -> {
            Boss boss = place.boss;
            inHerSecond(boss);
            if (boss.isArriving() || boss.isChanging() || boss.stage() < 2) {
                return;
            }
            String way = ways.get(at[0]);
            if (at[1] < 0) {
                MoveDriver.stop(boss);
                boss.moveTo(place.spot(0, 0).x, place.spot(0, 0).y, place.spot(0, 0).z, 0, 0);
                var spot = place.spot(0, 4.5);
                free.setHealth(free.getMaxHealth());
                free.setDeltaMovement(0, 0, 0);
                free.teleportTo(spot.x, spot.y, spot.z);
                for (int x = -1; x <= 1; x++) {
                    BlockPos pos = place.floor.offset(x, 0, 3);
                    BlockState wall = Blocks.BEDROCK.defaultBlockState();
                    place.level.setBlockAndUpdate(
                            pos, way.equals("gap") ? Blocks.AIR.defaultBlockState() : wall);
                    place.level.setBlockAndUpdate(
                            pos.above(),
                            way.equals("wall") ? wall : Blocks.AIR.defaultBlockState());
                }
                String refused = boss.attacks().castOver("phrase");
                place.check(refused == null, "phrase: " + refused);
                at[1] = (int) helper.getTick();
            } else if (helper.getTick() == at[1] + 27) {
                double left = free.getZ() - place.spot(0, 0).z;
                String now = way + ": " + left + " blocks ahead of her";
                if (way.equals("free")) {
                    place.check(left < 2.8, now);
                } else {
                    // Beyond the wall or the edge, and not in either.
                    place.check(left > (way.equals("wall") ? 4.2 : 3.2) && free.onGround(), now);
                }
                at[1] = -1;
                if (++at[0] == ways.size()) {
                    free.discard();
                    place.end();
                }
            }
        });
    }

    private static Mob hooked(Place place) {
        Mob mob = EntityType.HUSK.create(place.level);
        mob.removeAllGoals(goal -> true);
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        mob.setHealth(1000);
        var spot = place.spot(0, 4.5);
        mob.moveTo(spot.x, spot.y, spot.z, 0, 0);
        place.level.addFreshEntity(mob);
        return mob;
    }

    /** Whom the hook brings down it lets go of. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 800)
    public void theHookLetsGoOfTheDowned(GameTestHelper helper) {
        Place place = new Place(helper, 17);
        ServerPlayer player = place.player(0, 4.5);
        place.spawn("aveline");
        place.boss.attacks().setChance(most -> 0);
        int[] at = {0, -1};
        // How fast they were hauled towards her at most.
        double[] hauled = new double[1];
        helper.onEachTick(() -> {
            Boss boss = place.boss;
            inHerSecond(boss);
            if (boss.isArriving() || boss.isChanging() || boss.stage() < 2) {
                return;
            }
            if (at[1] < 0) {
                MoveDriver.stop(boss);
                player.setHealth(at[0] == 0 ? player.getMaxHealth() : 1);
                player.setDeltaMovement(0, 0, 0);
                hauled[0] = 0;
                String refused = boss.attacks().castOver("phrase");
                place.check(refused == null, "phrase: " + refused);
                at[1] = (int) helper.getTick();
                return;
            }
            hauled[0] = Math.max(hauled[0], -player.getDeltaMovement().z);
            if (helper.getTick() == at[1] + 26) {
                place.check(Downed.is(player) == (at[0] == 1), "Down: " + Downed.is(player));
                place.check(hauled[0] > 0.1 == (at[0] == 0), at[0] + " hauled " + hauled[0]);
                at[1] = -1;
                if (++at[0] == 2) {
                    place.end();
                }
            }
        });
    }

    /** Whoever hits her claw while the scythe is stuck has her fight without it for a while. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1200)
    public void aHitOnHerClawFreesHerArm(GameTestHelper helper) {
        Place place = new Place(helper, 16);
        ServerPlayer player = place.player(0, 4.8);
        place.spawn("aveline");
        place.boss.attacks().setChance(new Random(7)::nextInt);
        List<String> after = new ArrayList<>();
        // The part that is hit, and when the scythe got stuck.
        int[] at = {0, -1, 0};
        helper.onEachTick(() -> {
            Boss boss = place.boss;
            inHerSecond(boss);
            player.setHealth(player.getMaxHealth());
            if (boss.isArriving() || boss.isChanging() || boss.stage() < 2) {
                return;
            }
            int now = (int) helper.getTick();
            if (at[1] < 0) {
                MoveDriver.stop(boss);
                String refused = boss.attacks().castOver("split");
                place.check(refused == null, "split: " + refused);
                at[1] = now;
                after.clear();
            } else if (now == at[1] + 15 && at[0] == 1) {
                // Too early: nothing is stuck yet.
                hit(boss, "claw", player);
            } else if (now == at[1] + 40) {
                hit(boss, at[0] == 2 ? "claw" : "head", player);
            } else if (!running(boss).equals("split")) {
                String name = running(boss);
                if (!name.isEmpty() && (after.isEmpty() || !after.getLast().equals(name))) {
                    after.add(name);
                }
                // The scythe is free after 56 ticks, and her arm for 7 seconds from then on.
                if (now < at[1] + 56 + 135) {
                    return;
                }
                boolean own = OWN.containsAll(after);
                place.check(after.size() > 2, "Only " + after);
                place.check(own == (at[0] == 2), "Hit " + at[0] + ": " + after);
                at[1] = -1;
                if (++at[0] == 3) {
                    place.end();
                }
            }
        });
    }

    private static void hit(Boss boss, String part, ServerPlayer player) {
        boss.part(part).hurt(player.damageSources().playerAttack(player), 5);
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
                    // A step into a chunk that is still on its way would take her out of the world.
                    if (!boss.isArriving()
                            && place.isLoaded()
                            && boss.attacks().castOver(moves.get(at[0])) == null) {
                        at[1] = 1;
                        at[2] = (int) helper.getTick() + moments[at[0]];
                    }
                }
                case 1 -> {
                    if (helper.getTick() >= at[2]) {
                        place.check(
                                MoveDriver.busy(boss),
                                "No move "
                                        + moves.get(at[0])
                                        + ", removed: "
                                        + boss.getRemovalReason()
                                        + ", does "
                                        + boss.attacks().running()
                                        + boss.attacks().describe());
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
                        // She had chased the player off the floor and out of the chunks that are
                        // held here. A step back from their edge would unload her once more.
                        var middle = place.spot(0, 0);
                        again.moveTo(middle.x, middle.y, middle.z, 0, 0);
                        player.setHealth(player.getMaxHealth());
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
