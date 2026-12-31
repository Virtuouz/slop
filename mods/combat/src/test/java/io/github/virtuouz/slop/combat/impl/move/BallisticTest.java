package io.github.virtuouz.slop.combat.impl.move;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.combat.impl.move.travel.Tumble;
import java.util.List;
import org.junit.jupiter.api.Test;

class BallisticTest {
    private static final String THROW =
            """
            {"launch":[4,0,0.8,0.5], "apex":14, "fall":18, "landing":24,
             "impulses":%s}
            """;

    private static Ballistic arc(String impulses) {
        return Ballistic.CODEC
                .parse(JsonOps.INSTANCE, JsonParser.parseString(THROW.formatted(impulses)))
                .getOrThrow();
    }

    @Test
    void fractionalImpulseChangesVelocityOnlyFromItsOwnTime() {
        var plain = arc("[]");
        var push = arc("[[7.5,0,0.4,-0.1]]");
        assertEquals(plain.position(7.5), push.position(7.5));
        assertEquals(.4, push.velocity(7.5).z, 1e-8);
        assertEquals(15, push.peak(), 1e-8);
        assertEquals(0, push.velocity(push.peak()).y, 1e-8);
        assertEquals(-7, push.position(push.descent(-7)).y, 1e-8);
        assertTrue(Tumble.slide(.5) > Tumble.slide(.2));
    }

    @Test
    void dropExtendsOnlyTheFallingPartOfTheClock() {
        var arc = arc("[]");
        var base = new Timing(List.of(0., 30.), List.of(0., 60.));
        var flat = arc.clock(base, arc.descent(0));
        var deep = arc.clock(base, arc.descent(-12));
        assertEquals(8, deep.real(4), 1e-8);
        assertEquals(18, deep.real(14), 1e-8);
        assertEquals(flat.real(18), deep.real(18), 1e-8);
        assertEquals(38, deep.real(24), 1e-8);
        assertEquals(12, deep.length() - deep.real(24), 1e-8);
        assertTrue(deep.file(flat.real(24)) < 24);
    }

    @Test
    void cannotPushOffAfterTouchdown() {
        var bad = JsonParser.parseString(THROW.formatted("[[21,0,2,0]]"));
        assertTrue(Ballistic.CODEC.parse(JsonOps.INSTANCE, bad).error().isPresent());
    }
}
