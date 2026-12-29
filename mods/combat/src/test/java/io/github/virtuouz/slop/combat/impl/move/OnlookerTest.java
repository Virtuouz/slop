package io.github.virtuouz.slop.combat.impl.move;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.move.net.RunMessage;
import io.github.virtuouz.slop.combat.impl.move.travel.Onlooker;
import io.github.virtuouz.slop.core.api.combat.MoveDriver.Entry;
import io.netty.buffer.Unpooled;
import java.util.Optional;
import java.util.Set;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** What a player's game makes of single words about a creature. */
class OnlookerTest {
    private static final Stand LOOK = new Stand(Vec3.ZERO, 0, 0);

    private static Run run(String move, Entry entry) {
        Plan plan = Trace.plan(move);
        Ask ask = new Ask(plan.id(), 1, 1, 1, false, Set.of(), Steering.NONE, entry);
        return Run.begin(3, plan, ask, 0, leap -> true).orElseThrow();
    }

    private static Onlooker told(
            Onlooker before, Run run, RunMessage message, Vec3 shown, long now) {
        return Onlooker.told(before, message, id -> Optional.of(run.plan()), shown, now)
                .orElseThrow();
    }

    /** Somebody comes in the middle of a step, for whom the game draws the body a bit behind. */
    @Test
    void whoComesLateSeesTheBodyWhereItIs() {
        Run run = run("steps", Entry.NONE);
        Vec3 there = new Vec3(4, 1, 7).add(run.stepped(5));
        RunMessage message = RunMessage.of(9, 0, run, new Stand(there, 0, 0), 5);
        Onlooker seen = told(null, run, message, there.add(0, 0, -0.1), 105);
        Stand stand = LOOK;
        for (long tick = 106; tick <= 112; tick++) {
            stand = seen.tick(tick, LOOK);
        }
        Vec3 end = new Vec3(4, 1, 7).add(run.stepped(12));
        assertEquals(0, stand.feet().distanceTo(end), 0.01);
    }

    /** The word about a locked throw tells where it was locked, and where the body is besides. */
    @Test
    void aLockedThrowPutsNobodyBack() {
        Run run = run("return", Entry.NONE);
        Onlooker seen = told(null, run, RunMessage.of(9, 0, run, LOOK, 0), Vec3.ZERO, 100);
        for (long tick = 101; tick <= 104; tick++) {
            seen.tick(tick, LOOK);
        }
        Run locked = run.locked(new Stand(new Vec3(0, 0, -1.5), 0, 0));
        Stand here = new Stand(run.stepped(4), 0, 0);
        seen = told(seen, locked, RunMessage.of(9, 0, locked, here, 4), here.feet(), 104);
        assertEquals(0, seen.tick(105, LOOK).feet().distanceTo(run.stepped(5)), 1.0E-6);
    }

    /** The server is ahead by a bit: here the last move first goes the rest of its way. */
    @Test
    void anEarlyWordOfTheNextMoveCutsNoStepShort() {
        Plan plan = Trace.plan("steps");
        Ask ask = new Ask(plan.id(), 1.6, 1, 1, false, Set.of(), Steering.NONE);
        Run last = Run.begin(3, plan, ask, 0, leap -> true).orElseThrow();
        assertEquals(12.5, last.end(), 1.0E-9);
        Onlooker seen = told(null, last, RunMessage.of(9, 0, last, LOOK, 0), Vec3.ZERO, 100);
        Stand stand = LOOK;
        for (long tick = 101; tick <= 111; tick++) {
            stand = seen.tick(tick, LOOK);
        }
        Run next = Run.begin(4, plan, ask, last.end(), leap -> true).orElseThrow();
        Stand there = new Stand(last.stepped(last.end()), 0, 0);
        // It ends at 112.5 here, and this comes two ticks before its time.
        RunMessage message = RunMessage.of(9, 0, next, there, 13, true);
        seen = told(seen, next, message, stand.feet(), 111);
        assertEquals(0, seen.tick(112, LOOK).feet().distanceTo(last.stepped(12)), 1.0E-4);
        Vec3 on = there.feet().add(next.stepped(next.start() + 113 - seen.run().start()));
        assertEquals(0, seen.tick(113, LOOK).feet().distanceTo(on), 1.0E-4);
    }

    @Test
    void anotherPlaceIsNoWay() {
        Run run = run("steps", Entry.NONE);
        Onlooker seen = told(null, run, RunMessage.of(9, 0, run, LOOK, 0), Vec3.ZERO, 100);
        seen.tick(101, LOOK);
        assertFalse(seen.jumped());
        Vec3 far = new Vec3(20, 0, 0);
        RunMessage message = RunMessage.of(9, 0, run, new Stand(far, 0, 0), 1);
        seen = told(seen, run, message, Vec3.ZERO, 101);
        assertTrue(seen.tick(102, LOOK).feet().distanceTo(far) < 1);
        assertTrue(seen.jumped());
    }

    @Test
    void aTrailDoesNotSwingRoundWithTheBody() {
        Run run = run("steps", Entry.NONE);
        Seen seen = new Seen(run, LOOK, 0);
        for (int tick = 1; tick <= 6; tick++) {
            seen.moved(LOOK, tick);
        }
        Vec3 before = seen.at("main", new Vec3(0, 0, 1), 5.4);
        seen.faces(5.5, new Stand(Vec3.ZERO, 180, 0));
        Vec3 after = seen.at("main", new Vec3(0, 0, 1), 5.6);
        assertEquals(0, before.distanceTo(seen.at("main", new Vec3(0, 0, 1), 5.4)), 1.0E-9);
        assertTrue(after.z * before.z < 0 || after.x * before.x < 0, before + " and " + after);
    }

    @Test
    void theWordKeepsWhereItStandsAndHowItEnters() {
        Entry entry = new Entry(-172, 0.5, 2);
        Run run = run("return", entry).locked(new Stand(new Vec3(1, 2, 3), 30, 0));
        Stand stand = new Stand(new Vec3(1, 2, 4), 0, 0);
        RunMessage message = RunMessage.of(9, 0, run, stand, 5, true);
        assertEquals(message, send(message));
        assertEquals(stand.feet(), send(message).feet());
        assertEquals(entry, send(message).entry());
    }

    private static RunMessage send(RunMessage message) {
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        RunMessage.CODEC.encode(buffer, message);
        RunMessage read = RunMessage.CODEC.decode(buffer);
        assertFalse(buffer.isReadable());
        return read;
    }

    @Test
    void anEntryIsSmoothAndMakesSense() {
        Entry entry = new Entry(200, 1, 8);
        assertEquals(0, entry.share(-1));
        assertEquals(0.5, entry.share(4), 1.0E-9);
        assertEquals(1, entry.share(9));
        assertEquals(1, Entry.NONE.share(0));
        assertThrows(IllegalArgumentException.class, () -> new Entry(0, 1, 0));
        assertThrows(IllegalArgumentException.class, () -> new Entry(Double.NaN, 0, 4));
        assertThrows(IllegalArgumentException.class, () -> new Entry(0, 0, -1));
    }
}
