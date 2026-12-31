package io.github.virtuouz.slop.testbed;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.Gson;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import net.minecraft.world.phys.AABB;
import org.junit.jupiter.api.Test;

class FlightTrackTest {
    private static FlightTrack arrival() throws IOException {
        try (var reader =
                new InputStreamReader(
                        FlightTrackTest.class.getResourceAsStream(
                                "/assets/slop_testbed/flight/arrival.json"),
                        StandardCharsets.UTF_8)) {
            return new Gson().fromJson(reader, FlightTrack.class);
        }
    }

    @Test
    void releaseAndCatchFollowTheMovingHand() throws IOException {
        var track = arrival();
        for (double f : new double[] {95, 96, 158, 159}) {
            assertEquals(0, track.actor(f).hand().distanceTo(track.weapon(f).grip()), 1e-6);
        }
        assertTrue(track.actor(114).hand().distanceTo(track.weapon(114).grip()) > 2);
    }

    @Test
    void hookCutsTheDemoTargetButTheGripDoesNot() throws IOException {
        var weapon = arrival().weapon(114);
        assertTrue(weapon.cuts(new AABB(1.4, 0, 2.7, 2, 1.95, 3.3)));
        assertFalse(weapon.cuts(new AABB(weapon.grip(), weapon.grip()).inflate(.35)));
    }

    @Test
    void holdAndSpringRemainIndependent() throws IOException {
        var track = arrival();
        var path = track.bake(track.followers().getFirst());
        assertEquals(0, track.position(50).x);
        assertTrue(path[100].distanceTo(path[120]) > .05);
        assertTrue(path[10].distanceTo(track.position(5)) > 2);
        for (double f = 0; f <= track.end(); f += .25) {
            assertTrue(track.position(f).y >= 0);
            assertTrue(track.weapon(f).turn().isFinite());
        }
    }
}
