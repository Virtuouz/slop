package io.github.virtuouz.slop.combat.impl.move.travel;

import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.api.StepWay;
import io.github.virtuouz.slop.combat.impl.Rolls;
import io.github.virtuouz.slop.combat.impl.clip.Clip;
import io.github.virtuouz.slop.combat.impl.clip.Playing;
import io.github.virtuouz.slop.combat.impl.dual.Grip;
import io.github.virtuouz.slop.combat.impl.move.CombatTrace;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.MoveData;
import io.github.virtuouz.slop.combat.impl.move.Plan;
import io.github.virtuouz.slop.combat.impl.move.Profile;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.engine.Engine;
import io.github.virtuouz.slop.combat.impl.move.engine.Evade;
import io.github.virtuouz.slop.combat.impl.move.engine.PlayerMoves;
import io.github.virtuouz.slop.combat.impl.move.engine.Rules;
import io.github.virtuouz.slop.combat.impl.move.engine.Weapon;
import io.github.virtuouz.slop.combat.impl.move.engine.Wish;
import io.github.virtuouz.slop.combat.impl.move.net.InputMessage;
import io.github.virtuouz.slop.combat.impl.move.net.InputMessage.Kind;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

public final class ApproachGameTest implements FabricGameTest {
    private static final Steering FORWARD = Steering.of(1, 0);

    private static Line lane(GameTestHelper test, int x, int duration, Line.Script script) {
        for (int z = 0; z < 8; z++) test.setBlock(x, 1, z, Blocks.STONE);
        Line line = new Line(test, new Vec3(x + .5, 2, 2.5), 0, false, script);
        line.player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.RABBIT_HIDE));
        line.twin.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.RABBIT_HIDE));
        line.engine = PlayerMoves::input;
        // A server correction must not be able to make this comparison pass.
        line.predictOnly = true;
        test.runAfterDelay(duration, line::close);
        return line;
    }

    private static void expect(GameTestHelper test, Line line, String name) {
        var predicted = line.own.run();
        var actual = Engine.of(line.player).orElse(null);
        test.assertTrue(
                actual != null
                        && predicted != null
                        && name.equals(actual.node())
                        && name.equals(predicted.node())
                        && actual.steered() == predicted.steered()
                        && actual.action() == predicted.action(),
                "expected "
                        + name
                        + " got server "
                        + (actual == null ? "none" : actual.node())
                        + " predicted "
                        + (predicted == null ? "none" : predicted.node()));
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 320)
    public void interruptSwordBetweenTicks(GameTestHelper test) {
        for (int x = 0; x < 8; x++)
            for (int z = 0; z < 8; z++) test.setBlock(x, 1, z, Blocks.STONE);
        int start = 1;
        for (boolean heavy : List.of(false, true)) {
            for (var direction :
                    List.of(
                            new Vec3(0, 0, -1),
                            new Vec3(-1, 0, 0),
                            new Vec3(0, 0, 1),
                            new Vec3(1, 0, 0))) {
                test.startSequence().thenExecuteAfter(start, () -> cancel(test, direction, heavy));
                start += 38;
            }
        }
        test.runAfterDelay(start, test::succeed);
    }

    private static void cancel(GameTestHelper test, Vec3 direction, boolean heavy) {
        // The wire runs after Engine.tick, as a packet arriving between server ticks does.
        var line =
                new Line(
                        test,
                        new Vec3(4, 2, 4),
                        0,
                        false,
                        (wire, tick) -> {
                            if (tick == 12) {
                                wire.own.roll();
                                var evade = Evade.select(wire.twin, direction, false);
                                wire.own.dodge(evade, evade.dodge().ticks(), 1);
                                Rolls.roll(
                                        wire.player, 1, (float) direction.x, (float) direction.z);
                            }
                        });
        line.mute = true;
        line.snapshots();
        var player = line.player;
        for (var body : List.of(player, line.twin)) {
            body.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DEAD_BUSH));
            body.getAttribute(Attributes.ATTACK_SPEED).setBaseValue(1.6);
        }
        var choice = Evade.select(player, direction, false);
        var expected = choice.run(player, choice.selected(), 1, 0, choice.dodge().ticks());
        String label = (heavy ? "heavy " : "light ") + expected.node();
        var owner = new Playing();
        var watcher = new Playing();
        var origin = player.position();
        test.runAfterDelay(37, line::close);
        test.runAfterDelay(2, () -> Inbox.read(player, new InputMessage(1, Kind.PRESS, 0)));
        test.runAfterDelay(
                8,
                () -> Inbox.read(player, new InputMessage(2, heavy ? Kind.HOLD : Kind.RELEASE, 0)));
        test.runAfterDelay(
                12,
                () -> {
                    expect(test, line, "ground");
                    var attack = Engine.of(player).orElseThrow();
                    test.assertTrue(
                            PlayerMoves.doing(player, attack).orElseThrow().heavy() == heavy,
                            label + " wrong opener");
                    show(owner, line.own.run(), line.now());
                    show(watcher, line.observed, line.now());
                });
        // Check before the next engine pass, while the paid stroke is still at age zero.
        test.runAfterDelay(
                13,
                () -> {
                    var paid = Engine.of(player).orElseThrow();
                    test.assertTrue(
                            paid.node().equals(expected.node())
                                    && paid.start() == line.server() - 1,
                            label + " missing at payment");
                });
        test.runAfterDelay(
                14,
                () -> {
                    var run = Engine.of(player).orElse(null);
                    test.assertTrue(
                            run != null && run.node().equals(expected.node()),
                            label + " lost the paid stroke");
                    test.assertTrue(run.start() == line.server() - 2, label + " restarted late");
                    var first = origin.add(Travel.gone(expected, 0, 1, 0));
                    test.assertTrue(
                            player.position().distanceTo(first) < .01,
                            label + " first step " + player.position() + " expected " + first);
                    var target = drawing(expected);
                    for (var pose :
                            List.of(
                                    show(owner, line.own.run(), line.now()),
                                    show(watcher, line.observed, line.now()))) {
                        test.assertTrue(
                                pose.kind() == Playing.Kind.RUNS
                                        && pose.run().node().equals(expected.node())
                                        && pose.change() > 0
                                        && pose.mended() < 1,
                                label
                                        + " missing pose blend at "
                                        + pose.tick()
                                        + " change "
                                        + pose.change());
                        var clip = drawing(pose.run());
                        for (String joint : Clip.BODY) {
                            var actual = clip.body().get(joint).at(pose.tick());
                            var wanted =
                                    target.body()
                                            .get(joint)
                                            .at(expected.part().from() + expected.tick(1));
                            test.assertTrue(
                                    actual.place().distance(wanted.place()) < .001
                                            && Math.abs(actual.turn().dot(wanted.turn())) > .9999,
                                    label + " wrong " + joint + " at " + pose.tick());
                        }
                    }
                });
        test.runAfterDelay(
                18,
                () -> {
                    Inbox.read(player, new InputMessage(3, Kind.PRESS, 0));
                    Inbox.read(player, new InputMessage(4, Kind.RELEASE, 0));
                });
        var rules = expected.plan().profile().rules().orElseThrow();
        var exit = rules.nodes().get(expected.node()).exits().getFirst();
        test.runAfterDelay(
                14 + (int) Math.ceil(expected.time(exit.yieldAt())),
                () -> {
                    expect(test, line, "ground");
                    test.assertTrue(
                            line.observed.node().equals("ground"),
                            label + " missed the return cut");
                });
    }

    private static Playing.Now show(Playing playing, Run run, long now) {
        playing.tick(now - 1, run, false);
        return playing.at(now - 1);
    }

    private static Clip drawing(Run run) {
        var id = run.part().clip();
        String path =
                "/assets/" + id.getNamespace() + "/slop_combat/clip/" + id.getPath() + ".clip";
        try (var in = ApproachGameTest.class.getResourceAsStream(path)) {
            if (in == null) throw new IllegalStateException(path);
            return Clip.read(in.readAllBytes());
        } catch (java.io.IOException error) {
            throw new IllegalStateException(error);
        }
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void wheelPredictsAndReadsCrouchAtExit(GameTestHelper test) {
        wheel(test, false);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void jumpOutOfWheel(GameTestHelper test) {
        wheel(test, true);
    }

    private static void wheel(GameTestHelper test, boolean jump) {
        Line wire =
                lane(
                        test,
                        3,
                        28,
                        (line, tick) -> {
                            if (tick == 4) {
                                var choice = Evade.select(line.twin, new Vec3(0, 0, 1), false);
                                test.assertTrue(
                                        choice != null && choice.dodge() != null, "missing trial");
                                line.own.dodge(choice, 12, 1);
                                test.assertTrue(Rolls.roll(line.player, 1, 0, 1), "roll refused");
                            }
                            if (tick == 10) line.tap(FORWARD);
                            if (jump && tick == 15) line.twin.jumpFromGround();
                            if (!jump && tick == 12) {
                                line.player.setShiftKeyDown(true);
                                line.twin.setShiftKeyDown(true);
                            }
                        });
        for (var body : List.of(wire.player, wire.twin))
            body.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BAMBOO));
        test.runAfterDelay(9, () -> expect(test, wire, "forward"));
        test.runAfterDelay(
                20,
                () -> {
                    expect(test, wire, jump ? "jump" : "low");
                    test.assertTrue(wire.apart() < .15, "wheel divergence " + wire.apart());
                });
        test.runAfterDelay(29, test::succeed);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void hopGroundCrouchJump(GameTestHelper test) {
        Line wire =
                lane(
                        test,
                        3,
                        65,
                        (line, tick) -> {
                            if (tick == 1) line.keys = new Vec3(0, 0, 1);
                            if (tick == 4 || tick == 46) line.twin.jumpFromGround();
                            if (tick == 9) line.keys = Vec3.ZERO;
                            if (tick == 27 || tick == 34) {
                                line.twin.setShiftKeyDown(tick == 27);
                                line.player.setShiftKeyDown(tick == 27);
                            }
                            if (tick == 9 || tick == 14 || tick == 25 || tick == 42)
                                line.tap(FORWARD);
                        });
        // GameTest callbacks run before the server step. Sample after it on the wire.
        List<Boolean> supported = new ArrayList<>();
        List<Vec3> actual = new ArrayList<>();
        wire.world =
                () -> {
                    supported.add(wire.player.onGround());
                    actual.add(wire.player.position());
                };
        test.runAfterDelay(13, () -> expect(test, wire, "aerial"));
        test.runAfterDelay(21, () -> expect(test, wire, "ground"));
        test.runAfterDelay(33, () -> expect(test, wire, "low"));
        test.runAfterDelay(
                53,
                () -> {
                    expect(test, wire, "jump");
                    test.assertTrue(
                            !supported.get(11) && supported.get(19) && !supported.get(51),
                            "ground flags " + supported);
                    for (int tick : List.of(11, 19, 33, 51)) {
                        var server = actual.get(tick);
                        var twin = wire.way.get(tick - 1);
                        test.assertTrue(
                                server.distanceTo(twin) < .1,
                                "feet at " + tick + " " + server + " vs " + twin);
                    }
                });
        test.runAfterDelay(66, test::succeed);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void heldDirectionSpendsOneStep(GameTestHelper test) {
        for (int x = 1; x <= 7; x++)
            for (int z = 0; z < 8; z++) test.setBlock(x, 1, z, Blocks.STONE);
        for (var way : StepWay.values()) {
            var key =
                    new Steering(
                            way == StepWay.LEFT || way == StepWay.RIGHT ? StepWay.NONE : way,
                            way == StepWay.LEFT || way == StepWay.RIGHT ? way : StepWay.NONE);
            Line wire =
                    lane(
                            test,
                            switch (way) {
                                case LEFT -> 6;
                                case RIGHT -> 2;
                                case FORWARD -> 3;
                                case BACK -> 5;
                                case NONE -> 4;
                            },
                            24,
                            (line, tick) -> {
                                if (tick == 3) line.tap();
                                if (tick == 9) line.tap(key);
                            });
            Vec3 start = wire.player.position();
            test.runAfterDelay(
                    22,
                    () -> {
                        expect(test, wire, way == StepWay.NONE ? "still" : way.key());
                        Vec3 end = start.add(way.in(0).scale(.6));
                        test.assertTrue(
                                wire.player.position().distanceTo(end) < .01
                                        && wire.twin.position().distanceTo(end) < .01,
                                way
                                        + " expected "
                                        + end
                                        + " got "
                                        + wire.player.position()
                                        + " and "
                                        + wire.twin.position());
                    });
        }
        test.runAfterDelay(25, test::succeed);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void movementAtYield(GameTestHelper test) {
        int lane = 0;
        for (String name : List.of("rise", "fall", "land", "run", "drift")) {
            Line wire =
                    lane(
                            test,
                            ++lane,
                            24,
                            (line, tick) -> {
                                if (tick == 3 || tick == 9) line.tap();
                                if (tick
                                        == switch (name) {
                                            case "rise" -> 13;
                                            case "fall" -> 7;
                                            case "land" -> 4;
                                            default -> -1;
                                        }) line.twin.jumpFromGround();
                                if (tick == 13 && name.equals("run")) {
                                    line.twin.setSprinting(true);
                                    line.player.setSprinting(true);
                                }
                                if (tick == 13 && name.equals("drift"))
                                    line.keys = new Vec3(0, 0, 1);
                            });
            test.runAfterDelay(20, () -> expect(test, wire, name));
        }
        test.runAfterDelay(25, test::succeed);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void openerPriorityAndHopExpiry(GameTestHelper test) {
        Line wire = lane(test, 3, 2, (line, tick) -> {});
        var player = wire.twin;
        var motion = new Rules.Movement(player);
        var unknown = motion.visual(player, null, 3);
        test.assertTrue(!unknown.contains(Profile.Condition.IDLE), "remote keys unknown");
        test.assertTrue(
                motion.visual(player, Steering.NONE, 3).contains(Profile.Condition.IDLE), "idle");
        player.horizontalCollision = true;
        var diagonal = motion.visual(player, Steering.of(1, 1), 3);
        test.assertTrue(
                diagonal.containsAll(
                        java.util.List.of(
                                Profile.Condition.FORWARD,
                                Profile.Condition.LEFT,
                                Profile.Condition.STOPPED)),
                "diagonal against wall");
        player.horizontalCollision = false;
        class Probe {
            void check(String node, Steering keys, boolean roll) {
                var ask = Wish.of(player, Graph.Input.LIGHT, keys, roll, false).orElseThrow();
                var plan = MoveData.plan(player.registryAccess(), ask.move()).orElseThrow();
                Run run =
                        Rules.begin(player, motion, Graph.Input.LIGHT, 1, plan, ask, 1, r -> true)
                                .orElseThrow();
                test.assertTrue(node.equals(run.node()), node + " got " + run.node());
                if (!roll) {
                    var rules = plan.profile().rules().orElseThrow();
                    var visual = motion.visual(player, keys, rules.plungeHeight());
                    var opener =
                            rules.openers().stream()
                                    .filter(o -> visual.containsAll(o.when()))
                                    .findFirst()
                                    .orElseThrow();
                    test.assertTrue(
                            node.equals(opener.target().orElseThrow().node()),
                            "visual facts " + visual);
                }
            }
        }
        var probe = new Probe();
        probe.check("roll", FORWARD, true);
        player.setShiftKeyDown(true);
        probe.check("low", FORWARD, false);
        player.setShiftKeyDown(false);
        player.setOnGround(false);
        player.setPos(player.position().add(0, -.1, .25));
        motion.observe(player);
        probe.check("fall", FORWARD, false);
        player.setOnGround(true);
        motion.observe(player);
        probe.check("land", FORWARD, false);
        player.setOnGround(false);
        player.setPos(player.position().add(0, .42, .2));
        motion.observe(player);
        probe.check("aerial", FORWARD, false);
        for (int i = 0; i < 10; i++) {
            player.setPos(player.position().add(0, -.01, .2));
            motion.observe(player);
            probe.check(i == 9 ? "fall" : "aerial", FORWARD, false);
        }
        test.runAfterDelay(3, test::succeed);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void turnAfterDown(GameTestHelper test) {
        for (int z = 0; z < 8; z++) test.setBlock(4, 1, z, Blocks.STONE);
        Line wire =
                lane(
                        test,
                        3,
                        24,
                        (line, tick) -> {
                            if (tick == 3) line.tap();
                            if (tick == 9) line.tap(FORWARD);
                            if (tick == 12) line.steer(Steering.of(0, 1));
                        });
        Vec3 from = wire.player.position();
        test.runAfterDelay(
                22,
                () -> {
                    expect(test, wire, "left");
                    test.assertTrue(
                            Math.abs(wire.player.getX() - from.x - .6) < .01, "left after down");
                    var doing =
                            PlayerMoves.doing(wire.player, Engine.of(wire.player).orElseThrow())
                                    .orElseThrow();
                    test.assertTrue(doing.click() == 2, "left milestone " + doing);
                });
        test.runAfterDelay(25, test::succeed);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void touchdownBeforeYield(GameTestHelper test) {
        Line wire =
                lane(
                        test,
                        3,
                        30,
                        (line, tick) -> {
                            if (tick == 3) line.twin.jumpFromGround();
                            if (tick == 6) line.tap();
                        });
        test.runAfterDelay(10, () -> expect(test, wire, "rise"));
        test.runAfterDelay(
                20,
                () -> {
                    expect(test, wire, "land");
                    test.assertTrue(
                            Engine.of(wire.player).orElseThrow().action() == 1, "same action");
                });
        test.runAfterDelay(31, test::succeed);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void airAndSprintWindows(GameTestHelper test) {
        Line wire = lane(test, 3, 2, (line, tick) -> {});
        var player = wire.twin;
        var movement = new Rules.Movement(player);
        var ask = Wish.of(player, Graph.Input.LIGHT, FORWARD, false, false).orElseThrow();
        var plan = MoveData.plan(player.registryAccess(), ask.move()).orElseThrow();
        java.util.function.Supplier<java.util.Optional<Run>> begin =
                () -> Rules.begin(player, movement, Graph.Input.LIGHT, 1, plan, ask, 1, r -> true);
        player.setOnGround(false);
        player.setPos(player.position().add(0, -2.99, 0));
        movement.observe(player);
        test.assertTrue(begin.get().orElseThrow().node().equals("fall"), "short fall");
        player.setPos(player.position().add(0, -.02, 0));
        movement.observe(player);
        Run plunge = begin.get().orElseThrow();
        test.assertTrue(plunge.node().equals("back"), "plunge");
        movement.enter(player, plunge);
        test.assertTrue(begin.get().isEmpty(), "second aerial");
        Run jump = Run.opening(2, plan, ask, "jump", 1, 60);
        test.assertTrue(movement.hang(player, jump) && !movement.hang(player, jump), "one hang");
        var hang = new Stride.Hang();
        hang.start(jump, 4);
        test.assertTrue(
                !hang.holds(jump, 4)
                        && hang.holds(jump, 5)
                        && hang.holds(jump, 7)
                        && !hang.holds(jump, 8),
                "three ticks");
        player.setPos(player.position().add(0, 3.01, 0));
        player.setOnGround(true);
        for (int i = 0; i < 5; i++) {
            movement.observe(player);
            test.assertTrue(
                    begin.get().orElseThrow().node().equals(i < 4 ? "land" : "forward"),
                    "landing " + i);
        }
        player.setSprinting(true);
        movement.observe(player);
        player.setSprinting(false);
        for (int i = 0; i < 5; i++) {
            movement.observe(player);
            test.assertTrue(
                    begin.get().orElseThrow().node().equals(i < 4 ? "run" : "forward"),
                    "sprint " + i);
        }
        test.runAfterDelay(3, test::succeed);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void sprintIntoSneak(GameTestHelper test) {
        Line wire =
                lane(
                        test,
                        3,
                        44,
                        (line, tick) -> {
                            if (tick == 2 || tick == 8 || tick == 20 || tick == 27) {
                                boolean down = tick == 2 || tick == 20;
                                line.player.setShiftKeyDown(down);
                                line.twin.setShiftKeyDown(down);
                            }
                            if (tick == 17 || tick == 19) {
                                line.player.setSprinting(tick == 17);
                                line.twin.setSprinting(tick == 17);
                            }
                            if (tick == 3 || tick == 13 || tick == 29) line.tap(FORWARD);
                            if (tick == 33) line.twin.jumpFromGround();
                        });
        var from = wire.player.position();
        test.runAfterDelay(
                8,
                () -> {
                    expect(test, wire, "low");
                    test.assertTrue(
                            Math.abs(wire.player.getZ() - from.z - .6) < .01, "full crouch step");
                });
        test.runAfterDelay(
                28,
                () -> {
                    expect(test, wire, "run");
                    test.assertTrue(
                            Math.abs(wire.player.getZ() - from.z - 1.2) < .01, "full slide step");
                });
        test.runAfterDelay(41, () -> expect(test, wire, "jump"));
        test.runAfterDelay(45, test::succeed);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void perfectReplyFreezesTheSideAndLinksOnLeave(GameTestHelper test) {
        var wire = lane(test, 3, 2, (line, tick) -> {});
        var player = wire.twin;
        var evade = reply(player, false);
        var movement = new Rules.Movement(player);
        var crowd = Crowd.of(player);
        test.assertTrue(
                evade.perfect(player, movement, crowd) == Profile.Response.PERFECT_DODGE,
                "neutral");
        movement.steer(Steering.of(1, -1));
        test.assertTrue(
                evade.perfect(player, movement, crowd) == Profile.Response.PERFECT_DODGE_RIGHT,
                "right");
        wire.own.steer(Steering.of(1, 1));
        wire.own.exit(evade, 8);
        wire.own.steer(Steering.of(0, -1));
        var dash = wire.own.run();
        test.assertTrue(dash.perfectDodge() && dash.node().equals("aerial"), "retargeted");
        var order =
                Rules.Order.attack(Graph.Input.LIGHT, Steering.NONE, dash.time(3), dash.time(4))
                        .buffered(dash, 3);
        test.assertTrue(order.due(dash) == dash.time(6), "wrong leave");
        var next =
                Rules.link(player, dash, order, dash.time(6), new Rules.Facts(player))
                        .orElseThrow();
        test.assertTrue(
                next.node().equals("ground") && next.start() == dash.time(6), "late return");
        test.runAfterDelay(3, test::succeed);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void perfectReplyTakesTheNearSide(GameTestHelper test) {
        var wire = lane(test, 3, 2, (line, tick) -> {});
        var player = wire.player;
        var evade = reply(player, true);
        var movement = new Rules.Movement(player);
        var crowd = Crowd.of(player);
        var left = Profile.Response.PERFECT_DODGE_LEFT;
        var right = Profile.Response.PERFECT_DODGE_RIGHT;
        player.setYRot(90);
        var centre = player.position().add(-2, 0, 0);
        var foe = test.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(1.5, 2, 2.5));
        foe.setPos(centre);
        test.assertTrue(evade.perfect(player, movement, crowd) == right, "first tie");
        foe.setPos(centre.add(0, 0, .7));
        test.assertTrue(evade.perfect(player, movement, crowd) == right, "target left");
        movement.steer(Steering.of(0, 1));
        test.assertTrue(evade.perfect(player, movement, crowd) == left, "held left");
        foe.setPos(centre.add(0, 0, -.7));
        movement.steer(Steering.of(0, -1));
        test.assertTrue(evade.perfect(player, movement, crowd) == right, "held right");
        movement.steer(FORWARD);
        var chosen = evade.perfect(player, movement, crowd);
        test.assertTrue(chosen == left, "target right");
        movement.enter(player, evade.run(player, chosen, 1, 0, 8));
        foe.setPos(centre);
        test.assertTrue(evade.perfect(player, movement, crowd) == left, "repeat left");
        foe.setPos(centre.add(0, 0, .05));
        test.assertTrue(evade.perfect(player, movement, crowd) == left, "inside dead zone");
        foe.setPos(centre.add(0, 0, .08));
        test.assertTrue(evade.perfect(player, movement, crowd) == right, "outside dead zone");
        foe.discard();
        test.assertTrue(evade.perfect(player, movement, crowd) == right, "no target");
        test.runAfterDelay(3, test::succeed);
    }

    private static Evade reply(Player player, boolean beside) {
        var id = ResourceLocation.parse("slop_combat_test:approach");
        var bundle = MoveData.bundle(player.registryAccess(), id).getOrThrow();
        var plan = bundle.root();
        var file =
                Profile.CODEC
                        .encodeStart(JsonOps.INSTANCE, plan.profile())
                        .getOrThrow()
                        .getAsJsonObject();
        var rules = file.getAsJsonObject("rules");
        rules.getAsJsonObject("binding")
                .add(
                        "responses",
                        JsonParser.parseString(
                                """
                                {"perfect_dodge":{"graph":"slop_combat_test:approach","node":"ground","entry":"middle"},
                                "perfect_dodge_left":{"graph":"slop_combat_test:approach","node":"aerial","entry":"wrath"},
                                "perfect_dodge_right":{"graph":"slop_combat_test:approach","node":"low","entry":"high"}}
                                """));
        rules.getAsJsonObject("nodes")
                .getAsJsonObject("aerial")
                .add(
                        "exits",
                        JsonParser.parseString(
                                """
                                [{"on":"light","open":5,"yield_at":6,"late":0,
                                "target":{"graph":"slop_combat_test:approach","node":"ground","entry":"middle"}}]
                                """));
        var graph = plan.graph();
        if (beside) {
            var data =
                    Graph.CODEC.encodeStart(JsonOps.INSTANCE, graph).getOrThrow().getAsJsonObject();
            for (String name : List.of("ground", "low", "aerial")) {
                var node = data.getAsJsonObject("nodes").getAsJsonObject(name);
                node.add("step", JsonParser.parseString("[[0,0,0,0],[6,0,0,5.5]]"));
                var pass =
                        JsonParser.parseString(
                                        """
                                        {"reach":4,"wide":1,"behind":1,"beside":{"offset":0.7,"tick":3,"lane":0.3}}
                                        """)
                                .getAsJsonObject();
                pass.addProperty("side", name.equals("aerial") ? "left" : "right");
                node.add("pass", pass);
            }
            graph = Graph.CODEC.parse(JsonOps.INSTANCE, data).getOrThrow();
        }
        var trial =
                new Plan(
                        id,
                        graph,
                        plan.paths(),
                        Profile.CODEC.parse(JsonOps.INSTANCE, file).getOrThrow());
        var bound =
                Plan.bind(
                                id,
                                bundle.manifest(),
                                k -> DataResult.success(trial),
                                k -> DataResult.success(bundle.supports().get(k)))
                        .getOrThrow();
        return new Evade(
                Weapon.of(player).orElseThrow(),
                Grip.of(player, false),
                bound,
                Profile.Response.ROLL,
                StepWay.NONE);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void serversCanBindStancesWithoutTheDrawing(GameTestHelper test) {
        var id = ResourceLocation.parse("slop_combat_test:approach");
        var bundle = MoveData.bundle(test.getLevel().registryAccess(), id).getOrThrow();
        var plan = bundle.root();
        var json =
                Profile.CODEC
                        .encodeStart(JsonOps.INSTANCE, plan.profile())
                        .getOrThrow()
                        .getAsJsonObject();
        json.getAsJsonObject("rules")
                .getAsJsonObject("binding")
                .add(
                        "stance",
                        JsonParser.parseString(
                                """
                                {"animation":"slop_combat:sword","rows":[
                                    {"when":["sprint","moved"],"pose":"run"},{"pose":"load"}]}
                                """));
        var profile = Profile.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
        var trial = new Plan(id, plan.graph(), plan.paths(), profile);
        var bound =
                Plan.bind(
                                id,
                                bundle.manifest(),
                                key -> DataResult.success(trial),
                                key -> DataResult.success(bundle.supports().get(key)))
                        .getOrThrow();
        test.assertTrue(
                bound.root().profile().equals(profile), "missing stance on dedicated server");
        test.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void largeTrial(GameTestHelper test) {
        var data = test.getLevel().registryAccess();
        var id = ResourceLocation.parse("slop_combat_test:approach");
        var plan = MoveData.plan(data, id).orElseThrow();
        var ops = JsonOps.INSTANCE;
        var codec = Profile.Source.CODEC;
        var files =
                codec.encodeStart(ops, new Profile.Source(plan.graph(), plan.profile()))
                        .getOrThrow()
                        .getAsJsonObject();
        var graph = files.getAsJsonObject("graph").getAsJsonObject("nodes");
        var rules =
                files.getAsJsonObject("profile").getAsJsonObject("rules").getAsJsonObject("nodes");
        String prev = "roll";
        for (int i = 0; i < 50; i++) {
            String next = "extra" + i;
            var node = graph.getAsJsonObject("roll").deepCopy();
            node.remove("links");
            graph.getAsJsonObject(prev)
                    .add(
                            "links",
                            JsonParser.parseString("[{\"on\":\"light\",\"to\":\"" + next + "\"}]"));
            node.getAsJsonArray("blows").get(0).getAsJsonObject().addProperty("id", next);
            graph.add(next, node);
            var row = rules.getAsJsonObject("roll").deepCopy();
            var blows = row.getAsJsonObject("blows");
            blows.add(next, blows.remove("roll"));
            rules.add(next, row);
            prev = next;
        }
        var large = codec.parse(ops, files).getOrThrow();
        var paths = Plan.of(id, large.graph(), clip -> plan.paths().get("roll")).getOrThrow();
        var expanded = new Plan(id, large.graph(), paths.paths(), large.profile());
        var bundle = MoveData.bundle(data, id).getOrThrow();
        var bound =
                Plan.bind(
                                id,
                                bundle.manifest(),
                                k -> DataResult.success(expanded),
                                k -> DataResult.success(bundle.supports().get(k)))
                        .getOrThrow();
        test.assertTrue(bound.root().node("extra49").ticks() == 13, "65th node");
        test.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void sprintThroughDamage(GameTestHelper test) {
        Line wire =
                lane(
                        test,
                        3,
                        20,
                        (line, tick) -> {
                            if (tick == 2) {
                                line.player.setSprinting(true);
                                line.twin.setSprinting(true);
                            }
                            if (tick == 4) line.tap(FORWARD);
                        });
        var enemy = test.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(3.5, 2, 4.35));
        float before = enemy.getHealth();
        var actor = wire.player.getUUID();
        var trace = new CombatTrace(500, row -> row.id().visit().actor().uuid().equals(actor));
        test.runAfterDelay(
                12,
                () -> {
                    trace.close();
                    expect(test, wire, "run");
                    test.assertTrue(enemy.getHealth() < before, "sprinting attack missed");
                    test.assertTrue(wire.player.isSprinting(), "sprint lost on hit");
                    var hit =
                            trace.rows().stream()
                                    .filter(row ->
                                            row.sample().view().equals("server")
                                                    && row.id()
                                                            .visit()
                                                            .actor()
                                                            .uuid()
                                                            .equals(wire.player.getUUID())
                                                    && row.id()
                                                            .victim()
                                                            .filter(v ->
                                                                    v.uuid()
                                                                            .equals(
                                                                                    enemy
                                                                                            .getUUID()))
                                                            .isPresent())
                                    .toList();
                    test.assertTrue(
                            hit.stream()
                                    .map(row -> row.id().kind())
                                    .toList()
                                    .equals(
                                            List.of(
                                                    "contact", "result", "cost", "cost", "cost",
                                                    "cue")),
                            "Expected one credited strike " + hit);
                    test.assertTrue(
                            hit.stream()
                                    .allMatch(row ->
                                            row.sample()
                                                            .take()
                                                            .equals(hit.getFirst().sample().take())
                                                    && row.id()
                                                            .visit()
                                                            .equals(hit.getFirst().id().visit())
                                                    && row.id()
                                                            .blow()
                                                            .equals(hit.getFirst().id().blow())),
                            "Split strike identity " + hit);
                    for (String view : List.of("owner", "server"))
                        test.assertTrue(
                                trace.rows().stream()
                                        .anyMatch(row ->
                                                row.id().kind().equals("entry")
                                                        && row.sample().view().equals(view)
                                                        && row.id()
                                                                .visit()
                                                                .actor()
                                                                .uuid()
                                                                .equals(wire.player.getUUID())),
                                "missing " + view + " entry");
                });
        test.runAfterDelay(21, test::succeed);
    }

    private static Line jumpAtSlime(GameTestHelper test) {
        Line wire =
                lane(
                        test,
                        3,
                        42,
                        (line, tick) -> {
                            if (tick == 2 || tick == 7) {
                                line.player.setShiftKeyDown(tick == 2);
                                line.twin.setShiftKeyDown(tick == 2);
                            }
                            if (tick == 3 || tick == 15) line.tap(FORWARD);
                            if (tick == 20) line.twin.jumpFromGround();
                        });
        test.runAfterDelay(
                18,
                () -> {
                    var enemy = test.spawnWithNoFreeWill(EntityType.SLIME, new Vec3(3.5, 2, 5.7));
                    enemy.setSize(5, true);
                });
        return wire;
    }

    private static void shield(
            GameTestHelper test, Line line, String node, Profile.Condition condition) {
        expect(test, line, node);
        var run = Engine.of(line.player).orElseThrow();
        var movement = PlayerMoves.movement(line.player);
        var facts = new Rules.Facts(movement);
        var order = Rules.Order.automatic(run);
        test.assertTrue(
                facts.sample(line.player, run, order, run.start()).contains(condition),
                "missing " + condition);
        line.own.guard();
        line.player.startUsingItem(InteractionHand.OFF_HAND);
        test.assertTrue(line.player.isBlocking(), "guard delayed");
        stopped(test, line);
        test.assertTrue(
                !facts.sample(line.player, run, order, run.start()).contains(condition),
                "kept " + condition);
        line.player.stopUsingItem();
    }

    private static void stopped(GameTestHelper test, Line line) {
        test.assertTrue(
                line.own.run() == null && !line.own.carries() && Engine.of(line.player).isEmpty(),
                "move survived guard");
    }

    private static void equipShield(Line line) {
        line.player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
        line.twin.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void guardDuringLanding(GameTestHelper test) {
        Line wire =
                lane(
                        test,
                        3,
                        32,
                        (line, tick) -> {
                            if (tick == 3) line.twin.jumpFromGround();
                            if (tick == 6) line.tap();
                            if (tick == 17) shield(test, line, "land", Profile.Condition.LANDED);
                        });
        equipShield(wire);
        test.runAfterDelay(29, () -> stopped(test, wire));
        test.runAfterDelay(33, test::succeed);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void guardDuringSlide(GameTestHelper test) {
        Line wire =
                lane(
                        test,
                        3,
                        40,
                        (line, tick) -> {
                            if (tick == 2 || tick == 8 || tick == 20) {
                                line.player.setShiftKeyDown(tick != 8);
                                line.twin.setShiftKeyDown(tick != 8);
                            }
                            if (tick == 17 || tick == 19) {
                                line.player.setSprinting(tick == 17);
                                line.twin.setSprinting(tick == 17);
                            }
                            if (tick == 3 || tick == 13) line.tap(FORWARD);
                            if (tick == 23) shield(test, line, "run", Profile.Condition.SLIDE);
                        });
        equipShield(wire);
        var from = wire.player.position();
        test.runAfterDelay(
                36,
                () -> {
                    stopped(test, wire);
                    test.assertTrue(wire.player.getZ() < from.z + 1.19, "slide completed");
                });
        test.runAfterDelay(41, test::succeed);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void guardDuringHang(GameTestHelper test) {
        Line wire = jumpAtSlime(test);
        equipShield(wire);
        List<Double> heights = new ArrayList<>();
        wire.world =
                () -> {
                    double y = wire.player.getY();
                    if (!heights.isEmpty()
                            && y > heights.getFirst() + .1
                            && y == heights.getLast()) {
                        expect(test, wire, "jump");
                        var movement = PlayerMoves.movement(wire.player);
                        test.assertTrue(movement.hung(), "no hit hang");
                        wire.own.guard();
                        wire.player.startUsingItem(InteractionHand.OFF_HAND);
                        test.assertTrue(
                                wire.player.isBlocking() && movement.hung(),
                                "guard delayed or refunded hang");
                        stopped(test, wire);
                        wire.player.stopUsingItem();
                    }
                    heights.add(y);
                };
        test.runAfterDelay(
                37,
                () -> {
                    stopped(test, wire);
                    int pauses = 0;
                    for (int i = 1; i < heights.size(); i++)
                        if (heights.get(i) > heights.getFirst() + .1
                                && heights.get(i).equals(heights.get(i - 1))) pauses++;
                    test.assertTrue(
                            pauses == 1 && wire.player.onGround(), "hang after guard " + heights);
                });
        test.runAfterDelay(43, test::succeed);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void hitHoldsTheJumpOnce(GameTestHelper test) {
        Line wire = jumpAtSlime(test);
        List<Double> heights = new ArrayList<>();
        wire.world = () -> heights.add(wire.player.getY());
        // The recorder also sees every other actor in this batch for 37 ticks.
        var trace = new CombatTrace(16384);
        test.runAfterDelay(
                37,
                () -> {
                    trace.close();
                    test.assertTrue(
                            trace.rows().stream().noneMatch(row -> row.reason().equals("overflow")),
                            "Incomplete hang trace");
                    var holds =
                            trace.rows().stream()
                                    .filter(row ->
                                            row.reason().equals("hang")
                                                    && row.id()
                                                            .visit()
                                                            .actor()
                                                            .uuid()
                                                            .equals(wire.player.getUUID()))
                                    .count();
                    int pauses = 0;
                    for (int i = 1; i < heights.size(); i++)
                        if (heights.get(i) > heights.getFirst() + .1
                                && heights.get(i).equals(heights.get(i - 1))) pauses++;
                    test.assertTrue(
                            holds == 1 && pauses == 3, "hang " + holds + " heights " + heights);
                    test.assertTrue(wire.player.onGround(), "did not resume falling");
                });
        test.runAfterDelay(43, test::succeed);
    }
}
