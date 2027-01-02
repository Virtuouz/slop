package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.core.api.combat.Downed;
import io.github.virtuouz.slop.core.api.combat.MoveDriver;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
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

/** Aveline's fight, with the combat engine. */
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
                    "own_measure",
                    "pass",
                    "pendulum",
                    "bows",
                    "halo",
                    "ring",
                    "shears");

    /** What gets her stuck after her first stage, and what she can do without her claw. */
    private static final Set<String> OPENINGS =
            Set.of("leash", "split", "anchor", "minds", "harvest", "hang", "plunge");

    private static final Set<String> OWN =
            Set.of("anchor", "own_first", "own_answer", "own_measure");

    private static final int FIGHTS = 6;
    private static final double LONGEST = 13.4;
    private static final double LONGEST_THROW = 19.4;

    /** A move, how far away its blade is meant to meet somebody, and how often. */
    record Aimed(String move, double blocks, int hits) {}

    static final List<Aimed> MOVES =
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
    static final List<Aimed> SECOND =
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

    private static final List<Aimed> THIRD =
            List.of(
                    new Aimed("row", 8.4, 2),
                    // On its way back it passes beside them.
                    new Aimed("throw", 11.4, 1),
                    new Aimed("ring", 5.2, 2),
                    new Aimed("shears", 11.4, 2),
                    new Aimed("fall", 11.5, 1),
                    new Aimed("hang", 11.5, 2),
                    new Aimed("hook", 11.4, 1),
                    new Aimed("plunge", 8.6, 1),
                    new Aimed("pass", 8, 2),
                    new Aimed("pendulum", 8, 2),
                    // The far bow is for them, the near one for those before them.
                    new Aimed("bows", 8, 1),
                    new Aimed("halo", 5.5, 2));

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

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 2400)
    public void eachMoveOfHerLastStageMeetsItsTarget(GameTestHelper helper) {
        meets(new Place(helper, 19), THIRD);
    }

    private static void meets(Place place, List<Aimed> moves) {
        GameTestHelper helper = place.helper;
        ServerPlayer player = place.player(0, 5);
        // Test the standing hit volumes even after Split. Grounded falls have their own suite.
        player.getAbilities().flying = true;
        place.spawn("aveline");
        int stage = moves == MOVES ? 1 : moves == SECOND ? 2 : 3;
        // Nothing by herself.
        place.boss.attacks().setChance(most -> 0);
        List<String> missed = new ArrayList<>();
        int[] at = {0, -1};
        // How high her head's hitbox gets.
        double[] high = new double[1];
        helper.onEachTick(() -> {
            Boss boss = place.boss;
            if (!isIn(stage, boss)) {
                return;
            }
            if (stage > 1) {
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
                if (stage > 1) {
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

    static void inHerSecond(Boss boss) {
        isIn(2, boss);
    }

    /** Whether she fights in that stage. Holds her there, and sends her on if she isn't yet. */
    private static boolean isIn(int stage, Boss boss) {
        if (stage > 1 && !boss.isArriving()) {
            boss.setHealth(boss.getMaxHealth() * (stage == 2 ? 0.6F : 0.3F));
        }
        return !boss.isArriving() && !boss.isChanging() && (stage == 1 || boss.stage() >= stage);
    }

    static String running(Boss boss) {
        List<String> running = boss.attacks().running();
        return running.isEmpty() ? "" : running.getFirst();
    }

    /** One player, who stands still. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 2000)
    public void sheNeverIdlesAlone(GameTestHelper helper) {
        fights(helper, 20, 1, 1);
    }

    /** Four, on all sides of her. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 2000)
    public void sheNeverIdlesAgainstFour(GameTestHelper helper) {
        fights(helper, 30, 4, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 2400)
    public void sheNeverIdlesAloneInHerSecondStage(GameTestHelper helper) {
        fights(helper, 40, 1, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 2400)
    public void sheNeverIdlesAgainstFourInHerSecondStage(GameTestHelper helper) {
        fights(helper, 50, 4, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 2600)
    public void sheNeverIdlesAloneInHerLastStage(GameTestHelper helper) {
        fights(helper, 60, 1, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 2600)
    public void sheNeverIdlesAgainstFourInHerLastStage(GameTestHelper helper) {
        fights(helper, 70, 4, 3);
    }

    /** Several at once, each with a luck of its own that is the same in every run. */
    private static void fights(GameTestHelper helper, int number, int count, int stage) {
        int[] left = {FIGHTS};
        for (int i = 0; i < FIGHTS; i++) {
            fight(
                    helper,
                    number + i,
                    count,
                    stage,
                    () -> {
                        if (--left[0] == 0) {
                            helper.succeed();
                        }
                    });
        }
    }

    private static void fight(
            GameTestHelper helper, int number, int count, int stage, Runnable over) {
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
            if (done[0] || boss.isRemoved() || !isIn(stage, boss)) {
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
            boolean far =
                    boss.getTarget() != null
                            && boss.distanceTo(boss.getTarget())
                                    > (stage == 3 ? LONGEST_THROW : LONGEST);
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
                long many = moves.subList(i - 2, i + 1).stream().filter(WIDE::contains).count();
                // Out of reach of all wide ones but the last she leaps, and the rule waits.
                boolean leapt = moves.subList(i - 2, i + 1).contains("long_leap");
                wide += leapt || many >= (count > 2 ? 2 : 1) ? 0 : 1;
                place.check(!moves.get(i).equals(moves.get(i - 1)), "Twice: " + moves);
            }
            place.check(wide == 0, "Too few wide moves: " + moves);
            // With several, wide ones may have to come first, and few in the air are both.
            int of = stage == 3 && count > 2 ? 6 : 4;
            for (int i = of; stage > 1 && i < moves.size(); i++) {
                List<String> some = moves.subList(i - of + 1, i + 1);
                place.check(some.stream().anyMatch(OPENINGS::contains), "No opening: " + moves);
            }
            for (ServerPlayer player : players) {
                place.check(place.hits(player) > 0, "Somebody was left alone in " + moves);
            }
            done[0] = true;
            place.leave();
            over.run();
        });
    }

    /** Out and back it hurts whom it meets, but on each way only once. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 800)
    public void theThrownScytheComesBack(GameTestHelper helper) {
        Place place = new Place(helper, 100);
        ServerPlayer target = place.player(0, 11.4);
        ServerPlayer between = place.player(1, 10);
        place.spawn("aveline");
        place.boss.attacks().setChance(most -> 0);
        int[] at = {-1, 0};
        helper.onEachTick(() -> {
            Boss boss = place.boss;
            place.players.forEach(player -> player.setHealth(player.getMaxHealth()));
            if (!isIn(3, boss)) {
                return;
            }
            place.players.forEach(player -> player.invulnerableTime = 0);
            int now = (int) helper.getTick();
            if (at[0] < 0) {
                MoveDriver.stop(boss);
                boss.setTarget(target);
                boss.moveTo(place.spot(0, 0).x, place.spot(0, 0).y, place.spot(0, 0).z, 0, 0);
                place.hits.clear();
                String refused = boss.attacks().castOver("throw");
                place.check(refused == null, "throw: " + refused);
                at[0] = now;
            } else if (now == at[0] + 28) {
                at[1] = place.hits(between);
            } else if (now == at[0] + 37) {
                place.check(place.hits(target) == 1, "Target: " + place.hits(target));
                place.check(at[1] == 1, "On its way out: " + at[1]);
                place.check(place.hits(between) == 2, "Both ways: " + place.hits(between));
                place.end();
            }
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
            place.players.forEach(player -> player.setHealth(player.getMaxHealth()));
            if (!isIn(2, boss)) {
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
            if (!isIn(2, boss)) {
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
        // A tier could make it heavier, or blink away.
        AffixedMobs.assign(mob, Tier.NONE, List.of(), false);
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
            if (!isIn(2, boss)) {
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
        // The tester must be free to strike the stuck claw during Split.
        player.getAbilities().flying = true;
        place.spawn("aveline");
        place.boss.attacks().setChance(new Random(7)::nextInt);
        List<String> after = new ArrayList<>();
        // The part that is hit, and when the scythe got stuck.
        int[] at = {0, -1, 0};
        helper.onEachTick(() -> {
            Boss boss = place.boss;
            player.setHealth(player.getMaxHealth());
            if (!isIn(2, boss)) {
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

    /** A third of her health is left in the middle of a move, whichever it is. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1200)
    public void whateverSheDoesSheRisesAtOnce(GameTestHelper helper) {
        // Each while the blade or the claw strikes, and some while it is stuck.
        List<Moment> moments =
                List.of(
                        new Moment("leash", 14),
                        new Moment("leash", 30),
                        new Moment("split", 40),
                        new Moment("anchor", 30),
                        new Moment("phrase", 24),
                        new Moment("wrong", 16),
                        new Moment("quarrel", 24),
                        new Moment("raked", 24),
                        new Moment("minds", 26),
                        new Moment("own_first", 15));
        endings(
                helper,
                80,
                2,
                moments,
                (place, began) -> {
                    Boss boss = place.boss;
                    int age = (int) helper.getTick() - began;
                    if (age == 0) {
                        boss.setHealth(boss.getMaxHealth() * 0.3F);
                        place.hits.clear();
                        return false;
                    }
                    if (age > 1 && boss.isChanging()) {
                        place.check(!MoveDriver.busy(boss), "The move goes on as she rises");
                        place.check(running(boss).isEmpty(), "The attack goes on as she rises");
                        // One blow may still have fallen before she noticed.
                        place.check(place.hits.size() <= 1, "She strikes as she rises");
                    }
                    if (age < 60) {
                        place.check(age < 2 || boss.isChanging(), "She doesn't rise at once");
                        return false;
                    }
                    if (boss.isChanging() || !MoveDriver.busy(boss)) {
                        place.check(age < 160, "She does nothing in the air");
                        return false;
                    }
                    place.check(boss.stage() == 3, "Her stage is " + boss.stage());
                    return true;
                });
    }

    /** Killed while the scythe flies, turns round her or is stuck. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1200)
    public void theScytheFallsWithHer(GameTestHelper helper) {
        List<Moment> moments =
                List.of(
                        new Moment("throw", 20),
                        new Moment("ring", 25),
                        new Moment("shears", 28),
                        new Moment("hang", 35),
                        new Moment("bows", 20));
        endings(
                helper,
                90,
                3,
                moments,
                (place, began) -> {
                    Boss boss = place.boss;
                    int age = (int) helper.getTick() - began;
                    if (age == 0) {
                        boss.hurt(boss.damageSources().genericKill(), Float.MAX_VALUE);
                        place.check(boss.isDeadOrDying(), "She lives");
                        place.hits.clear();
                        return false;
                    }
                    place.check(age < 2 || !MoveDriver.busy(boss), "The scythe flies on");
                    place.check(place.hits.isEmpty(), "The scythe hurts without her");
                    return age > 60;
                });
    }

    /** All players leave while the scythe is on its way. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1200)
    public void theScytheComesBackThoughNobodyIsLeft(GameTestHelper helper) {
        endings(
                helper,
                96,
                3,
                List.of(new Moment("throw", 20), new Moment("ring", 25)),
                (place, began) -> {
                    int age = (int) helper.getTick() - began;
                    if (age == 0) {
                        place.players.forEach(
                                player -> place.level.getServer().getPlayerList().remove(player));
                        place.players.clear();
                    }
                    place.check(age < 60 || !MoveDriver.busy(place.boss), "She fights nobody");
                    place.check(place.boss.isAlive(), "She is gone");
                    return age > 60;
                });
    }

    private record Moment(String move, int tick) {}

    /** What follows once a moment has come, tick by tick, until it says that it is over. */
    private interface Ending {
        boolean isOver(Place place, int began);
    }

    /** One after another in places of their own, each broken off in the middle of a move. */
    private static void endings(
            GameTestHelper helper, int number, int stage, List<Moment> moments, Ending ending) {
        int[] left = {moments.size()};
        for (int i = 0; i < moments.size(); i++) {
            Moment moment = moments.get(i);
            Place place = new Place(helper, number + i);
            place.player(0, 5);
            place.spawn("aveline");
            place.boss.attacks().setChance(new Random(number + i)::nextInt);
            // When the move began, and when it was broken off.
            int[] at = {-1, -1};
            boolean[] over = new boolean[1];
            helper.onEachTick(() -> {
                int now = (int) helper.getTick();
                if (over[0]) {
                    return;
                }
                place.players.forEach(player -> player.setHealth(player.getMaxHealth()));
                if (at[0] < 0) {
                    if (isIn(stage, place.boss)) {
                        MoveDriver.stop(place.boss);
                        String refused = place.boss.attacks().castOver(moment.move);
                        place.check(refused == null, moment + ": " + refused);
                        at[0] = now;
                    }
                    return;
                }
                if (at[1] < 0 && now >= at[0] + moment.tick) {
                    place.check(MoveDriver.busy(place.boss), "It was over before " + moment);
                    at[1] = now;
                }
                if (at[1] >= 0 && ending.isOver(place, at[1])) {
                    over[0] = true;
                    place.leave();
                    if (--left[0] == 0) {
                        helper.succeed();
                    }
                }
            });
        }
    }

    /**
     * Her own moves, each at a moment of its own: nothing may be read or moved as her chunk goes.
     */
    @GameTest(template = EMPTY_STRUCTURE, batch = "aveline_unload", timeoutTicks = 4000)
    public void herChunkUnloadsInTheMiddleOfAMove(GameTestHelper helper) {
        Place place = new Place(helper, 13);
        ServerPlayer player = place.player(0, 5);
        place.spawn("aveline");
        List<String> moves = List.of("first", "waltz", "leap", "throw", "hang");
        int[] moments = {3, 20, 30, 24, 40};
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
