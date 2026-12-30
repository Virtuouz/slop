package io.github.virtuouz.slop.combat.impl.move.travel;

import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.Rolls;
import io.github.virtuouz.slop.combat.impl.Staminas;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.MoveData;
import io.github.virtuouz.slop.combat.impl.move.Profile.Condition;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.engine.Engine;
import io.github.virtuouz.slop.combat.impl.move.engine.PlayerMoves;
import io.github.virtuouz.slop.combat.impl.move.engine.Rules;
import io.github.virtuouz.slop.combat.impl.move.engine.Wish;
import io.github.virtuouz.slop.combat.impl.move.net.InputMessage;
import io.github.virtuouz.slop.combat.impl.move.net.InputMessage.Kind;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

public final class ExitGameTest implements FabricGameTest {
    private static final class Replay {
        final GameTestHelper test;
        final ServerPlayer player;
        final Run first;
        int number;

        Replay(GameTestHelper test, int lane, boolean flurry) {
            this(test, lane, flurry, 1.6);
        }

        Replay(GameTestHelper test, int lane, boolean flurry, double speed) {
            this.test = test;
            Line line = new Line(test, new Vec3(1.5 + lane, 2, 1.5), 0, false, (wire, tick) -> {});
            line.mute = true;
            player = line.player;
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.ECHO_SHARD));
            player.getAttribute(Attributes.ATTACK_SPEED).setBaseValue(speed);
            player.setSprinting(flurry);
            Sync.pin(player, "exits", "", Double.NaN, List.of());
            tap();
            first = Engine.of(player).orElseThrow();
            test.assertTrue(
                    Rules.trial(first) && first.node().equals(flurry ? "flurry" : "wrath"),
                    "trial opener");
            test.runAfterDelay(42, line::close);
        }

        void key(Kind kind, int keys, boolean accepted) {
            boolean took =
                    Inbox.read(
                            player,
                            new InputMessage(++number, kind, keys, kind == Kind.ABILITY ? 1 : 0));
            test.assertTrue(took == accepted, "input " + number + " " + kind + " accepted " + took);
        }

        void tap() {
            key(Kind.PRESS, 0, true);
            key(Kind.RELEASE, 0, true);
        }

        Run expect(String node, double age, double file, int action) {
            Run run = Engine.of(player).orElseThrow();
            test.assertTrue(
                    run.node().equals(node)
                            && run.action() == first.action() + action
                            && Math.abs(run.start() - first.start() - age) < .001
                            && Math.abs(run.tick(run.start()) - file) < .001,
                    "wanted "
                            + node
                            + " at "
                            + age
                            + " got "
                            + run.node()
                            + " at "
                            + (run.start() - first.start())
                            + " file "
                            + run.tick(run.start())
                            + " action "
                            + run.action());
            return run;
        }
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void replaceBeforeOpenAndKeepTheFraction(GameTestHelper test) {
        Replay tap = new Replay(test, 0, false, 2);
        Replay hold = new Replay(test, 1, false);
        Replay swap = new Replay(test, 2, false);
        Replay stop = new Replay(test, 3, false);
        test.runAfterDelay(
                1,
                () -> {
                    tap.tap();
                    hold.tap();
                    swap.tap();
                    stop.tap();
                });
        test.runAfterDelay(
                2,
                () -> {
                    tap.key(Kind.PRESS, 6, true);
                    tap.key(Kind.RELEASE, 6, true);
                    hold.key(Kind.PRESS, 1, true);
                    swap.player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                    Engine.stop(stop.player);
                });
        test.runAfterDelay(3, () -> tap.key(Kind.STEER, 2, true));
        test.runAfterDelay(7, () -> hold.key(Kind.HOLD, 1, true));
        test.runAfterDelay(
                9,
                () -> {
                    Run middle = tap.expect("middle", 6.4, 1.5, 1);
                    test.assertTrue(
                            Math.abs(middle.tick(middle.start() + .6) - 2.25) < .001,
                            "lost remainder");
                    hold.expect("shoulder", 8, 1, 1);
                    test.assertTrue(Staminas.get(hold.player) == 80, "hold charged twice");
                    test.assertTrue(
                            Engine.of(swap.player).isEmpty() && Engine.of(stop.player).isEmpty(),
                            "buffer survived interruption");
                });
        test.runAfterDelay(43, test::succeed);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void yieldBeforeNodeEnd(GameTestHelper test) {
        // The sprint opener offers the same R01 exits as wrath but lasts four ticks longer.
        Replay tap = new Replay(test, 0, true);
        Replay hold = new Replay(test, 1, true);
        test.assertTrue(tap.first.end() - tap.first.start() == 12, "long opener");
        test.runAfterDelay(
                5,
                () -> {
                    tap.tap();
                    hold.key(Kind.PRESS, 1, true);
                    hold.key(Kind.HOLD, 2, true);
                });
        test.runAfterDelay(7, () -> tap.expect("flurry", 0, 0, 0));
        test.runAfterDelay(
                9,
                () -> {
                    tap.expect("middle", 8, 0, 1);
                    hold.expect("flurry", 0, 0, 0);
                });
        test.runAfterDelay(11, () -> hold.expect("shoulder", 10, 1, 1));
        test.runAfterDelay(12, tap::tap);
        test.runAfterDelay(15, () -> tap.expect("high", 13.5, 0, 2));
        test.runAfterDelay(17, () -> tap.expect("wrath", 16, 0, 2));

        var twin = new Line.Twin(tap.player.level(), tap.player.getGameProfile());
        twin.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.ECHO_SHARD));
        twin.getAttribute(Attributes.ATTACK_SPEED).setBaseValue(1.6);
        twin.setOnGround(true);
        twin.setSprinting(true);
        var own =
                new Prediction(
                        twin, Crowd.of(twin), id -> MoveData.plan(twin.registryAccess(), id), 0);
        for (int i = 0; i <= 16; i++) {
            if (i != 0) own.tick(i);
            if (i == 0 || i == 5 || i == 12)
                own.press(
                        Graph.Input.LIGHT,
                        Steering.NONE,
                        i + 1,
                        0,
                        () -> Wish.of(twin, Graph.Input.LIGHT, Steering.NONE, false, false));
            Run run = own.run();
            if (i == 7)
                test.assertTrue(run.node().equals("flurry") && run.end() == 12, "predicted windup");
            if (i == 8)
                test.assertTrue(run.node().equals("middle") && run.start() == 8, "predicted yield");
            if (i == 14)
                test.assertTrue(
                        run.node().equals("high") && run.start() == 13.5, "predicted fraction");
            if (i == 16)
                test.assertTrue(
                        run.node().equals("wrath") && run.start() == 16, "predicted continuation");
        }
        test.runAfterDelay(43, test::succeed);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void tapHoldAndExpiry(GameTestHelper test) {
        Replay tap = new Replay(test, 0, false);
        Replay hold = new Replay(test, 1, false);
        Replay expiry = new Replay(test, 2, false);
        Replay refuse = new Replay(test, 3, false);
        test.runAfterDelay(
                5,
                () -> {
                    tap.tap();
                    tap.key(Kind.PRESS, 1, false);
                    hold.key(Kind.PRESS, 1, true);
                    hold.key(Kind.PRESS, 2, false);
                    hold.key(Kind.HOLD, 2, true);
                    refuse.key(Kind.PRESS, 6, true);
                    refuse.key(Kind.RELEASE, 0, true);
                });
        test.runAfterDelay(
                7,
                () -> {
                    tap.expect("wrath", 0, 0, 0);
                    tap.player.getAttribute(Attributes.ATTACK_SPEED).setBaseValue(2);
                });
        test.runAfterDelay(
                9,
                () -> {
                    Run next = tap.expect("middle", 8, 0, 1);
                    test.assertTrue(next.ask().speed() == 2, "speed unchanged");
                    test.assertTrue(Engine.of(hold.player).isEmpty(), "premature heavy");
                    test.assertTrue(
                            Engine.of(refuse.player).isEmpty(), "explicit refusal fell through");
                });
        test.runAfterDelay(
                11,
                () -> {
                    hold.expect("shoulder", 10, 1, 1);
                    test.assertTrue(Staminas.get(hold.player) == 80, "one heavy payment");
                });
        test.runAfterDelay(18, () -> expiry.key(Kind.PRESS, 1, true));
        test.runAfterDelay(
                19,
                () -> {
                    expiry.key(Kind.HOLD, 1, false);
                    expiry.tap();
                    expiry.expect("wrath", 19, 0, 1);
                });
        test.runAfterDelay(43, test::succeed);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void takeoffAndRollKeepTheReturn(GameTestHelper test) {
        Replay air = new Replay(test, 0, false);
        Replay roll = new Replay(test, 1, false);
        test.runAfterDelay(
                5,
                () -> {
                    air.tap();
                    roll.player.setOnGround(true);
                    test.assertTrue(Rolls.roll(roll.player, 1, 0, 1), "roll refused");
                });
        test.runAfterDelay(
                8,
                () -> {
                    air.player.setOnGround(false);
                    air.player.setDeltaMovement(0, .32, 0);
                });
        test.runAfterDelay(
                9,
                () -> {
                    air.expect("middle", 8, 2, 1);
                    roll.tap();
                });
        test.runAfterDelay(
                13,
                () -> {
                    air.player.setOnGround(true);
                    air.expect("middle", 8, 2, 1);
                });
        test.runAfterDelay(
                14,
                () -> {
                    Run next = roll.expect("middle", 13, 1, 1);
                    test.assertTrue(
                            PlayerMoves.doing(roll.player, next).orElseThrow().click() == 2,
                            "lost place");
                    test.assertTrue(Staminas.get(roll.player) == 75, "one roll payment");
                });
        test.runAfterDelay(43, test::succeed);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void flurryStopsAtThree(GameTestHelper test) {
        Replay r = new Replay(test, 0, true);
        test.runAfterDelay(
                1,
                () -> {
                    r.player.setOnGround(true);
                    test.assertTrue(
                            PlayerMoves.mayRoll(r.player).orElseThrow() == r.first.start() + 3,
                            "wrong window");
                    test.assertTrue(Rolls.roll(r.player, 1, 0, 1), "roll not queued");
                });
        test.runAfterDelay(3, () -> r.expect("flurry", 0, 0, 0));
        test.runAfterDelay(
                4,
                () -> {
                    test.assertTrue(
                            Engine.of(r.player).isEmpty()
                                    && Rolls.endsAt(r.player) == r.first.start() + 11,
                            "flurry survived");
                });
        test.runAfterDelay(12, r::tap);
        test.runAfterDelay(13, () -> r.expect("middle", 12, 1, 1));
        test.runAfterDelay(43, test::succeed);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void oneHandBack(GameTestHelper test) {
        Replay r = new Replay(test, 0, false);
        test.runAfterDelay(
                5,
                () -> {
                    r.tap();
                    r.key(Kind.ABILITY, 0, true);
                });
        test.runAfterDelay(9, () -> r.expect("pass", 8, 0, 1));
        test.runAfterDelay(17, r::tap);
        test.runAfterDelay(18, () -> r.expect("middle", 17, 0, 2));
        test.runAfterDelay(33, r::tap);
        test.runAfterDelay(34, () -> r.expect("wrath", 33, 0, 3));
        test.runAfterDelay(43, test::succeed);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void liveAndLateFacing(GameTestHelper test) {
        Replay live = new Replay(test, 0, false, 2);
        Replay late = new Replay(test, 1, false);
        test.runAfterDelay(
                5,
                () -> {
                    live.tap();
                    live.player.setYRot(90);
                });
        test.runAfterDelay(
                9,
                () -> {
                    live.expect("middle", 6.4, 0, 1);
                    test.assertTrue(
                            Math.abs(Engine.standing(live.player).orElseThrow().yaw()) < .001,
                            "lost live facing");
                    late.player.setYRot(90);
                });
        test.runAfterDelay(
                18,
                () -> {
                    late.tap();
                    late.expect("middle", 18, 0, 1);
                    test.assertTrue(
                            Math.abs(Engine.standing(late.player).orElseThrow().yaw() - 90) < .001,
                            "late facing");
                });
        test.runAfterDelay(43, test::succeed);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void contextAndPrediction(GameTestHelper test) {
        Replay r = new Replay(test, 0, false);
        var player = r.player;
        var observer = new Rules.Movement(player);
        var facts = new Rules.Facts(observer);
        var order = Rules.Order.attack(Graph.Input.HEAVY, Steering.of(1, -1), 4, 9);
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
        player.setOnGround(false);
        player.setDeltaMovement(0, -.2, 0);
        facts.observe(player);
        var air = facts.sample(player, r.first, order, r.first.start() + 4);
        var observed = observer.visual(player, order.keys(), 3);
        test.assertTrue(
                air.containsAll(observed)
                        && observed.containsAll(
                                Set.of(Condition.SHIELD, Condition.FALLING, Condition.RIGHT))
                        && !observed.contains(Condition.HELD),
                "visible air " + observed);
        test.assertTrue(
                air.containsAll(
                                Set.of(
                                        Condition.AIR,
                                        Condition.FALLING,
                                        Condition.STOPPED,
                                        Condition.SHIELD))
                        && !air.contains(Condition.WHIFF),
                "mid-swing " + air);
        // A landing now checks the floor under the reported feet.
        test.setBlock(1, 1, 1, net.minecraft.world.level.block.Blocks.STONE);
        player.setOnGround(true);
        player.setSprinting(true);
        player.setPos(player.position().add(.3, 0, 0));
        facts.observe(player);
        var ground = facts.sample(player, r.first, order, r.first.end());
        var drift = observer.visual(player, Steering.NONE, 3);
        test.assertTrue(
                drift.containsAll(
                        Set.of(
                                Condition.MOVED,
                                Condition.IDLE,
                                Condition.LANDED,
                                Condition.SPRINT)),
                "idle drift " + drift);
        test.assertTrue(
                ground.containsAll(
                        Set.of(
                                Condition.LANDED,
                                Condition.SUPPORTED,
                                Condition.MOVED,
                                Condition.SPRINT,
                                Condition.HELD,
                                Condition.FORWARD,
                                Condition.RIGHT,
                                Condition.WHIFF)),
                "ground " + ground);
        facts.contact();
        facts.record(Condition.BLOCKED);
        facts.record(Condition.PERFECT);
        facts.record(Condition.WALL);
        var events = facts.sample(player, r.first.struck(), order, r.first.end());
        test.assertTrue(
                events.containsAll(
                                Set.of(
                                        Condition.HURT,
                                        Condition.BLOCKED,
                                        Condition.PERFECT,
                                        Condition.WALL))
                        && !events.contains(Condition.WHIFF),
                "events " + events);
        var twin = new Line.Twin(player.level(), player.getGameProfile());
        twin.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.ECHO_SHARD));
        twin.getAttribute(Attributes.ATTACK_SPEED).setBaseValue(1.6);
        twin.setOnGround(true);
        var own =
                new Prediction(
                        twin, Crowd.of(twin), id -> MoveData.plan(twin.registryAccess(), id), 0);
        for (int i = 0; i <= 13; i++) {
            if (i != 0) own.tick(i);
            if (i == 0 || i == 9)
                own.press(
                        Graph.Input.LIGHT,
                        Steering.NONE,
                        i + 1,
                        i == 0 ? 0 : 13,
                        () -> Wish.of(twin, Graph.Input.LIGHT, Steering.NONE, false, false));
            if (i == 5) test.assertTrue(own.roll().orElseThrow() == 5, "prediction roll");
        }
        test.assertTrue(
                own.run() != null && own.run().node().equals("middle") && own.run().tick(13) == 1,
                "predicted low return");
        test.runAfterDelay(43, test::succeed);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void interruptionAndRemainingTime(GameTestHelper test) {
        Replay stop = new Replay(test, 0, false);
        Replay late = new Replay(test, 1, false);
        Replay wait = new Replay(test, 2, false);
        test.runAfterDelay(
                6,
                () -> {
                    stop.key(Kind.ABILITY, 0, true);
                    wait.key(Kind.ABILITY, 0, true);
                });
        test.runAfterDelay(
                10,
                () -> {
                    stop.expect("pass", 8, 0, 1);
                    Engine.stop(stop.player);
                    stop.tap();
                    stop.expect("wrath", 10, 0, 2);
                });
        test.runAfterDelay(13, wait::tap);
        test.runAfterDelay(15, () -> late.key(Kind.ABILITY, 0, true));
        test.runAfterDelay(17, () -> wait.expect("middle", 16, 0, 2));
        test.runAfterDelay(24, () -> late.key(Kind.ABILITY, 0, false));
        // Three ticks remained at 15. At 27 the old wrath has expired.
        test.runAfterDelay(27, late::tap);
        test.runAfterDelay(28, () -> late.expect("wrath", 27, 0, 2));
        test.runAfterDelay(43, test::succeed);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void staleDownAndAutomaticContinuation(GameTestHelper test) {
        Replay stale = new Replay(test, 0, false);
        Replay auto = new Replay(test, 1, true);
        test.runAfterDelay(
                5,
                () -> {
                    stale.key(Kind.PRESS, 1, true);
                    Sync.invalidate(stale.player, "test");
                    stale.key(Kind.RELEASE, 1, false);
                });
        test.runAfterDelay(
                13,
                () -> {
                    test.assertTrue(
                            Engine.of(stale.player).isEmpty(), "stale release started a move");
                    Run next = auto.expect("middle", 12, 0, 0);
                    test.assertTrue(
                            PlayerMoves.doing(auto.player, next).orElseThrow().click() == 1,
                            "auto spent a click");
                });
        test.runAfterDelay(43, test::succeed);
    }
}
