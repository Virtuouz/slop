package io.github.virtuouz.slop.combat.impl.move.travel;

import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.move.End;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Stand;
import io.github.virtuouz.slop.combat.impl.move.net.EndMessage;
import io.github.virtuouz.slop.combat.impl.move.net.InputMessage;
import io.github.virtuouz.slop.combat.impl.move.net.InputMessage.Kind;
import io.github.virtuouz.slop.combat.impl.move.net.RunMessage;
import io.github.virtuouz.slop.core.api.combat.Held;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Messages that are forged, repeated, late or missing, and who may send them. */
public final class MoveNetGameTest implements FabricGameTest {
    private static final Vec3 START = new Vec3(3.5, 2, 1);
    private static final Line.Script NOTHING = (line, tick) -> {};
    private static final Set<UUID> HELD = new HashSet<>();

    static {
        Held.when(player -> HELD.contains(player.getUUID()));
    }

    private static void floor(GameTestHelper helper) {
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
            }
        }
    }

    private static Line line(GameTestHelper helper, Line.Script script) {
        floor(helper);
        return new Line(helper, START, 0, false, script);
    }

    private static InputMessage press(int number) {
        return new InputMessage(number, Kind.PRESS, 0);
    }

    /** What the engine was given, and what it did with it. */
    private static final class Engine {
        final List<Integer> got = new ArrayList<>();

        boolean read(Line line, InputMessage message) {
            return Inbox.read(
                    line.player,
                    message,
                    (player, given) -> {
                        got.add(given.number());
                        return true;
                    });
        }
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void eachMessageCountsOnceAndInOrder(GameTestHelper helper) {
        Line line = line(helper, NOTHING);
        Engine engine = new Engine();
        for (int number : new int[] {1, 1, 2, 5, 4, 3, 5, 0, -7, Integer.MIN_VALUE, 6}) {
            engine.read(line, press(number));
        }
        line.close();
        helper.assertTrue(engine.got.equals(List.of(1, 2, 5, 6)), "It got " + engine.got);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aFloodIsDroppedUnread(GameTestHelper helper) {
        Line line = line(helper, NOTHING);
        Engine engine = new Engine();
        for (int i = 1; i <= 5000; i++) {
            engine.read(line, press(i));
        }
        int first = engine.got.size();
        helper.runAfterDelay(
                21,
                () -> {
                    boolean again = engine.read(line, press(5001));
                    line.close();
                    helper.assertTrue(first == Inbox.MOST, first + " were read");
                    helper.assertTrue(again, "A second later they still aren't");
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void whoMayNotActIsRefused(GameTestHelper helper) {
        Line line = line(helper, NOTHING);
        Engine engine = new Engine();
        List<String> wrong = new ArrayList<>();
        int number = 0;
        HELD.add(line.player.getUUID());
        if (engine.read(line, press(++number))) {
            wrong.add("held");
        }
        HELD.remove(line.player.getUUID());
        line.player.setGameMode(GameType.SPECTATOR);
        if (engine.read(line, press(++number))) {
            wrong.add("spectator");
        }
        line.player.setGameMode(GameType.SURVIVAL);
        if (engine.read(line, new InputMessage(++number, Kind.PRESS, 9))
                || engine.read(line, new InputMessage(++number, Kind.PRESS, -1))) {
            wrong.add("keys that don't exist");
        }
        if (!engine.read(line, press(++number))) {
            wrong.add("one who may is refused");
        }
        line.player.setHealth(0);
        if (engine.read(line, press(++number))) {
            wrong.add("dead");
        }
        line.player.setHealth(20);
        List<EndMessage> told = line.ended();
        line.close();
        helper.assertTrue(wrong.isEmpty(), "Wrong: " + wrong);
        helper.assertTrue(
                told.stream().allMatch(end -> end.end() == End.REFUSED)
                        && told.stream()
                                .map(EndMessage::answered)
                                .toList()
                                .equals(List.of(1, 2, 3, 4, 6)),
                "Told: " + told);
        helper.succeed();
    }

    /** The player's game began something that the server never did. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void aRefusedMoveEndsInTheirOwnGameToo(GameTestHelper helper) {
        Line line =
                line(
                        helper,
                        (l, tick) -> {
                            if (tick == 2) {
                                HELD.add(l.player.getUUID());
                                l.press();
                            }
                        });
        helper.runAfterDelay(
                12,
                () -> {
                    HELD.remove(line.player.getUUID());
                    boolean over = line.own.run() == null;
                    double apart = line.apart();
                    line.close();
                    helper.assertTrue(over, "It goes on");
                    helper.assertTrue(apart < 0.01, apart + " apart");
                    helper.succeed();
                });
    }

    /** Not a word comes back, such as from an engine that lost the message. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void anAnswerThatNeverComesEndsItToo(GameTestHelper helper) {
        Line line = line(helper, NOTHING);
        helper.runAfterDelay(
                3,
                () ->
                        line.own.press(
                                Graph.Input.LIGHT,
                                Steering.NONE,
                                99,
                                0,
                                () -> Optional.of(line.ask(Steering.NONE))));
        helper.runAfterDelay(
                60,
                () -> {
                    boolean over = line.own.run() == null;
                    double apart = line.apart();
                    line.close();
                    helper.assertTrue(over && apart < 0.12, "It goes on, " + apart + " apart");
                    helper.succeed();
                });
    }

    /** A tap is settled only as the key is let go. If nothing comes of it, that is said too. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void aRefusedTapIsAnswered(GameTestHelper helper) {
        Line line = line(helper, NOTHING);
        Inbox.read(line.player, new InputMessage(1, Kind.RELEASE, 0), (player, given) -> false);
        List<EndMessage> told = line.ended();
        line.close();
        helper.assertTrue(
                told.size() == 1
                        && told.getFirst().end() == End.REFUSED
                        && told.getFirst().answered() == 1,
                "Told: " + told);
        helper.succeed();
    }

    /** Who clicks as a roll ends begins when it is over, not in the middle of it. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void aPressWaitsUntilTheHandsAreFree(GameTestHelper helper) {
        Line line = line(helper, NOTHING);
        long[] free = {0};
        helper.runAfterDelay(
                3,
                () -> {
                    free[0] = line.now() + 5;
                    line.own.press(
                            Graph.Input.LIGHT,
                            Steering.NONE,
                            1,
                            free[0],
                            () -> Optional.of(line.ask(Steering.NONE)));
                    helper.assertTrue(line.own.run() == null, "It begins at once");
                });
        helper.runAfterDelay(
                12,
                () -> {
                    Run run = line.own.run();
                    line.close();
                    helper.assertTrue(run != null, "It never begins");
                    helper.assertTrue(run.start() == free[0], run.start() + ", not at " + free[0]);
                    helper.succeed();
                });
    }

    /** The server refuses a roll that called a move off: that one still runs there, so here too. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void aRefusedRollGivesTheMoveBack(GameTestHelper helper) {
        Line line = line(helper, Line.phrase(tick -> Vec3.ZERO));
        helper.runAfterDelay(
                9,
                () -> {
                    Run run = line.own.run();
                    helper.assertTrue(run != null, "Nothing runs");
                    line.own.roll();
                    helper.assertTrue(line.own.run() == null, "The roll doesn't end it");
                    line.own.rollRefused();
                    Run again = line.own.run();
                    line.own.rollRefused();
                    line.close();
                    helper.assertTrue(again == run, "It doesn't go on, but " + again);
                    helper.succeed();
                });
    }

    private static RunMessage with(RunMessage m, ResourceLocation move, String node, Vec3 feet) {
        return new RunMessage(
                m.entity(),
                m.answered(),
                m.action(),
                move,
                node,
                m.way(),
                m.steered(),
                m.age(),
                m.before(),
                m.behind(),
                m.speed(),
                m.mainLength(),
                m.offLength(),
                m.mirrored(),
                m.locked(),
                m.held(),
                m.far(),
                new Stand(feet, m.at().yaw(), m.at().pitch()),
                feet,
                m.entry(),
                m.joined());
    }

    /** Nothing a broken server or another mod sends puts the body nowhere. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void whatMakesNoSenseMovesNobody(GameTestHelper helper) {
        Line line = line(helper, Line.phrase(tick -> Vec3.ZERO));
        helper.runAfterDelay(
                20,
                () -> {
                    Run run = line.own.run();
                    RunMessage last = line.runs.getLast();
                    Vec3 feet = last.at().feet();
                    ResourceLocation nowhere = ResourceLocation.parse("slop_combat_test:nowhere");
                    for (Vec3 bad :
                            List.of(
                                    new Vec3(Double.NaN, 0, 0),
                                    new Vec3(0, Double.POSITIVE_INFINITY, 0),
                                    new Vec3(1.0E300, 0, 0),
                                    new Vec3(3.0E7, 0, 3.0E7))) {
                        line.own.told(with(last, last.move(), last.node(), bad));
                        helper.assertTrue(
                                line.own.difference().equals(Vec3.ZERO),
                                bad + " moves it by " + line.own.difference());
                    }
                    // Late, repeated and about somebody's older action.
                    line.own.told(line.runs.getFirst());
                    line.own.told(new EndMessage(1, 0, run.action() - 1, End.STOPPED));
                    line.own.told(new EndMessage(1, 0, run.action() + 1, End.REFUSED));
                    boolean goesOn = line.own.run() == run;
                    line.own.told(with(last, nowhere, "none", feet));
                    line.close();
                    helper.assertTrue(goesOn, "It runs " + line.own.run());
                    helper.succeed();
                });
    }

    /** Not a word of where they are: the server goes the whole way by itself. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void theServerNeedsNobodysWordForAStep(GameTestHelper helper) {
        Line line = line(helper, Line.phrase(tick -> Vec3.ZERO));
        line.mute = true;
        helper.runAfterDelay(
                50,
                () -> {
                    Vec3 went = line.player.position().subtract(helper.absoluteVec(START));
                    line.close();
                    helper.assertTrue(Math.abs(went.z - 3.5) < 0.02, "It went " + went);
                    helper.succeed();
                });
    }

    /** In the middle of a step their game says that they are already behind the enemy. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void nobodySteersAStepWithForgedPlaces(GameTestHelper helper) {
        List<Double> places = new ArrayList<>();
        Line line =
                line(
                        helper,
                        (l, tick) -> {
                            if (tick == 5) {
                                l.press();
                            }
                            if (tick == 9 || tick == 10) {
                                Vec3 far = l.player.position().add(0, 0, 4);
                                l.send(
                                        new ServerboundMovePlayerPacket.Pos(
                                                far.x, far.y, far.z, true));
                            }
                        });
        for (int i = 0; i < 14; i++) {
            helper.runAfterDelay(i, () -> places.add(line.player.getZ()));
        }
        helper.runAfterDelay(
                14,
                () -> {
                    line.close();
                    double most = 0;
                    for (int i = 1; i < places.size(); i++) {
                        most = Math.max(most, places.get(i) - places.get(i - 1));
                    }
                    // The step itself does 0.3 blocks in a tick.
                    helper.assertTrue(most < 0.32, "It jumped by " + most);
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void wordsWithoutSenseAreLeftToTheGame(GameTestHelper helper) {
        Line line = line(helper, Line.phrase(tick -> Vec3.ZERO));
        helper.runAfterDelay(
                9,
                () -> {
                    var nan = new ServerboundMovePlayerPacket.Pos(Double.NaN, 0, 0, true);
                    var fine = new ServerboundMovePlayerPacket.Pos(1, 2, 3, true);
                    boolean kept = Walk.hears(line.player, nan) == nan;
                    boolean taken = Walk.hears(line.player, fine) != fine;
                    line.close();
                    helper.assertTrue(taken, "No step has them");
                    helper.assertTrue(kept, "The game never hears of it and kicks nobody");
                    helper.succeed();
                });
    }

    /** A blow that throws the player back counts more than the step. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void aKnockbackEndsTheStep(GameTestHelper helper) {
        Line line =
                line(
                        helper,
                        (l, tick) -> {
                            if (tick == 5) {
                                l.press();
                            }
                        });
        helper.runAfterDelay(
                10,
                () -> {
                    line.player.setDeltaMovement(0, 0.2, -0.4);
                    line.player.hurtMarked = true;
                });
        helper.runAfterDelay(
                40,
                () -> {
                    double went = line.player.getZ() - helper.absoluteVec(START).z;
                    double apart = line.apart();
                    int back = line.teleports;
                    line.close();
                    helper.assertTrue(went < 0.6, "It went " + went);
                    helper.assertTrue(apart < 0.12 && back == 0, apart + " apart, " + back);
                    helper.succeed();
                });
    }

    /** Somebody comes into view in the middle of a leap. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void whoComesLateSeesTheRunningMove(GameTestHelper helper) {
        Line line = line(helper, Line.phrase(tick -> Vec3.ZERO));
        line.leaps = true;
        Line viewer = new Line(helper, START.add(2, 0, 0), 0, false, NOTHING);
        viewer.pause();
        Vec3 here = viewer.player.position();
        viewer.player.teleportTo(helper.getLevel(), here.x + 400, here.y, here.z, 0, 0);
        List<String> order = new ArrayList<>();
        for (int i = 1; i < 17; i++) {
            helper.runAfterDelay(i, () -> order.addAll(viewer.drain()));
        }
        helper.runAfterDelay(
                8,
                () -> {
                    helper.assertTrue(line.own.run() != null, "Nothing runs");
                    helper.assertTrue(
                            viewer.runs.stream()
                                    .noneMatch(run -> run.entity() == line.player.getId()),
                            "Told from afar: " + viewer.runs);
                    viewer.player.teleportTo(helper.getLevel(), here.x, here.y, here.z, 0, 0);
                });
        helper.runAfterDelay(
                16,
                () -> {
                    int id = line.player.getId();
                    // Those of other tests are in sight too.
                    List<RunMessage> runs =
                            viewer.runs.stream().filter(run -> run.entity() == id).toList();
                    line.close();
                    viewer.close();
                    helper.assertTrue(!runs.isEmpty(), "Told nothing, only " + order);
                    RunMessage told = runs.getFirst();
                    helper.assertTrue(
                            told.action() == 1 && told.node().equals("vault") && told.age() >= 2,
                            "Told: " + told);
                    helper.assertTrue(
                            order.contains("body " + id)
                                    && order.lastIndexOf("body " + id) < order.indexOf("run " + id),
                            "In this order: " + order);
                    helper.succeed();
                });
    }

    private static boolean touch(AABB a, AABB b) {
        return a.minX < b.maxX && b.minX < a.maxX && a.minZ < b.maxZ && b.minZ < a.maxZ;
    }

    private static void leaps(GameTestHelper helper, Vec3 other, int comes, double least) {
        floor(helper);
        Mob husk = helper.spawnWithNoFreeWill(EntityType.HUSK, other);
        husk.setNoAi(true);
        husk.setSilent(true);
        Vec3 spot = helper.absoluteVec(START.add(0, 0, 3));
        Line line = new Line(helper, START, 2, false, Line.phrase(tick -> Vec3.ZERO));
        line.leaps = true;
        line.others = List.of(husk);
        int[] tick = {0};
        line.world =
                () -> {
                    // From the side to the very place, and then it stays.
                    if (++tick[0] >= comes && husk.getX() < spot.x - 0.05) {
                        husk.setPos(husk.getX() + 0.25, husk.getY(), husk.getZ());
                    }
                };
        helper.runAfterDelay(
                50,
                () -> {
                    AABB there = husk.getBoundingBox();
                    Entity[] both = {line.player, line.twin};
                    double went = line.player.getZ() - helper.absoluteVec(START).z;
                    boolean landed = line.runs.stream().anyMatch(r -> r.node().equals("down"));
                    line.close();
                    husk.discard();
                    helper.assertTrue(landed, "It never landed: " + line.runs);
                    for (Entity body : both) {
                        helper.assertTrue(
                                !touch(body.getBoundingBox(), there),
                                body.getBoundingBox() + " stands in " + there);
                    }
                    helper.assertTrue(went > least, "It went " + went);
                    helper.assertTrue(line.apart() < 0.12, line.apart() + " apart");
                    helper.assertTrue(line.teleports == 0, line.teleports + " put back");
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aLeapGoesItsWay(GameTestHelper helper) {
        leaps(helper, new Vec3(0.5, 2, 6.5), 1000, 2.98);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aLeapLandsBeforeWhoStandsThere(GameTestHelper helper) {
        leaps(helper, new Vec3(3.5, 2, 4), 1000, 1.5);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aLeapLandsBesideWhoHasJustCome(GameTestHelper helper) {
        leaps(helper, new Vec3(1.5, 2, 4), 6, 1.5);
    }

    /**
     * Whoever comes to where a leap lands is seen late in the player's own game, so it may land on
     * another side of them there. Many times and places, so that not rounding decides the side.
     */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 3000)
    public void aLeapThatLandsElsewhereInTheirGameIsPutRight(GameTestHelper helper) {
        floor(helper);
        List<String> wrong = new ArrayList<>();
        int start = 1;
        for (int delay : new int[] {2, 4}) {
            for (int comes = 4; comes <= 10; comes++) {
                for (double aside : new double[] {-0.04, 0.04, 0.1, 0.18}) {
                    int when = comes;
                    helper.runAfterDelay(start, () -> elsewhere(helper, delay, when, aside, wrong));
                    start += 52;
                }
            }
        }
        helper.runAfterDelay(
                start,
                () -> {
                    helper.assertTrue(wrong.isEmpty(), wrong.size() + " wrong: " + wrong);
                    helper.succeed();
                });
    }

    private static void elsewhere(
            GameTestHelper helper, int delay, int comes, double aside, List<String> wrong) {
        Mob husk = helper.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(1.5 + aside, 2, 4));
        husk.setNoAi(true);
        husk.setSilent(true);
        double stops = helper.absoluteVec(START).x - 0.05;
        Line line = new Line(helper, START, delay, false, Line.phrase(tick -> Vec3.ZERO));
        line.leaps = true;
        line.others = List.of(husk);
        int[] tick = {0};
        line.world =
                () -> {
                    if (++tick[0] >= comes && husk.getX() < stops) {
                        husk.setPos(husk.getX() + 0.25, husk.getY(), husk.getZ());
                    }
                };
        helper.runAfterDelay(
                50,
                () -> {
                    line.close();
                    husk.discard();
                    if (line.apart() >= 0.12 || line.teleports > 0) {
                        wrong.add(
                                String.format(
                                        Locale.ROOT,
                                        "delay %d, comes %d, aside %.2f: %.2f apart, %d put back",
                                        delay,
                                        comes,
                                        aside,
                                        line.apart(),
                                        line.teleports));
                    }
                });
    }
}
