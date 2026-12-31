package io.github.virtuouz.slop.combat.impl.move.travel;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.move.Ask;
import io.github.virtuouz.slop.combat.impl.move.Contact;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.MoveData;
import io.github.virtuouz.slop.combat.impl.move.Plan;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Stand;
import io.github.virtuouz.slop.combat.impl.move.TraceEvent.Actor;
import io.github.virtuouz.slop.combat.impl.move.TraceEvent.Visit;
import io.github.virtuouz.slop.combat.impl.move.net.CommandReply;
import io.github.virtuouz.slop.combat.impl.move.net.ContactMessage;
import io.github.virtuouz.slop.combat.impl.move.net.MoveHeader;
import io.github.virtuouz.slop.combat.impl.move.net.RunMessage;
import io.github.virtuouz.slop.combat.impl.move.net.SnapshotMessage;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** R10: what the first answer changes while the predicted node still runs. */
public final class BranchReplayGameTest implements FabricGameTest {
    private static final int INPUT = 11;

    private static Player player(GameTestHelper helper) {
        for (int x = 0; x < 9; x++) {
            for (int z = 0; z < 9; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
            }
        }
        Player body = helper.makeMockPlayer(GameType.SURVIVAL);
        Vec3 start = helper.absoluteVec(new Vec3(4.5, 2, 1.5));
        body.moveTo(start.x, start.y, start.z, 0, 0);
        body.setOnGround(true);
        body.setDeltaMovement(0, Stride.STANDING, 0);
        return body;
    }

    private static Plan stock(GameTestHelper helper, String name) {
        return MoveData.plan(
                        helper.getLevel().registryAccess(),
                        ResourceLocation.parse("slop_combat:" + name))
                .orElseThrow();
    }

    private static Graph.WayIn way(Optional<Graph.From> from, double x) {
        return new Graph.WayIn(
                from,
                "wrath",
                List.of(new Graph.Place(0, Vec3.ZERO), new Graph.Place(3, new Vec3(x, 0, 0))));
    }

    /** Give the sword two ways into the same cut, keeping its clock and blade path. */
    private static Plan sword(GameTestHelper helper) {
        Plan sword = stock(helper, "sword");
        Graph graph = sword.graph();
        List<Graph.WayIn> ways =
                List.of(way(Optional.of(Graph.From.SPRINT), 0.5), way(Optional.empty(), -0.5));
        Graph branches =
                new Graph(
                        graph.clock(),
                        ways,
                        graph.edges(),
                        graph.nodes(),
                        graph.shoulders(),
                        graph.keep());
        return new Plan(sword.id(), branches, sword.paths());
    }

    private static Ask ask(Plan plan, Graph.From from, boolean mirrored, double speed) {
        return new Ask(plan.id(), speed, 1, 1, mirrored, Set.of(from), Steering.NONE);
    }

    private static Prediction predict(Player body, Plan plan) {
        Prediction own =
                new Prediction(
                        body,
                        Crowd.of(body),
                        id -> Optional.of(plan).filter(p -> p.id().equals(id)),
                        0);
        Ask ask = ask(plan, Graph.From.SPRINT, false, 1.6);
        own.press(Graph.Input.LIGHT, Steering.NONE, INPUT, 0, () -> Optional.of(ask));
        return own;
    }

    private static Vec3 tip(Run run, Stand start, double time) {
        Stand at =
                new Stand(start.feet().add(Travel.gone(run, 0, time, start.yaw())), start.yaw(), 0);
        return run.edge(run.part().blows().getFirst(), at, time).getLast();
    }

    private static MoveHeader header(Player body, long generation, long visit, int ack) {
        return new MoveHeader(
                new Visit(new Actor(body.getUUID(), 1), generation, 1, visit),
                1,
                "trial",
                ack,
                ack);
    }

    private static SnapshotMessage snapshot(
            Player body, MoveHeader header, Run run, Stand at, int tick) {
        var active =
                new SnapshotMessage.Active(
                        RunMessage.of(body.getId(), INPUT, run, at, tick),
                        run.start(),
                        run.tick(tick),
                        "cut",
                        run.part().from(),
                        run.timing());
        return new SnapshotMessage(
                body.getId(),
                header,
                tick,
                at,
                true,
                false,
                false,
                0,
                Vec3.ZERO,
                SnapshotMessage.Protection.NONE,
                SnapshotMessage.Guard.DOWN,
                "",
                List.of(),
                Optional.of(active));
    }

    static Plan vault(GameTestHelper helper) {
        var graph =
                Graph.CODEC
                        .parse(
                                JsonOps.INSTANCE,
                                JsonParser.parseString(
                                        """
                                        {"ways":[{"to":"up"}],"edges":{"blade":[[0,0,0],[0,0,1]]},
                                         "nodes":{"up":{"ticks":8,"clip":"slop_combat:sword",
                                          "step":[[0,0,0,0],[1,0,0,0.05],[4,0,0,2],[6,0,0,3]],
                                          "lift":[[1,0],[2,0.34375],[3,1.34375],[4,1.34375],[6,0]],
                                          "inherit_speed":true,
                                          "blows":[{"id":"cut","track":"main","edge":"blade","at":[3,5],
                                            "radius":0.05,"damage":1,"stagger":1}]}}}
                                        """))
                        .getOrThrow();
        return Plan.of(
                        ResourceLocation.parse("test:vault"),
                        graph,
                        clip -> stock(helper, "sword").paths().get("wrath"))
                .getOrThrow();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void takeoffSnapshotBeforeTravelDoesNotSkipLift(GameTestHelper helper) {
        Player body = player(helper);
        double floor = body.getY();
        Prediction own = predict(body, vault(helper));
        Run run = own.run();
        var header = header(body, 1, 1, INPUT);
        Stand at = Travel.stand(body);
        own.told(snapshot(body, header, run, at, 0));
        for (int tick = 1; tick <= 6; tick++) {
            if (tick == 2)
                own.told(snapshot(body, header, run, at.at(at.feet().add(run.stepped(2))), 2));
            helper.assertTrue(own.travel(), "lost step " + tick);
            own.tick(tick);
            helper.assertTrue(
                    Math.abs(body.getY() - floor - run.stepped(tick).y) < .00001,
                    "height at " + tick + " was " + (body.getY() - floor));
        }
        helper.assertTrue(body.onGround(), "missed landing");
        helper.succeed();
    }

    private static CommandReply reply(MoveHeader header, int number, CommandReply.Result result) {
        return new CommandReply(
                header,
                number,
                CommandReply.Command.RELEASE,
                number,
                0,
                0,
                1,
                1,
                1,
                0,
                0,
                0,
                0,
                result,
                result.name().toLowerCase(Locale.ROOT));
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aLateTapCannotShowThePredictedReturn(GameTestHelper helper) {
        Player body = player(helper);
        Plan plan = stock(helper, "sword");
        Prediction own = predict(body, plan);
        Run first = own.run();
        RunClock viewer = new RunClock();
        var opening = snapshot(body, header(body, 1, 1, INPUT), first, own.stand(), 0);
        viewer.accept(opening);
        own.told(opening);
        own.tick(7);
        own.press(Graph.Input.LIGHT, Steering.NONE, 12, 0, Optional::empty);
        own.tick(8);
        helper.assertTrue(own.run().node().equals("middle") && own.waiting(), "no buffered return");
        viewer.end(opening.header().visit());
        helper.assertTrue(viewer.display(id -> Optional.of(plan), 8).isEmpty(), "guessed a cut");
        Run fresh =
                Run.begin(2, plan, ask(plan, Graph.From.GROUND, false, 1.6), 20, run -> true)
                        .orElseThrow();
        MoveHeader next =
                new MoveHeader(
                        new Visit(opening.header().visit().actor(), 1, 2, 1), 1, "trial", 12, 12);
        var accepted = snapshot(body, next, fresh, own.stand(), 20);
        helper.assertTrue(viewer.accept(accepted), "lost restart");
        own.told(accepted);
        helper.assertFalse(
                viewer.accept(opening) || viewer.accept(accepted), "stale or duplicate visit");
        Run shown = viewer.display(id -> Optional.of(plan), 26).orElseThrow();
        helper.assertTrue(shown.node().equals("wrath") && shown.start() == 26, "wrong cut");
        viewer.accept(snapshot(body, next, fresh, own.stand(), 21));
        helper.assertTrue(
                viewer.display(id -> Optional.of(plan), 30).orElseThrow().start() == 26, "rewound");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void sixTicksOfDelayDoNotRepeatTheFirstStep(GameTestHelper helper) {
        Player body = player(helper);
        Prediction own = predict(body, stock(helper, "sword"));
        var accepted = snapshot(body, header(body, 1, 1, INPUT), own.run(), own.stand(), 0);
        for (int tick = 1; tick <= 6; tick++) {
            own.travel();
            own.tick(tick);
        }
        own.told(accepted);
        helper.assertTrue(
                own.run().start() == 0 && own.difference().length() < 0.001,
                "mended an identical step");
        own.tick(7);
        own.press(Graph.Input.LIGHT, Steering.NONE, 12, 0, Optional::empty);
        own.tick(8);
        helper.assertTrue(own.run().node().equals("middle"), "rewound input window");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void anOpenerConfirmedAfterItEndedDoesNotStepTwice(GameTestHelper helper) {
        Player body = player(helper);
        Prediction own = predict(body, stock(helper, "sword"));
        MoveHeader server =
                new MoveHeader(
                        new Visit(new Actor(body.getUUID(), 1), 1, 1, 1), 1, "v1", INPUT, INPUT);
        var opening = snapshot(body, server, own.run(), own.stand(), 0);
        for (int tick = 1; tick <= 11; tick++) {
            own.travel();
            own.tick(tick);
        }
        own.told(opening);
        helper.assertTrue(own.run() == null && !own.travel(), "replayed an expired step");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aSnapshotEchoCannotReverseAMend(GameTestHelper helper) {
        Player body = player(helper);
        Prediction own = predict(body, stock(helper, "sword"));
        Run first = own.run();
        var server = header(body, 1, 1, INPUT);
        own.told(snapshot(body, server, first, own.stand(), 0));
        for (int tick = 1; tick <= 5; tick++) {
            own.travel();
            own.tick(tick);
        }
        Stand old = own.stand();
        own.told(snapshot(body, server, first, old.at(old.feet().add(0, 0, .2)), 5));
        own.travel();
        own.tick(6);
        helper.assertTrue(body.position().distanceTo(old.feet()) > .05, "missed correction");
        own.told(snapshot(body, server, first, old, 6));
        helper.assertTrue(own.difference().equals(Vec3.ZERO), "walked back to the echoed position");
        own.told(snapshot(body, server, first, old.at(body.position().add(0, 0, .07)), 6));
        helper.assertTrue(own.difference().length() > .06, "lost a real correction");
        own.told(snapshot(body, server, first, old.at(body.position().add(0, 0, .6)), 6));
        own.travel();
        own.tick(7);
        helper.assertTrue(body.position().distanceTo(old.feet()) > Walk.NEAR, "short mend");
        own.told(snapshot(body, server, first, old, 7));
        helper.assertTrue(
                own.difference().equals(Vec3.ZERO), "reversed a larger mend after release");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void confirmingALinkKeepsTheDistanceActuallyTravelled(GameTestHelper helper) {
        Player body = player(helper);
        Prediction own = predict(body, stock(helper, "sword"));
        var first = header(body, 1, 1, INPUT);
        own.told(snapshot(body, first, own.run(), own.stand(), 0));
        own.tick(7);
        own.press(Graph.Input.LIGHT, Steering.NONE, 12, 0, Optional::empty);
        own.tick(8);
        Run middle = own.run();
        MoveHeader next =
                new MoveHeader(new Visit(first.visit().actor(), 1, 2, 1), 1, "trial", 12, 12);
        var accepted = snapshot(body, next, middle, own.stand(), 8);
        // The body stayed put through the whole drawn step.
        for (int tick = 9; tick <= 14; tick++) own.tick(tick);
        own.told(accepted);
        helper.assertTrue(
                !own.waiting() && own.difference().length() < .001, "replayed blocked travel");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void predictedGuardEndsTravelAndTheReturn(GameTestHelper helper) {
        Player body = player(helper);
        Prediction own = predict(body, sword(helper));
        own.tick(7);
        own.press(Graph.Input.LIGHT, Steering.NONE, 12, 0, Optional::empty);
        own.guard();
        own.rollRefused();
        helper.assertFalse(own.travel(), "orphan step");
        own.tick(8);
        helper.assertTrue(own.run() == null, "returned after guarding");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void correctionKeepsOnlyALegalReturn(GameTestHelper helper) {
        Player body = player(helper);
        Plan plan = sword(helper);
        // Tick seven now fits the half-speed buffer. A slower cut still drops it.
        for (double speed : new double[] {1.6, 0.8, 0.6}) {
            Prediction own = predict(body, plan);
            own.tick(7);
            own.press(Graph.Input.LIGHT, Steering.NONE, 12, 0, Optional::empty);
            Run accepted =
                    Run.begin(1, plan, ask(plan, Graph.From.GROUND, false, speed), 0, run -> false)
                            .orElseThrow();
            var correction = snapshot(body, header(body, 1, 1, 11), accepted, own.stand(), 7);
            own.told(correction);
            own.told(correction);
            own.tick((long) Math.ceil(accepted.end()));
            if (speed >= 0.8) {
                helper.assertTrue(
                        own.run() != null
                                && own.run().action() == 2
                                && own.run().node().equals("middle"),
                        "lost or doubled the return");
            } else {
                helper.assertTrue(own.run() == null, "the slower cut wasn't ready for a return");
            }
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void lateTurnGuardAndOldEnd(GameTestHelper helper) {
        Player body = player(helper);
        Plan plan = sword(helper);
        Prediction own = predict(body, plan);
        Run server =
                Run.begin(1, plan, ask(plan, Graph.From.GROUND, true, 2), 0, run -> false)
                        .orElseThrow();
        Stand here = new Stand(body.position().add(0.5, 0, 0), 91, 7);
        var first = snapshot(body, header(body, 1, 1, 10), server, here, 4);
        RunClock viewer = new RunClock();
        helper.assertTrue(viewer.accept(first), "late turn rejected");
        own.tick(4);
        own.told(first);
        helper.assertTrue(
                own.stand().equals(here)
                        && own.run().way() == server.way()
                        && own.run().timing().equals(server.timing()),
                "owner kept prediction");
        Run remote =
                RunClock.restore(first.active().orElseThrow(), id -> Optional.of(plan), 50 - 4)
                        .orElseThrow();
        var blow = server.part().blows().getFirst();
        helper.assertTrue(
                remote.edge(blow, viewer.latest().at(), 50).equals(server.edge(blow, here, 4))
                        && own.run().edge(blow, own.stand(), 4).equals(server.edge(blow, here, 4)),
                "late steel");
        var contact =
                new ContactMessage(
                        new Contact(
                                body.getId(), 1, blow.id(), Graph.Side.MAIN, 4, 42, here.feet()),
                        true,
                        Optional.of(first.header().visit()));
        helper.assertTrue(viewer.first(contact) && !viewer.first(contact), "duplicate contact");
        var again = snapshot(body, header(body, 1, 2, 10), server, here, 4);
        helper.assertTrue(
                viewer.accept(again)
                        && !viewer.end(first.header().visit())
                        && !viewer.accept(first),
                "old visit won");
        var guard =
                new SnapshotMessage(
                        body.getId(),
                        header(body, 2, 2, 12),
                        5,
                        here,
                        true,
                        false,
                        false,
                        0,
                        Vec3.ZERO,
                        SnapshotMessage.Protection.NONE,
                        SnapshotMessage.Guard.WEAPON,
                        "guard",
                        List.of(),
                        Optional.empty());
        own.told(reply(first.header(), 12, CommandReply.Result.ACCEPTED));
        own.told(guard);
        own.told(reply(guard.header(), 11, CommandReply.Result.STALE));
        own.told(again);
        RunClock late = new RunClock();
        helper.assertTrue(
                own.run() == null
                        && viewer.accept(guard)
                        && late.accept(guard)
                        && late.latest().guard() == SnapshotMessage.Guard.WEAPON
                        && !late.accept(again)
                        && !viewer.first(contact),
                "revived after guard");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void rejectionAndHistoryGap(GameTestHelper helper) {
        Player body = player(helper);
        Prediction own = predict(body, sword(helper));
        MoveHeader gap = header(body, 1, 1, 10);
        own.told(reply(gap, 12, CommandReply.Result.REFUSED));
        helper.assertTrue(own.run() != null, "12 refused 11");
        for (int number = 13; number <= 76; number++) {
            own.told(reply(gap, number, CommandReply.Result.ACCEPTED));
        }
        helper.assertTrue(own.needsSnapshot() && !own.needsSnapshot(), "resync on overflow");
        own.told(reply(header(body, 1, 1, 76), 11, CommandReply.Result.STALE));
        helper.assertTrue(own.run() == null, "stale 11 survived");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void sameNodeTakesTheServersBranch(GameTestHelper helper) {
        Player body = player(helper);
        Plan plan = sword(helper);
        Stand start = Travel.stand(body);
        Ask opposite = ask(plan, Graph.From.GROUND, false, 1.6);
        Ask mirrored = ask(plan, Graph.From.SPRINT, true, 1.6);
        Ask faster = ask(plan, Graph.From.SPRINT, false, 2);
        for (int action : new int[] {1, 7}) {
            for (Ask answer : List.of(opposite, mirrored, faster)) {
                Prediction own = predict(body, plan);
                Run before = own.run();
                Run server = Run.begin(action, plan, answer, 0, run -> false).orElseThrow();
                own.told(RunMessage.of(body.getId(), INPUT, server, start, 0));
                Run after = own.run();
                Prediction subscriber = predict(body, plan);
                var visit = new Visit(new Actor(body.getUUID(), 1), 1, action, 1);
                subscriber.told(
                        snapshot(
                                body,
                                new MoveHeader(visit, 1, "v1", INPUT, INPUT),
                                server,
                                start,
                                0));
                helper.assertTrue(
                        subscriber.run().action() == action
                                && tip(subscriber.run(), start, 4).distanceTo(tip(server, start, 4))
                                        < 1.0E-6,
                        "snapshot disagreed for " + answer);
                String trial = "action " + action + ", " + answer;
                helper.assertTrue(
                        after.action() == action && after.node().equals(server.node()), trial);
                helper.assertTrue(
                        after.way() == server.way()
                                && after.ask().mirrored() == answer.mirrored()
                                && after.ask().speed() == answer.speed()
                                && after.timing().equals(server.timing()),
                        trial);
                helper.assertTrue(after.pose("main", 4).equals(server.pose("main", 4)), trial);
                Vec3 predicted = tip(before, start, 4);
                Vec3 accepted = tip(server, start, 4);
                helper.assertTrue(tip(after, start, 4).distanceTo(accepted) < 1.0E-6, trial);
                if (answer.equals(opposite)) {
                    helper.assertTrue(before.way() == 0 && server.way() == 1, trial);
                    helper.assertTrue(before.pose("main", 4).equals(server.pose("main", 4)), trial);
                    helper.assertTrue(
                            predicted.subtract(accepted).distanceTo(new Vec3(1, 0, 0)) < 1.0E-6,
                            trial);
                } else {
                    helper.assertTrue(predicted.distanceTo(accepted) > 0.01, trial);
                }
            }
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void anotherNodeReplacesThePrediction(GameTestHelper helper) {
        Player body = player(helper);
        Prediction own = predict(body, sword(helper));
        Run middle = own.run().linked("middle", Steering.NONE, 0);
        own.told(RunMessage.of(body.getId(), INPUT, middle, own.stand(), 0));
        helper.assertTrue(
                own.run().node().equals("middle") && own.run().action() == middle.action(),
                "middle was not adopted");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void sameNodeTakesTheServersWayPastTheEnemy(GameTestHelper helper) {
        Player body = player(helper);
        var enemy = helper.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(4.5, 2, 3.5));
        Prediction own = predict(body, stock(helper, "passing_cut"));
        Stand start = own.stand();
        Run server = own.run();
        own.travel();
        own.tick(1);
        Run left = own.run();
        helper.assertTrue(
                left.passes() && left.passed().way().get(1).x > 0, "expected a left pass");

        // Only the server sees the wall when choosing its route.
        for (int z = 0; z < 9; z++) {
            helper.setBlock(new BlockPos(5, 2, z), Blocks.STONE);
            helper.setBlock(new BlockPos(5, 3, z), Blocks.STONE);
        }
        Run.Passed right = Pass.find(server, start, body, Crowd.of(body), new WorldRoom(body));
        helper.assertTrue(
                right.body() == enemy.getId() && right.way().get(1).x < 0, "expected a right pass");
        server = server.passing(right);
        own.told(RunMessage.of(body.getId(), INPUT, server, start, 1));
        helper.assertTrue(right.same(own.run().passed()), "kept the left route");
        Stand remote = own.stand();
        for (int tick = 2; tick <= 20; tick++) {
            own.travel();
            own.tick(tick);
            if (tick == 10) {
                var late = snapshot(body, header(body, 1, 1, INPUT), server, own.stand(), tick);
                RunClock viewer = new RunClock();
                helper.assertTrue(viewer.accept(late), "mid-turn snapshot");
                remote = viewer.latest().at();
            } else {
                remote = Onlooker.player(server, remote, body, tick);
            }
            helper.assertTrue(
                    Math.abs(Mth.wrapDegrees(remote.yaw() - own.stand().yaw())) < 1.0E-6,
                    "observer lost the turn at " + tick);
            Vec3 expected = start.feet().add(server.passedBy(tick));
            helper.assertTrue(
                    body.position().distanceTo(expected) < 0.01,
                    "off route at " + tick + ": " + body.position() + " expected " + expected);
        }
        helper.assertTrue(
                Math.abs(Mth.wrapDegrees(own.stand().yaw() - 180)) < 2,
                "facing " + own.stand().yaw());
        helper.succeed();
    }
}
