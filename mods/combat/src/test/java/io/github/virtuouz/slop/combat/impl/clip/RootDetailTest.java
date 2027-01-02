package io.github.virtuouz.slop.combat.impl.clip;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.virtuouz.slop.combat.impl.move.Track;
import java.util.ArrayList;
import org.junit.jupiter.api.Test;

class RootDetailTest {
    @Test
    void restoresOnlyTravelMissingBetweenPlayerSamples() {
        var keys = new ArrayList<Track.Key>();
        for (int i = 0; i <= 8; i++) {
            float z = i == 4 ? .05f : 0;
            keys.add(new Track.Key(i * .25f, i, -i, z, 0, 0, 0, 1));
        }
        var root = new Track(keys);
        keys.set(4, new Track.Key(1, 4, -4, -.05f, 0, 0, 0, 1));
        var hips = new Track(keys);
        assertEquals(0, DrawnMotion.counterMotion(root, root).at(1).place().z, 1e-6);
        assertEquals(.04, DrawnMotion.counterMotion(root, hips).at(1).place().z, 1e-6);
        for (int i = 0; i <= 32; i++) {
            var delta = DrawnMotion.detail(root, i / 16.0);
            assertEquals(0, delta.x, 1e-6);
            assertEquals(0, delta.y, 1e-6);
            if (i == 0 || i == 32) assertEquals(0, delta.z, 1e-6);
            if (i == 16) assertEquals(.04, delta.z, 1e-6);
        }
    }
}
