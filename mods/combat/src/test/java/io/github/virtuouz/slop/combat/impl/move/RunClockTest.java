package io.github.virtuouz.slop.combat.impl.move;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.move.net.GroundMessage;
import io.github.virtuouz.slop.combat.impl.move.net.MoveHeader;
import io.github.virtuouz.slop.combat.impl.move.net.RunMessage;
import io.github.virtuouz.slop.combat.impl.move.net.SnapshotMessage;
import io.github.virtuouz.slop.combat.impl.move.travel.RunClock;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class RunClockTest {
    private static final Stand STAND = new Stand(Vec3.ZERO, 0, 0);
    private final Plan plan = Trace.plan("steps");

    @Test
    void distinctLandingsInOneVisitSurviveReplay() {
        var actor = new TraceEvent.Actor(new UUID(0, 1), 1);
        var visit = new TraceEvent.Visit(actor, 1, 1, 1);
        var header = new MoveHeader(visit, 1, "test", 0, 0);
        RunClock viewer = new RunClock();
        assertTrue(
                viewer.accept(
                        new SnapshotMessage(
                                1,
                                header,
                                14,
                                STAND,
                                true,
                                false,
                                false,
                                0,
                                Vec3.ZERO,
                                SnapshotMessage.Protection.NONE,
                                SnapshotMessage.Guard.DOWN,
                                "",
                                List.of(),
                                Optional.empty())));
        for (int tick : List.of(4, 13)) {
            var hit =
                    new GroundContact(
                            1,
                            "",
                            Graph.Side.MAIN,
                            tick,
                            tick,
                            tick,
                            Vec3.ZERO,
                            Direction.UP,
                            null,
                            1,
                            1);
            var landing = new GroundMessage(visit, hit);
            assertTrue(viewer.first(landing));
            assertFalse(viewer.first(landing));
        }
    }

    private Run first() {
        Ask ask = new Ask(plan.id(), 1.6, 1, 1, false, Set.of(), Steering.NONE);
        return Run.begin(1, plan, ask, 0, run -> true).orElseThrow();
    }

    private static Run next(Run run) {
        return run.linked(
                switch (run.node()) {
                    case "one" -> "two";
                    case "two" -> "three";
                    default -> "one";
                },
                Steering.NONE,
                run.end());
    }

    /**
     * A hundred nodes over a line that is late by up to {@code uneven} ticks, on a clock that began
     * at 700. Returns how far the last ones are off from an even line.
     */
    private double off(int delay, int uneven, long seed) {
        Random random = new Random(seed);
        Run server = first();
        Run shown = null;
        double worst = 0;
        for (int i = 0; i < 100; i++) {
            // Told at the end of the tick in which it began.
            double told = Math.floor(server.start()) + 1;
            RunMessage message = RunMessage.of(5, 0, server, STAND, told);
            double now = 700 + told + delay + random.nextInt(uneven + 1);
            double start = RunClock.start(shown, message, now);
            if (shown != null) {
                assertTrue(
                        Math.abs(start - shown.end()) <= 0.5 + 1.0E-3,
                        "Node " + i + " jumps by " + (start - shown.end()));
            }
            shown = message.run(id -> Optional.of(plan), start + message.age()).orElseThrow();
            if (i > 20) {
                worst = Math.max(worst, Math.abs(start - (700 + server.start() + delay)));
            }
            server = next(server);
        }
        return worst;
    }

    @Test
    void anEvenLineIsFollowedExactly() {
        assertEquals(0, off(2, 0, 1), 1.0E-3);
    }

    @Test
    void anUnevenLineNeitherDriftsNorJumps() {
        for (long seed = 1; seed < 20; seed++) {
            assertTrue(off(2, 2, seed) <= 2, "It drifts");
        }
    }

    @Test
    void theSameNodeToldAgainStaysWhereItIs() {
        Run run = first();
        RunMessage again = RunMessage.of(5, 0, run, STAND, 6);
        assertEquals(run.start(), RunClock.start(run, again, 8), 1.0E-6);
    }

    /** Another move, but told as the last one's successor: it is due as that one ends. */
    @Test
    void aJoinedMoveIsDueAsTheLastOneEnds() {
        Run last = first();
        Plan other = Trace.plan("pair");
        Ask ask = new Ask(other.id(), 1, 1, 1, false, Set.of(), Steering.NONE);
        Run next = Run.begin(2, other, ask, last.end(), run -> true).orElseThrow();
        double told = Math.floor(next.start()) + 1;
        // Two ticks later than an even line would bring it.
        double now = told + 2;
        RunMessage joined = RunMessage.of(5, 0, next, STAND, told, true);
        assertEquals(last.end() + 0.5, RunClock.start(last, joined, now), 1.0E-3);
        RunMessage alone = RunMessage.of(5, 0, next, STAND, told, false);
        assertEquals(next.start() + 2, RunClock.start(last, alone, now), 1.0E-3);
    }

    @Test
    void afterALongPauseTheServerIsBelieved() {
        Run run = first();
        RunMessage much = RunMessage.of(5, 0, run, STAND, 6);
        assertEquals(94, RunClock.start(run, much, 100), 1.0E-3);
        assertEquals(94, RunClock.start(null, much, 100), 1.0E-3);
    }
}
