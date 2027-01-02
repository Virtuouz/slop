package io.github.virtuouz.slop.combat.impl.clip;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.api.StepWay;
import io.github.virtuouz.slop.combat.impl.move.Ask;
import io.github.virtuouz.slop.combat.impl.move.BladePath;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Plan;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Track;
import io.github.virtuouz.slop.combat.impl.pose.Inertia;
import io.github.virtuouz.slop.combat.impl.pose.Stance;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class PlayingTest {
    private static final ResourceLocation ID = ResourceLocation.parse("test:move");
    private static final String GRAPH =
            """
            {
              "ways": [{"from": "sprint", "to": "triple"}, {"from": "leap", "to": "fly"}, {"from": "air", "to": "strafe"}, {"to": "one"}],
              "edges": {"blade": [[0, 0, 0.2], [0, 0, 1]]},
              "nodes": {
                "one": {"ticks": 8, "clip": "test:whole", "rest": [30, 40],
                  "links": [{"on": "light", "to": "two"}, {"on": "heavy", "to": "far"}],
                  "blows": [{"id": "a", "at": [4, 5], "track": "main", "edge": "blade",
                    "radius": 0.1, "damage": 1}]},
                "triple": {"ticks": 12, "clip": "test:whole", "blows": [
                  {"id":"low","at":[2,3],"contact":2.5,"track":"main","edge":"blade","radius":0.1,"damage":0.25},
                  {"id":"high","at":[5,6],"contact":5.5,"track":"main","edge":"blade","radius":0.1,"damage":0.25},
                  {"id":"slam","at":[9,10],"contact":10,"track":"main","edge":"blade","radius":0.1,"damage":0.5}]},
                "two": {"ticks": 8, "clip": "test:whole", "from": 8},
                "far": {"ticks": 8, "clip": "test:other"},
                "strafe": {"ticks": 8, "clip": "test:other",
                  "step": [[0,0,0,0],[4,1,0,0.5],[8,-1,0,1]],
                  "lift": [[2,0],[4,0.5],[6,0]]},
                "fly": {"ticks": 12, "clip": "test:whole", "step": [[2, 0, 0, 0], [6, 0, 1, 1], [10, 0, 0, 2]],
                  "flight": {"launch": 2, "land": [6, 12], "to": "land"}},
                "land": {"ticks": 8, "clip": "test:whole", "from": 12}
              }
            }
            """;

    private final Playing playing = new Playing();
    private final Plan plan;

    PlayingTest() {
        plan = makePlan(GRAPH);
    }

    private static Plan makePlan(String source) {
        Graph graph =
                Graph.CODEC
                        .parse(
                                com.mojang.serialization.JsonOps.INSTANCE,
                                com.google.gson.JsonParser.parseString(source))
                        .getOrThrow();
        Track still =
                new Track(
                        List.of(
                                new Track.Key(0, 0, 1, 0, 0, 0, 0, 1),
                                new Track.Key(40, 0, 1, 0, 0, 0, 0, 1)));
        BladePath path = new BladePath(Map.of("main", still));
        return Plan.of(ID, graph, id -> path).getOrThrow();
    }

    private Run run(String node, double start) {
        Ask ask = new Ask(ID, 1, 1, 1, false, Set.of(), Steering.NONE);
        return Run.at(1, plan, ask, node, -1, StepWay.NONE, start, 0, 0, false);
    }

    /** As the game does: a tick, and then the frames up to its end. */
    @Nullable
    private Playing.Now tick(long tick, @Nullable Run run) {
        playing.tick(tick, run, false);
        Playing.Now now = null;
        for (int i = 1; i <= 8; i++) {
            now = playing.at(tick - 1 + i / 8.0);
        }
        return now;
    }

    @Test
    void lateralRouteReversesInFlightWithoutChangingTheWeapon() {
        var run = run("strafe", 100);
        assertEquals(1, run.stepped(104).x);
        assertEquals(.5, run.stepped(105).x);
        assertEquals(0, run.stepped(106).x);
        assertEquals(.25, run.stepped(105).y);
        assertEquals(.625, run.stepped(105).z);
        assertEquals(0, run.stepped(107).y);
        assertEquals(run.pose("main", 100), run.pose("main", 105));
    }

    @Test
    void pickupContinuesVelocityAcrossAnEarlyLink() {
        for (int rate : List.of(3, 4, 8)) {
            var pickup = new Preview.Pickup(run -> 2);
            pickup.playing.tick(101, run("far", 100), false);
            for (int i = -2; i <= 2 * rate; i++) {
                if (i == 0) pickup.playing.tick(107, run("one", 106), false);
                double time = 106 + (double) i / rate;
                var now = pickup.playing.at(time);
                float x = i < 0 ? (float) (time - 106) : 5;
                var q = new Quaternionf();
                var axis = new Vector3f(0, 0, 1);
                var hand = new Stance.Hand(new Vector3f(x, 0, 0), axis, q);
                var leg = new Stance.Foot(new Vector3f(), axis);
                var drawing = new Stance(new Vector3f(), q, q, q, hand, hand, leg, leg);
                var pose = pickup.pose(now, time, drawing, false, false);
                if (i == 0) assertEquals(0, pose.other().fist().x, 1e-5);
                if (i == 2 * rate) assertEquals(5, pose.main().fist().x, 1e-5);
            }
        }
    }

    @Test
    void snapshotsRebaseTheDisplayedSampleWithoutRestartingTheBlend() {
        Run one = run("one", 100);
        tick(108, one);
        Run two = run("two", 108);
        assertEquals(9, tick(109, two).tick());
        // Same visit, now reported a tick older. New snapshots keep arriving.
        double previous = 9;
        for (int i = 1; i <= 24; i++) {
            double time = 109 + i / 8.0;
            if (i % 8 == 1) playing.tick((long) Math.ceil(time), run("two", 107), false);
            var now = playing.at(time);
            assertEquals(0, now.change());
            assertTrue(now.tick() > previous && now.tick() - previous < .2);
            assertEquals(now.tick(), 8 + now.run().tick(now.sample(time)), 1e-8);
            previous = now.tick();
        }
        assertEquals(13, previous, 1e-8);
    }

    @Test
    void fractionalCatchKeepsItsEntryAndOnlySpreadsMissedTime() {
        Run first = run("one", 100);
        tick(105, first);
        var next = first.linked(plan, first.ask(), "far", 105.25, 1.5, false);
        playing.tick(106, next, false);
        assertEquals(first, playing.at(105.125).run());
        assertEquals(1.5, playing.at(105.25).tick(), 1e-8);
        assertEquals(2.25, playing.at(106).tick(), 1e-8);
        // A different start for that same catch arrives during the pickup.
        var revised = first.linked(plan, first.ask(), "far", 104.25, 1.5, false);
        playing.tick(107, revised, false);
        var middle = playing.at(107);
        assertEquals(1, middle.change());
        assertTrue(middle.tick() > 3.25 && middle.tick() < 4.25);
        assertEquals(6.25, playing.at(109).tick(), 1e-8);
    }

    @Test
    void lateLinkStartsAtTheCatchEvenIfTheServerHasMovedOn() {
        Run first = run("one", 100);
        tick(106, first);
        var late = first.linked(plan, first.ask(), "far", 105.25, 1.5, false);
        playing.tick(107, late, false);
        assertEquals(1.5, playing.at(106.00001).tick(), .001);
        assertEquals(5.25, playing.at(109).tick(), 1e-8);
    }

    @Test
    void fourTicksBackFromPredictedLiftDoesNotReplayTheFinisher() {
        Run early = run("far", 100);
        tick(106, early);
        Run confirmed = run("far", 104);
        double previous = 6;
        for (int i = 1; i <= 48; i++) {
            double time = 106 + i / 8.0;
            if (i % 8 == 1) playing.tick((long) Math.ceil(time), confirmed, false);
            var shown = playing.at(time);
            assertTrue(shown.tick() >= previous);
            assertEquals(0, shown.change());
            previous = shown.tick();
        }
        assertEquals(8, previous, 1e-8);
    }

    @Test
    void aCorrectionInEitherDirectionKeepsInertialMotionForward() {
        var history = new Inertia<Stance>(Stance::mended);
        Run first = run("one", 100);
        Run next = run("far", 106);
        Stance prior = null;
        for (int i = 0; i <= 80; i++) {
            double time = 105 + i / 8.0;
            if (i % 8 == 0) {
                Run current = i < 8 ? first : i < 16 ? next : run("far", i < 24 ? 105 : 106.5);
                playing.tick((long) time + 1, current, false);
            }
            var now = playing.at(time);
            double joint = now.tick() + (now.run() == first ? 0 : 6);
            var turn = new Quaternionf().rotationY((float) joint / 10);
            var direction = turn.transform(new Vector3f(0, 0, 1));
            var arm = new Stance.Hand(direction, direction, turn, turn);
            var leg = new Stance.Foot(direction, direction);
            var drawing = new Stance(direction, turn, turn, turn, arm, arm, leg, leg, turn, 1);
            var shown = history.at(now.change(), time, playing.blendEnd(), drawing, Stance::mended);
            if (prior != null) {
                var before = channels(prior);
                var after = channels(shown);
                for (int j = 0; j < before.size(); j++) {
                    assertTrue(
                            (time <= 114.5
                                    ? after.get(j).x > before.get(j).x
                                    : after.get(j).x == before.get(j).x),
                            "Reversal at " + time + " on " + j);
                }
            }
            if (time == 111) assertEquals(Math.sin(1.05), shown.hips().x, 1e-6);
            prior = shown;
        }
        assertEquals(Math.sin(1.4), prior.hips().x, 1e-6);
    }

    private static List<Vector3f> channels(Stance pose) {
        var values =
                new ArrayList<>(
                        List.of(
                                pose.hips(),
                                pose.main().fist(),
                                pose.other().fist(),
                                pose.mainFoot().sole(),
                                pose.otherFoot().sole(),
                                pose.main().elbow(),
                                pose.other().elbow(),
                                pose.mainFoot().knee(),
                                pose.otherFoot().knee()));
        for (var q :
                List.of(
                        pose.pelvis(),
                        pose.chest(),
                        pose.waistTurn(),
                        pose.head(),
                        pose.main().weapon(),
                        pose.other().weapon(),
                        pose.main().wrist(),
                        pose.other().wrist())) {
            values.add(q.transform(new Vector3f(0, 0, 1)));
        }
        return values;
    }

    @Test
    void theBladeIsOnItsPathBeforeItStrikes() {
        Run run = run("one", 100);
        double before = 0;
        for (int tick = 101; tick < 104; tick++) {
            Playing.Now now = tick(tick, run);
            assertTrue(now.weight() > before, "Doesn't come in at " + tick);
            before = now.weight();
        }
        assertEquals(1, before, "Not there half a tick before the blow");
        assertEquals(Playing.Kind.RUNS, playing.at(103).kind());
    }

    @Test
    void aShortBlendPicksUpTheDrawingWithoutAdvancingItsClock() {
        Playing quick = new Playing(run -> 1.25);
        Run first = run("one", 100);
        quick.tick(101, first, false);
        assertTrue(quick.at(101).weight() < 1);
        quick.tick(102, first, false);
        assertEquals(1, quick.at(101.25).weight());
        assertEquals(1.25, quick.at(101.25).tick(), 1.0E-6);
        Run next = run("far", 102);
        quick.tick(103, next, false);
        assertEquals(0, quick.at(102.1).mended());
        quick.tick(104, next, false);
        assertEquals(1, quick.at(103.4).mended());
    }

    @Test
    void aLongMarkerCanUseTheWholeLoadButDoesNotMoveTheBlow() {
        Playing longLoad = new Playing(run -> 6);
        longLoad.tick(101, run("one", 100), false);
        assertEquals(1, longLoad.at(103.5).weight());
        longLoad.at(107.9);
        longLoad.tick(109, run("far", 108), false);
        longLoad.at(108.25);
        assertEquals(114, longLoad.blendEnd());
        assertTrue(longLoad.at(112).mended() < 1);
        assertEquals(1, longLoad.at(114).mended());
    }

    @Test
    void whatIsOneClipGoesOnWithoutBlending() {
        Run one = run("one", 100);
        for (int tick = 101; tick <= 108; tick++) {
            tick(tick, one);
        }
        for (int tick = 109; tick <= 112; tick++) {
            Playing.Now now = tick(tick, run("two", 108));
            assertEquals(0, now.change(), "Blends although nothing jumped");
            assertEquals(1, now.weight());
            assertEquals(tick - 100, now.tick(), 1.0E-6);
        }
    }

    @Test
    void anotherClipTakesTheHandFromTheCatchBeforeLocking() {
        Run far = run("far", 100);
        for (int i = 101; i <= 108; i++) tick(i, far);
        Run one = run("one", 108);
        playing.tick(109, one, false);
        Playing.Now pickup = playing.at(108.1);
        assertEquals(1, pickup.weight());
        assertFalse(pickup.locksHands(108.1));
        assertFalse(tick(111, one).locksHands(111));
        playing.tick(112, one, false);
        assertTrue(playing.at(111.125).locksHands(111.125));
        // A correction just before danger has no time to blend the blade again.
        var late = new Playing.Now(Playing.Kind.RUNS, one, 3.5, 1, 2, 0);
        assertTrue(late.locksHands(111.5));
    }

    @Test
    void theHandsLockForEachPassEvenDuringCorrection() {
        Run run = run("triple", 100);
        var now = new Playing.Now(Playing.Kind.RUNS, run, 0, 1, 2, 0);
        for (double first : List.of(102.0, 105.0, 109.0)) {
            assertFalse(now.locksHands(first - .51));
            assertTrue(now.locksHands(first - .5));
            assertTrue(now.locksHands(first + .99));
            assertFalse(now.locksHands(first + 1));
        }
    }

    @Test
    void anotherClipIsBlendedOver() {
        Run one = run("one", 100);
        for (int tick = 101; tick <= 108; tick++) {
            tick(tick, one);
        }
        Run far = run("far", 108);
        playing.tick(109, far, false);
        Playing.Now now = playing.at(108.1);
        assertEquals(1, now.change());
        assertTrue(now.mended() < 0.1, "Jumps");
        assertEquals(1, tick(112, far).mended(), "Never gets there");
    }

    @Test
    void anEarlyLandingRunsThroughTheRestOfTheFlight() {
        Run fly = run("fly", 100);
        for (int tick = 101; tick <= 107; tick++) {
            tick(tick, fly);
        }
        Run land = fly.landed("land", 107);
        playing.tick(108, land, false);
        double last = 7;
        for (int i = 0; i <= 8; i++) {
            Playing.Now now = playing.at(107 + i / 8.0);
            assertEquals(0, now.change(), "Everything there is in one clip");
            assertTrue(now.tick() >= last, "Goes back");
            last = now.tick();
        }
        assertEquals(13, last, 1.0E-6, "The first tick of the landing");
    }

    @Test
    void itRunsOutThroughTheRest() {
        Run one = run("one", 100);
        for (int tick = 101; tick <= 108; tick++) {
            tick(tick, one);
        }
        // 8 ticks for 8 of the file: as fast as drawn.
        Playing.Now now = tick(112, null);
        assertEquals(Playing.Kind.RESTS, now.kind());
        assertEquals(34, now.tick(), 1.0E-6);
        assertEquals(1, now.weight(), 1.0E-6);
        assertTrue(tick(116, null).weight() < 0.5);
        assertNull(tick(118, null));
        tick(121, null);
        assertTrue(playing.idle(), "Is kept for ever");
    }

    @Test
    void whatIsBrokenOffStaysWhereItWasAndFades() {
        Run one = run("one", 100);
        for (int tick = 101; tick <= 103; tick++) {
            tick(tick, one);
        }
        Playing.Now now = tick(105, null);
        assertEquals(Playing.Kind.RESTS, now.kind());
        assertEquals(5, now.tick(), 1.0E-6);
        now = tick(107, null);
        assertEquals(5, now.tick(), 1.0E-6, "Goes on although it was broken off");
        assertTrue(now.weight() < 1);
        assertNull(tick(110, null));
    }

    @Test
    void aRollEndsTheWayToRest() {
        Run one = run("one", 100);
        for (int tick = 101; tick <= 109; tick++) {
            tick(tick, one);
        }
        tick(110, null);
        playing.tick(111, null, true);
        assertNull(playing.at(115.5));
    }

    @Test
    void lateHeldStepReachesThePlantAtTheBlendEnd() {
        Playing clock = new Playing(r -> 1.5);
        clock.hold(105, run("far", 0));
        clock.at(109);
        clock.hold(110, null);
        clock.tick(112, run("far", 110), false);
        assertEquals(0, clock.at(111).tick(), 1e-8);
        assertEquals(0.75, clock.at(111.25).tick(), 1e-8);
        assertEquals(1.5, clock.at(111.5).tick(), 1e-8);
        assertEquals(2, clock.at(112).tick(), 1e-8);
    }

    @Test
    void whoHoldsOnStandsInTheFirstFrameAndGoesOnFromIt() {
        Run heavy = run("two", 0);
        for (int tick = 100; tick < 110; tick++) {
            playing.hold(tick, heavy);
            tick(tick, null);
        }
        Playing.Now now = playing.at(109);
        assertEquals(Playing.Kind.HELD, now.kind());
        assertEquals(8, now.tick());
        assertEquals(1, now.weight());
        playing.hold(110, null);
        now = tick(111, run("two", 110));
        assertEquals(Playing.Kind.RUNS, now.kind());
        assertEquals(0, now.change(), "The held frame is the first one");
        assertEquals(1, now.weight());
    }

    @Test
    void holdingOnDoesntCutOffANodeThatRuns() {
        Run one = run("one", 100);
        tick(101, one);
        for (int tick = 102; tick <= 107; tick++) {
            playing.hold(tick, run("far", 0));
            assertEquals(Playing.Kind.RUNS, tick(tick, one).kind());
        }
        playing.hold(109, run("far", 0));
        assertEquals(Playing.Kind.HELD, tick(110, null).kind());
    }

    @Test
    void whoComesLateSeesItWhole() {
        Playing.Now now = tick(106, run("one", 100));
        assertNotNull(now);
        assertEquals(6, now.tick(), 1.0E-6);
        assertEquals(1, now.weight());
    }

    @Test
    void visualMarkerCanFinishThePickupBetweenTicks() {
        var run = run("one", 100);
        for (double limit : new double[] {.75, 1.5, 3}) {
            var clock = new Playing(r -> limit);
            clock.tick(101, run, false);
            assertEquals(0, clock.at(100).weight());
            assertEquals(.5, clock.at(100 + limit / 2).weight(), 1e-6);
            var locked = clock.at(100 + limit);
            assertEquals(1, locked.weight(), 1e-6);
            assertEquals(locked, clock.at(100 + limit));
            assertEquals(1, clock.at(104).weight());
            assertEquals(1, clock.at(108).weight());
            assertNull(clock.at(118));
        }
    }

    @Test
    void shortMeasuredRestLeavesTimeForTheGuardJoin() {
        var shortRest = makePlan(GRAPH.replace("[30, 40]", "[30, 33]"));
        var ask = new Ask(ID, 1, 1, 1, false, Set.of(), Steering.NONE);
        var run = Run.at(1, shortRest, ask, "one", -1, StepWay.NONE, 100, 0, 0, false);
        var measured = new Playing(r -> Double.POSITIVE_INFINITY, r -> true);
        for (var clock : List.of(playing, measured)) {
            clock.tick(101, run, false);
            clock.at(104);
            clock.at(108);
        }
        assertNull(playing.at(111));
        assertEquals(33, measured.at(111).tick(), .001);
        assertEquals(.15625, measured.at(111).weight(), .001);
        assertNull(measured.at(112));
    }
}
