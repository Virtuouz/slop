package io.github.virtuouz.slop.combat.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.virtuouz.slop.combat.impl.move.Response;
import java.util.List;
import org.junit.jupiter.api.Test;

class ImpactTest {
    @Test
    void releaseIgnoresOnlyItsOwnLaps() {
        Object spin = new Object();
        var lap = StaggerBars.Window.hit(null, 0, 10);
        assertEquals(33, StaggerBars.Window.contact(lap, 9, 24, spin, spin).end());
        assertEquals(36, StaggerBars.Window.contact(lap, 12, 24, spin, spin).end());
        assertEquals(24, StaggerBars.Window.contact(lap, 12, 24, spin, new Object()).end());
        assertEquals(24, StaggerBars.Window.contact(lap, 12, 24, null, null).end());
    }

    @Test
    void speedInterpolatesAndClamps() {
        var slow = new Response(20, .1, 4, 1);
        var fast = new Response(40, .3, 10, 4);
        var curve = List.of(slow, fast);
        assertEquals(slow, Response.at(curve, 0));
        assertEquals(new Response(30, .2, 7, 2.5), Response.at(curve, 30));
        assertEquals(fast, Response.at(curve, 80));
    }

    @Test
    void repeatedBlowsHaveAFixedOriginThenRecover() {
        var first = StaggerBars.Window.hit(null, 0, 10);
        var second = StaggerBars.Window.hit(first, 9, 8);
        assertEquals(10, second.end());
        var longer = StaggerBars.Window.hit(second, 9, 20);
        assertEquals(20, longer.end());
        assertEquals(30, StaggerBars.Window.hit(longer, 20, 20).end());
        assertEquals(60, StaggerBars.Window.hit(longer, 40, 20).end());
    }
}
