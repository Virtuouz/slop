package io.github.virtuouz.slop.combat.impl.move;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.effect.Meetings;
import io.github.virtuouz.slop.combat.impl.effect.Meetings.Kind;
import io.github.virtuouz.slop.combat.impl.effect.Strokes;
import io.github.virtuouz.slop.combat.impl.effect.Wake;
import io.github.virtuouz.slop.combat.impl.pose.TrailPath.Cut;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.DoubleFunction;
import java.util.function.IntFunction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** The light behind the blades of moves, and what their hits show. */
class EffectsTest {
    private static final double LIFE = 4;

    private static Run run(String move) {
        Plan plan = Trace.plan(move);
        Ask ask = new Ask(plan.id(), 2, 1, 1, false, Set.of(Graph.From.GROUND), Steering.NONE);
        return Run.begin(7, plan, ask, 100, leap -> true).orElseThrow();
    }

    /** So many degrees a tick around the feet. */
    private static DoubleFunction<Cut> spin(double degrees) {
        return time -> {
            double turn = Math.toRadians(degrees * time);
            Vec3 out = new Vec3(Math.cos(turn), 0, Math.sin(turn));
            return new Cut(time, out.scale(0.6), out.scale(1.5));
        };
    }

    private record Piece(Wake.Mark from, double fromAge, Wake.Mark to, double toAge) {}

    private static List<Piece> pieces(Wake wake, double now) {
        List<Piece> pieces = new ArrayList<>();
        wake.draw(now, LIFE, (a, ageA, b, ageB) -> pieces.add(new Piece(a, ageA, b, ageB)));
        return pieces;
    }

    private static List<Piece> filmed(DoubleFunction<Cut> path, double until, double every) {
        Wake wake = new Wake();
        for (double now = 0; now < until; now += every) {
            wake.follow(now, 0, LIFE, path, time -> 1);
        }
        wake.follow(until, 0, LIFE, path, time -> 1);
        return pieces(wake, until);
    }

    @Test
    void theLightIsTheSameAtAnyFrameRate() {
        List<Piece> smooth = filmed(spin(70), 3.3, 1 / 7.2);
        for (double every : new double[] {1 / 3.0, 0.61, 2.9}) {
            List<Piece> other = filmed(spin(70), 3.3, every);
            assertEquals(smooth.size(), other.size());
            for (int i = 0; i < smooth.size(); i++) {
                Wake.Mark a = smooth.get(i).to;
                Wake.Mark b = other.get(i).to;
                assertTrue(a.cut().tip().distanceTo(b.cut().tip()) < 1e-6);
                assertEquals(a.lit(), b.lit(), 1e-6);
            }
        }
    }

    @Test
    void aFastTurnHasManyPlacesAndStaysOpen() {
        for (double degrees : new double[] {90, 200, 500}) {
            List<Piece> all = filmed(spin(degrees), 12, 1 / 3.0);
            double angle = 0;
            for (Piece piece : all) {
                double part = 360 * (piece.to.turned() - piece.from.turned());
                assertTrue(part <= 360.0 / Wake.PER_TURN + 1e-6, "A corner of " + part);
                angle += part;
            }
            assertTrue(angle < 0.8 * 360, "Closed after " + angle);
            assertTrue(all.getFirst().fromAge > 0.9, "Ends at once");
        }
    }

    @Test
    void itBeginsThin() {
        Wake wake = new Wake();
        wake.follow(1, 0, LIFE, spin(90), time -> 1);
        List<Piece> all = pieces(wake, 1);
        assertEquals(0, all.getFirst().from.lit());
        for (Piece piece : all) {
            assertTrue(piece.to.lit() - piece.from.lit() < 0.15);
        }
    }

    @Test
    void whatIsLeftFadesAfterTheEnd() {
        Wake wake = new Wake();
        wake.follow(5.03, 0, LIFE, spin(40), time -> 1);
        int before = pieces(wake, 5.03).size();
        wake.rest(5.05, LIFE);
        assertTrue(pieces(wake, 5.05).size() >= before - 1, "Gone at once");
        double age = 0;
        for (double now = 5.1; now < 9; now += 0.3) {
            wake.rest(now, LIFE);
            List<Piece> left = pieces(wake, now);
            assertFalse(left.isEmpty());
            assertTrue(left.getLast().toAge > age);
            age = left.getLast().toAge;
        }
        wake.rest(9.1, LIFE);
        assertTrue(wake.isEmpty());
    }

    @Test
    void aJumpLeavesNothingBetween() {
        DoubleFunction<Cut> path =
                time -> {
                    Vec3 at = new Vec3(time < 2.03 ? 0 : 20, 0, time);
                    return new Cut(time, at, at.add(1, 0, 0));
                };
        for (Piece piece : filmed(path, 3, 1 / 3.0)) {
            assertTrue(piece.from.cut().tip().distanceTo(piece.to.cut().tip()) < 1);
        }
    }

    @Test
    void aThrustIsToldFromACut() {
        DoubleFunction<Cut> thrust =
                time -> new Cut(time, new Vec3(0, 1, time), new Vec3(0.05, 1, time + 1));
        assertEquals(1, filmed(thrust, 2, 0.3).getLast().to.stabs(), 1e-6);
        // Pulled back, the point leads no more.
        DoubleFunction<Cut> back =
                time -> new Cut(time, new Vec3(0, 1, -time), new Vec3(0.05, 1, 1 - time));
        assertTrue(filmed(back, 2, 0.3).isEmpty(), "Light on the way back");
        assertEquals(0, filmed(spin(60), 2, 0.3).getLast().to.stabs());
    }

    @Test
    void theLightLiesOnTheServersPathAcrossNodes() {
        Run first = run("pair");
        // The blade waits as the node changes, but the body goes on.
        IntFunction<Stand> stand = tick -> new Stand(new Vec3(3, 64, 0.4 * tick), 30, 5);
        Seen seen = new Seen(first, stand.apply(100), 100);
        Strokes strokes = new Strokes(Graph.Side.MAIN);
        Wake wake = new Wake();
        Vec3 inside = new Vec3(0, 0, 0.5);
        Vec3 tip = new Vec3(0, 0, 0.96);
        DoubleFunction<Cut> path =
                time -> {
                    String track = strokes.track(time);
                    Vec3 at = seen.at(track, tip, time);
                    return at == null ? null : new Cut(time, seen.at(track, inside, time), at);
                };
        int lit = 0;
        boolean across = false;
        for (int tick = 101; tick <= 125; tick++) {
            seen.moved(stand.apply(tick), tick);
            if (tick == 121) {
                seen.follow(first.linked("lift", Steering.NONE, 120.04));
            }
            strokes.follow(seen.run());
            wake.follow(tick, strokes.start(), LIFE, path, time -> 1);
            for (Piece piece : pieces(wake, tick)) {
                Cut cut = piece.to.cut();
                Vec3 real = seen.at("main", tip, cut.time());
                assertTrue(real.distanceTo(cut.tip()) < 1e-9, "Beside the blade at " + cut.time());
                lit++;
                across |= piece.from.cut().time() < 120.04 && cut.time() > 120.04;
            }
        }
        assertTrue(lit > 50);
        assertTrue(across, "The light broke between the nodes");
    }

    @Test
    void aThrownWeaponIsOnItsOwnPath() {
        Run run = run("return");
        Strokes strokes = new Strokes(Graph.Side.MAIN);
        strokes.follow(run);
        assertEquals("main", strokes.track(run.time(21)));
        assertEquals("reaper", strokes.track(run.time(30)));
        assertEquals("main", strokes.track(run.time(59)));
        assertEquals(1, strokes.glow(run.time(30)));
        // Between out and back it hurts nobody, but one still sees where it is.
        double between = strokes.glow(run.time(40));
        assertTrue(between > 0.3 && between < 0.6);
        // A wall kept it in the hand.
        strokes.follow(run.kept());
        assertFalse(strokes.loose(run.time(30)));
        assertEquals("main", strokes.track(run.time(30)));
        Strokes other = new Strokes(Graph.Side.OFF);
        other.follow(run);
        assertEquals(0, other.glow(run.time(30)));
    }

    @Test
    void aBlowThatNeverCameLeavesNothing() {
        Run run = run("pair");
        Strokes strokes = new Strokes(Graph.Side.OFF);
        strokes.follow(run);
        assertEquals(1, strokes.glow(run.time(9)));
        // The off hand's blow at 8 was still to come.
        strokes.follow(run.linked("lift", Steering.NONE, 105));
        assertEquals(0, strokes.glow(109));
    }

    private static Contact contact(int action, String blow, int victim, double x) {
        return new Contact(1, action, blow, Graph.Side.MAIN, 3, victim, new Vec3(x, 0, 0));
    }

    @Test
    void contactAndImpactAreShownOnce() {
        Meetings meetings = new Meetings();
        // Both hands in one tick, which the server tells as one impact of the later blow.
        meetings.hurt(contact(7, "a", 5, 1), 0, 10, 10.5);
        meetings.hurt(contact(7, "b", 5, 2), 1, 10, 10.5);
        meetings.hurt(contact(7, "a", 6, 3), 0, 10, 10.5);
        Meetings.Answer both = meetings.impact(1, 7, 1, 5);
        assertEquals(Kind.MET, both.kind());
        assertEquals(new Vec3(2, 0, 0), both.place());
        // The other victim got no impact.
        assertEquals(10.5, both.at());
        assertEquals(
                List.of(new Meetings.Plain(contact(7, "a", 6, 3), 10.5)), meetings.unanswered(10));
        assertTrue(meetings.unanswered(11).isEmpty());
        // It comes too late: the sparks were there already.
        assertEquals(Kind.LATE, meetings.impact(1, 7, 0, 6).kind());
        // The same victim again, by a later blow.
        meetings.hurt(contact(7, "c", 5, 4), 2, 12, 12.5);
        assertEquals(new Vec3(4, 0, 0), meetings.impact(1, 7, 2, 5).place());
        // An impact doesn't take the contact of a blow after it.
        meetings.hurt(contact(7, "c", 8, 4), 2, 12, 12.5);
        assertEquals(Kind.ALONE, meetings.impact(1, 7, 1, 8).kind());
    }

    @Test
    void nothingIsShownBeforeTheBladeIsThere() {
        Run run = run("pair");
        Contact hit = contact(7, "a", 5, 0);
        // It hit at 103, and the box is a little bigger than the body.
        double wait = Meetings.wait(hit, run, 102.25);
        assertTrue(wait > 0.75 && wait < 1.5, "Waits " + wait);
        assertEquals(0, Meetings.wait(hit, run, 104));
        assertTrue(Meetings.wait(hit, run, 60) < 3, "Waits forever");
        // Nobody knows where the blade is.
        assertEquals(0, Meetings.wait(hit, null, 102.25));
        assertEquals(0, Meetings.wait(contact(8, "a", 5, 0), run, 102.25));
        assertEquals(0, Meetings.wait(contact(7, "c", 5, 0), run, 102.25));
    }

    @Test
    void sparksAreOnTheSideOfWhoStrikes() {
        AABB body = new AABB(2, 0, -2, 6, 4, 2);
        Vec3 deep = new Vec3(3.5, 1, 0);
        assertEquals(new Vec3(2, 1, 0), Meetings.surface(body, new Vec3(0, 1, 0), deep));
        // From inside it, or beside it, there is no such side.
        assertEquals(deep, Meetings.surface(body, new Vec3(2.5, 1, 0), deep));
        Vec3 beside = new Vec3(1.9, 1, 0);
        assertEquals(beside, Meetings.surface(body, new Vec3(0, 1, 0), beside));
    }

    @Test
    void onlyAFastBladeLeavesLight() {
        // A blade raised and turned at the end of a wind-up, and one that cuts.
        assertTrue(filmed(spin(8), 3, 0.3).isEmpty(), "Light from the wind-up");
        assertEquals(1, filmed(spin(50), 3, 0.3).getLast().to.lit(), 1e-6);
    }

    @Test
    void aSwingHasNoContact() {
        Meetings meetings = new Meetings();
        meetings.hurt(contact(7, "a", 5, 1), 0, 10, 10.5);
        for (Meetings.Answer other :
                List.of(
                        meetings.impact(1, 8, 0, 5),
                        meetings.impact(2, 7, 0, 5),
                        meetings.impact(1, 7, 0, 4))) {
            assertEquals(Kind.ALONE, other.kind());
            assertNull(other.place());
        }
        // Much later the same numbers mean a swing.
        meetings.unanswered(10);
        meetings.unanswered(15);
        assertEquals(Kind.ALONE, meetings.impact(1, 7, 0, 5).kind());
    }

    @Test
    void theFirstHitHoldsAndOneThatInterruptsDoesAgain() {
        Meetings meetings = new Meetings();
        Run run = run("pair");
        assertEquals(0.58, meetings.hold(contact(7, "a", 5, 0), run).orElseThrow());
        assertTrue(meetings.hold(contact(7, "a", 6, 0), run).isEmpty());
        assertTrue(meetings.hold(contact(7, "b", 5, 0), run).isEmpty());
        // Another action.
        Run next = run.linked("lift", Steering.NONE, 110);
        assertTrue(meetings.hold(contact(7, "b", 5, 0), next).isEmpty());
        assertEquals(0.58, meetings.hold(contact(8, "c", 5, 0), next).orElseThrow());
        assertTrue(meetings.hold(contact(8, "c", 5, 0), null).isEmpty());
        assertEquals(1, Meetings.place(run, "b"));

        Run last = second(true, Optional.empty());
        String first = last.part().blows().getFirst().id();
        String end = last.part().blows().getLast().id();
        assertEquals(0.58, meetings.hold(contact(9, first, 5, 0), last).orElseThrow());
        assertEquals(0.58, meetings.hold(contact(9, end, 5, 0), last).orElseThrow());
        assertTrue(meetings.hold(contact(9, end, 6, 0), last).isEmpty());
    }

    @Test
    void anExplicitStopWorksOnceOnANonInterruptingSecondBlow() {
        for (double ticks : List.of(0.0, .2, 1.2)) {
            Meetings meetings = new Meetings();
            Run run = second(false, Optional.of(ticks));
            String first = run.part().blows().getFirst().id();
            String end = run.part().blows().getLast().id();
            assertEquals(.58, meetings.hold(contact(9, first, 5, 0), run).orElseThrow());
            assertEquals(ticks, meetings.hold(contact(9, end, 5, 0), run).orElseThrow());
            assertTrue(meetings.hold(contact(9, end, 6, 0), run).isEmpty());
        }
    }

    private static Run second(boolean interrupts, Optional<Double> stop) {
        Run run =
                run("pair").linked("cross", Steering.NONE, 120).linked("cross", Steering.NONE, 140);
        Graph graph = run.plan().graph();
        Graph.Node node = run.part();
        Graph.Blow b = node.blows().getLast();
        Graph.Blow hard =
                new Graph.Blow(
                        b.id(),
                        b.at(),
                        b.track(),
                        b.edge(),
                        b.radius(),
                        b.damage(),
                        b.stagger(),
                        interrupts,
                        b.cue(),
                        b.contact(),
                        new Graph.Impact(
                                b.sound(),
                                b.impact().pushDirection(),
                                b.impact().pushStrength(),
                                stop),
                        b.swing());
        Graph.Node other =
                new Graph.Node(
                        node.ticks(),
                        node.clip(),
                        node.from(),
                        node.rest(),
                        node.turn(),
                        node.tilt(),
                        node.rollUntil(),
                        node.step(),
                        node.steer(),
                        node.links(),
                        node.flight(),
                        node.thrown(),
                        List.of(node.blows().getFirst(), hard),
                        node.distance());
        var nodes = new HashMap<>(graph.nodes());
        nodes.put("cross", other);
        Graph changed =
                new Graph(
                        graph.clock(),
                        graph.ways(),
                        graph.edges(),
                        nodes,
                        graph.shoulders(),
                        graph.keep());
        Plan plan = new Plan(run.plan().id(), changed, run.plan().paths());
        return Run.at(9, plan, run.ask(), "cross", -1, run.steered(), 140, 0, 0, false);
    }
}
