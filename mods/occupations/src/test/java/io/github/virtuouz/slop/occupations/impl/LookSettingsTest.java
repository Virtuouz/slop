package io.github.virtuouz.slop.occupations.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class LookSettingsTest {
    @Test
    void theRareBodyIsAsRareAsTheSettingSays() {
        Random random = new Random(549);
        int rare = 0;
        int count = 20_000;
        for (int i = 0; i < count; i++) {
            UUID id = new UUID(random.nextLong(), random.nextLong());
            assertFalse(new LookSettings(0).rare(id));
            assertTrue(new LookSettings(100).rare(id));
            rare += new LookSettings(4).rare(id) ? 1 : 0;
        }
        assertEquals(0.04, rare / (double) count, 0.006);
    }
}
