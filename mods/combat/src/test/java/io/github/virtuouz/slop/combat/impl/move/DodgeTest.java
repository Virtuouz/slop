package io.github.virtuouz.slop.combat.impl.move;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.combat.impl.RollCurve;
import java.util.List;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

class DodgeTest {
    @Test
    void differentClocksAndWarningBoundary() {
        var roll =
                Dodge.CODEC
                        .parse(
                                JsonOps.INSTANCE,
                                JsonParser.parseString(
"""
{"ticks":11,"cost":22,"protect_from":2,"protect_through":7,"recovery":3,"cooldown":6,"air":[[2.25,5.5]]}
"""))
                        .getOrThrow();
        assertEquals(3, roll.after());
        assertEquals(6, roll.rest());
        assertFalse(roll.flying(2));
        assertTrue(roll.flying(2.25));
        assertFalse(roll.flying(5.5));
        assertTrue(Dodge.outside(roll.ticks(), 8));
        assertFalse(Dodge.outside(10, 8));
        assertFalse(Dodge.outside(2.625, 3.5));
        assertTrue(Dodge.outside(2.62, 3.5));
    }

    @Test
    void stockEightTickTrace() {
        double[] expected = {
            .5104166667, .50625, .49375, .4729166667, .44375, .40625, .3604166667, .30625
        };
        for (int i = 0; i < expected.length; i++) {
            assertEquals(expected[i], RollCurve.step(i, 8, 3.5), 1e-9);
            assertEquals(i <= 6, RollCurve.protects(i, 6));
        }
    }

    @Test
    void unwrappedSpinAndMirror() {
        var dodge = new Dodge(12, 1, 6, 25, 8, false, List.of(new Dodge.Key(1, 0, 0, 360)));
        var up = new Vector3d(0, 1, 0);
        assertEquals(-1, dodge.rotation(.25, false).transform(new Vector3d(up)).x, 1e-9);
        assertEquals(1, dodge.rotation(.25, true).transform(new Vector3d(up)).x, 1e-9);
        assertEquals(-1, dodge.rotation(.5, false).transform(new Vector3d(up)).y, 1e-9);
        assertEquals(1, dodge.rotation(1, false).transform(new Vector3d(up)).y, 1e-9);
        assertEquals(Math.PI / 6, dodge.speed(.5), 1e-9);
    }

    @Test
    void badSpansAndTurnKeysAreRefused() {
        for (String fields :
                List.of(
                        "\"protect_through\":13",
                        "\"protect_from\":4,\"protect_through\":2",
                        "\"protect_through\":4,\"turn\":[[0.5,0,0,0],[0.5,0,0,30]]")) {
            var input =
                    JsonParser.parseString(
                            "{\"ticks\":12,\"cost\":10,\"recovery\":6," + fields + "}");
            assertTrue(Dodge.CODEC.parse(JsonOps.INSTANCE, input).error().isPresent());
        }
    }
}
