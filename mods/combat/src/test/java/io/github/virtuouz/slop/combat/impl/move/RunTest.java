package io.github.virtuouz.slop.combat.impl.move;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.virtuouz.slop.combat.api.Steering;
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
                        100)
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
        near(new Vec3(1, 2, 3), new Stand(Vec3.ZERO, 0, 0).world(p, 45));
        near(new Vec3(-3, 2, 1), new Stand(Vec3.ZERO, 90, 0).world(p, 45));
        // Looking down, what is in front comes down, but no further than the move allows.
        double y = new Stand(Vec3.ZERO, 0, 30).world(new Vector3d(0, Stand.SHOULDERS, 2), 45).y;
        assertEquals(Stand.SHOULDERS - 1, y, 1e-9);
        assertEquals(
                Stand.SHOULDERS,
                new Stand(Vec3.ZERO, 0, 30).world(new Vector3d(0, Stand.SHOULDERS, 2), 0).y,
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
            assertEquals(run.timing(), built.timing());
            assertEquals(run.start() + 1000, built.start(), 1e-4);
            assertTrue(sent.run(id -> Optional.empty(), 0).isEmpty());
        }
    }
}
