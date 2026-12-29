package io.github.virtuouz.slop.combat.impl.move;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.api.StepWay;
import io.github.virtuouz.slop.combat.impl.move.engine.Rules;
import io.github.virtuouz.slop.combat.impl.move.net.ContactMessage;
import io.github.virtuouz.slop.combat.impl.move.net.EndMessage;
import io.github.virtuouz.slop.combat.impl.move.net.InputMessage;
import io.github.virtuouz.slop.combat.impl.move.net.RunMessage;
import io.netty.buffer.Unpooled;
import java.util.Optional;
import java.util.Set;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

/** The clock, the presses and the messages. */
class RunTest {
    private static Run run(String move, double speed, Graph.From... from) {
        Plan plan = Trace.plan(move);
        return Run.begin(
                        7,
                        plan,
                        new Ask(plan.id(), speed, 1, 1, false, Set.of(from), Steering.NONE),
                        100,
                        leap -> true)
                .orElseThrow();
    }

    @Test
    void aSlowWeaponStrikesFastAndRecoversLonger() {
        Timing timing = run("pair", 0.5).timing();
        assertEquals(80, timing.length(), 1e-9);
        assertEquals(3, timing.real(4) - timing.real(2), 1e-9);
        assertEquals(3, timing.real(10) - timing.real(8), 1e-9);
        // A fast one shortens everything alike.
        Timing fast = run("pair", 4).timing();
        assertEquals(10, fast.length(), 1e-9);
        assertEquals(1, fast.real(4) - fast.real(2), 1e-9);
        for (double tick = 0; tick <= 20; tick += 0.25) {
            assertEquals(tick, timing.file(timing.real(tick)), 1e-9);
        }
    }

    @Test
    void aLinkWaitsAMomentLonger() {
        Run cross = run("pair", 2);
        assertEquals(116, Rules.open(cross), 1e-9);
        assertTrue(Rules.link(cross, Graph.Input.LIGHT, Steering.NONE, 115).isEmpty());
        Run next = Rules.link(cross, Graph.Input.LIGHT, Steering.NONE, 118).orElseThrow();
        assertEquals("lift", next.node());
        assertEquals(120, next.start(), 1e-9);
        assertEquals(8, next.action());
        // Later than the end it begins at once, and at some point not at all.
        assertEquals(
                127,
                Rules.link(cross, Graph.Input.LIGHT, Steering.NONE, 127).orElseThrow().start(),
                1e-9);
        assertTrue(Rules.link(cross, Graph.Input.LIGHT, Steering.NONE, 131).isEmpty());
        assertTrue(Rules.link(cross, Graph.Input.HEAVY, Steering.NONE, 118).isEmpty());
        // The turn wants somebody hurt.
        assertTrue(Rules.link(next, Graph.Input.LIGHT, Steering.NONE, 129).isEmpty());
        assertTrue(Rules.link(next.struck(), Graph.Input.LIGHT, Steering.NONE, 129).isPresent());
    }

    @Test
    void theWayInDecidesTheStep() {
        assertEquals("lift", run("pair", 2, Graph.From.PERFECT_BLOCK, Graph.From.GROUND).node());
        assertEquals(new Vec3(0, 0, 0.65), run("pair", 2, Graph.From.SPRINT).stepped(110));
        assertEquals(Vec3.ZERO, run("pair", 2, Graph.From.GROUND).stepped(110));
    }

    @Test
    void leftIsEastForWhoLooksSouth() {
        Vector3d p = new Vector3d(1, 2, 3);
        near(new Vec3(1, 2, 3), new Stand(Vec3.ZERO, 0, 0).world(p, 45, Graph.SHOULDERS));
        near(new Vec3(-3, 2, 1), new Stand(Vec3.ZERO, 90, 0).world(p, 45, Graph.SHOULDERS));
        // Looking down, what is in front comes down, but no further than the move allows.
        double y =
                new Stand(Vec3.ZERO, 0, 30)
                        .world(new Vector3d(0, Graph.SHOULDERS, 2), 45, Graph.SHOULDERS)
                        .y;
        assertEquals(Graph.SHOULDERS - 1, y, 1e-9);
        assertEquals(
                Graph.SHOULDERS,
                new Stand(Vec3.ZERO, 0, 30)
                        .world(new Vector3d(0, Graph.SHOULDERS, 2), 0, Graph.SHOULDERS)
                        .y,
                1e-9);
    }

    private static void near(Vec3 a, Vec3 b) {
        assertTrue(a.distanceTo(b) < 1e-9, a + " isn't " + b);
    }

    private static <T> T send(StreamCodec<FriendlyByteBuf, T> codec, T message) {
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        codec.encode(buffer, message);
        T read = codec.decode(buffer);
        assertFalse(buffer.isReadable(), "Something is left of " + message);
        return read;
    }

    @Test
    void messagesArriveUnchanged() {
        var input = new InputMessage(300, InputMessage.Kind.HOLD, 5);
        assertEquals(input, send(InputMessage.CODEC, input));
        var end = new EndMessage(4, 300, 9, End.ROLLED);
        assertEquals(end, send(EndMessage.CODEC, end));
        var contact =
                new ContactMessage(
                        new Contact(4, 9, "a", Graph.Side.OFF, 2.5, 12, new Vec3(1, 2, 3)), true);
        assertEquals(contact, send(ContactMessage.CODEC, contact));
    }

    @Test
    void aPlayersGameBuildsTheSameRun() {
        Stand stand = new Stand(new Vec3(10.5, 64, -3.25), 45, 10);
        for (Run run :
                new Run[] {
                    run("pair", 1.5, Graph.From.SPRINT),
                    run("pair", 1.5, Graph.From.SPRINT).linked("lift", Steering.NONE, 113.5),
                    run("leap", 0.5, Graph.From.GROUND).landed("crush", 116),
                    run("return", 1).locked(stand),
                    run("ring", 1.1).kept(),
                    run("slam", 0.8, Graph.From.GROUND).reaching(0.25),
                    run("slam", 0.8, Graph.From.GROUND).landed("slam", 113),
                    run("phrase", 1.6).linked("last", Steering.of(-1, 1), 130.25)
                }) {
            RunMessage sent =
                    send(RunMessage.CODEC, RunMessage.of(4, 300, run, stand, run.start() + 3));
            Run built =
                    sent.run(id -> Optional.of(run.plan()), run.start() + 3 + 1000).orElseThrow();
            assertEquals(run.action(), built.action());
            assertEquals(run.node(), built.node());
            assertEquals(run.step(), built.step());
            assertEquals(run.lock(), built.lock());
            assertEquals(run.held(), built.held());
            assertEquals(run.far(), built.far());
            assertEquals(run.timing(), built.timing());
            assertEquals(run.start() + 1000, built.start(), 1e-4);
            assertTrue(sent.run(id -> Optional.empty(), 0).isEmpty());
        }
    }

    @Test
    void aNewMessageBetweenPicturesDoesNotChangeTheOldClipsHand() {
        Run first = run("phrase", 1.6);
        Seen seen = new Seen(first, stood(100), 100);
        seen.moved(stood(101), 101);
        Vec3 was = seen.at("main", Vec3.ZERO, 100.75);
        seen.follow(run("slam", 0.8, Graph.From.GROUND));
        near(was, seen.at(first, "main", Vec3.ZERO, 100.75));
        assertTrue(was.distanceTo(seen.at("main", Vec3.ZERO, 100.75)) > 0.01);
    }

    @Test
    void aTrailSeesThePastAcrossTwoNodes() {
        Run first = run("phrase", 1.6);
        Seen seen = new Seen(first, stood(100), 100);
        for (long tick = 101; tick <= 120; tick++) {
            seen.moved(stood(tick), tick);
        }
        Run next = first.linked("second", Steering.NONE, 120.5);
        seen.follow(next);
        seen.moved(stood(121), 121);
        seen.moved(stood(122), 122);
        assertEquals("second", seen.node());
        assertEquals(121.25, seen.now(0.25f), 1e-9);
        Vec3 tip = new Vec3(0, 0, 1);
        for (int i = 0; i <= 256; i++) {
            double time = 115 + 7 * i / 256.0;
            Run then = time < 120.5 ? first : next;
            Stand stand = new Stand(new Vec3((time - 100) / 4, 64, 0), (time - 100) * 5, 0);
            near(then.world("main", tip, stand, time), seen.at("main", tip, time));
        }
        // Too long ago, no such track, and the future from where the body is now.
        assertNull(seen.at("main", tip, 111.5));
        assertNull(seen.at("tail", tip, 121));
        near(next.world("main", tip, stood(122), 124), seen.at("main", tip, 124));
        assertEquals(next.time(3.5), seen.blows().getFirst().from(), 1e-9);
        // No trail leads across a leap.
        seen.leapt(stood(400), 123);
        assertNull(seen.at("main", tip, 122.5));
        near(next.world("main", tip, stood(400), 123), seen.at("main", tip, 123));
    }

    private static Stand stood(double tick) {
        return new Stand(new Vec3((tick - 100) / 4, 64, 0), (tick - 100) * 5, 0);
    }

    @Test
    void anEarlyLandingMakesUpForTheRestOfTheClip() {
        Run flip = run("slam", 0.8, Graph.From.GROUND);
        Run early = flip.landed("slam", 113);
        assertEquals(5, early.behind(), 1e-9);
        // No jump: the blade is where it was, and a tick later where it belongs.
        for (Vec3 on : new Vec3[] {Vec3.ZERO, new Vec3(0, 0, 3)}) {
            Stand stand = stood(100);
            near(flip.world("main", on, stand, 113), early.world("main", on, stand, 113));
            Run usual =
                    Run.at(1, flip.plan(), flip.ask(), "slam", -1, StepWay.NONE, 113, 13, 0, false);
            near(usual.world("main", on, stand, 114), early.world("main", on, stand, 114));
            near(usual.world("main", on, stand, 120), early.world("main", on, stand, 120));
        }
        // The blow still begins with its own first tick, only later and faster.
        assertEquals(113 + 5 / 6.0, early.time(0), 1e-9);
        assertEquals(0, flip.landed("slam", 118).behind(), 1e-9);
    }
}
