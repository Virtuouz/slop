package io.github.virtuouz.slop.bosses.client.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class CrumbleTest {
    private static float gone(float share, float height) {
        return Crumble.gone(share, new Vector3f(0.1F, height, -0.2F));
    }

    @Test
    void allOfHerIsThereBeforeAndNothingAfter() {
        for (float height = -0.4F; height < 4.2F; height += 0.05F) {
            assertEquals(0, gone(0, height));
            assertEquals(1, gone(1, height), 1e-4);
        }
    }

    @Test
    void herFeetGoFirstAndTheBladeLast() {
        assertTrue(gone(0.5F, 0.2F) == 1);
        assertTrue(gone(0.5F, 3.8F) == 0);
    }
}
