package io.github.virtuouz.slop.testbed;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.Gson;
import org.junit.jupiter.api.Test;

class CourtLightTest {
    @Test
    void cagePickupKeepsIndependentAgesFromBothAngles() {
        var scene = Scene.load("lights");
        var far = scene.lights().get(3);
        var near = scene.lights().get(4);
        double time = scene.time(50);
        assertTrue(far.phase(time) > .5 && far.phase(time) < .8);
        assertTrue(near.phase(time) > 0 && near.phase(time) < .1);
        assertTrue(near.at()[1] < -60 && near.at()[1] + near.radius() > -60);
        double pickup = scene.time(92);
        assertEquals(far.phase(time), scene.lights().get(5).phase(pickup), 1e-8);
        assertEquals(near.phase(time), scene.lights().get(6).phase(pickup), 1e-8);
    }

    @Test
    void spokesRemainWhenChordsHaveCleared() {
        var scene = Scene.load("lights");
        var field = scene.lights().getFirst();
        assertTrue(field.spokes() >= 6);
        assertEquals(1, field.pulse(3), 1e-9);
        assertEquals(0, field.pulse(10), 1e-9);
        double time = scene.time(11);
        assertEquals(
                1,
                scene.lights().stream()
                        .filter(l -> l.phase(time) >= 0 && l.phase(time) < 1)
                        .count());
        assertTrue(field.phase(time) < 1);
    }

    @Test
    void rejectChordWithoutLength() {
        var chord =
                new Gson()
                        .fromJson(
                                """
                                {"kind":"chord","at":[1,0,0],"to":[1,0,0],"duration":4,"width":0.1}
                                """,
                                CourtLight.class);
        assertThrows(IllegalArgumentException.class, chord::validate);
    }
}
