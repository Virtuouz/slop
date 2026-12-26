package io.github.virtuouz.slop.titles.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class CardQueueTest {
    private final CardQueue<String> queue = new CardQueue<>();

    private static CardQueue.Entry<String> card(String key, String group, int importance) {
        return new CardQueue.Entry<>(key, key, group, importance, 100, 10, 1000);
    }

    private String shown() {
        return queue.showing() == null ? null : queue.showing().entry().key();
    }

    @Test
    void theMoreImportantOneTakesThePlace() {
        queue.offer(card("forest", "biome", 20), 0, false);
        queue.offer(card("wither", "boss", 90), 30, false);
        assertEquals("forest", shown());
        assertTrue(queue.showing().leaving(33) > 0);
        queue.tick(36, false);
        assertEquals("wither", shown());
    }

    @Test
    void theLessImportantOneWaits() {
        queue.offer(card("wither", "boss", 90), 0, false);
        queue.offer(card("forest", "biome", 20), 10, false);
        queue.tick(99, false);
        assertEquals("wither", shown());
        queue.tick(100, false);
        assertEquals("forest", shown());
    }

    @Test
    void whatWaitedTooLongIsNoLongerTrue() {
        queue.offer(card("wither", "boss", 90), 0, false);
        queue.offer(card("dragon", "boss2", 90), 1, false);
        queue.offer(card("third", "boss3", 90), 1, false);
        queue.tick(100, false);
        assertEquals("dragon", shown());
        queue.tick(1 + CardQueue.WAITS + 1, false);
        assertNull(shown());
    }

    @Test
    void ofOneGroupOnlyTheNewestWaits() {
        queue.offer(card("wither", "boss", 90), 0, false);
        queue.offer(card("forest", "biome", 20), 1, false);
        queue.offer(card("desert", "biome", 20), 2, false);
        queue.tick(100, false);
        assertEquals("desert", shown());
        queue.tick(200, false);
        assertNull(shown());
    }

    @Test
    void theSameDoesNotComeAgainTooSoon() {
        assertTrue(queue.offer(card("forest", "biome", 20), 0, false));
        assertFalse(queue.offer(card("forest", "biome", 20), 50, false));
        queue.tick(100, false);
        assertFalse(queue.offer(card("forest", "biome", 20), 1099, false));
        assertTrue(queue.offer(card("forest", "biome", 20), 1100, false));
    }

    @Test
    void aBossOfSeveralLivesIsAnnouncedOnce() {
        assertTrue(queue.offer(card("queen", "boss", 90), 0, true));
        queue.tick(100, true);
        // Its first life lasts far longer than the silence, and its bar goes with it.
        for (int now = 0; now <= 6000; now++) {
            queue.stillThere("queen", now);
        }
        assertFalse(queue.offer(card("queen", "boss", 90), 6800, true));
        assertTrue(queue.offer(card("queen risen", "boss", 90), 6800, true));
        assertTrue(queue.offer(card("queen", "boss", 90), 7001, true));
    }

    @Test
    void whatIsStillThereWithoutACardStaysFree() {
        queue.stillThere("queen", 0);
        assertTrue(queue.offer(card("queen", "boss", 90), 1, false));
    }

    @Test
    void oneThatNeverShowedIsNotSilenced() {
        queue.offer(card("wither", "boss", 90), 0, false);
        queue.offer(card("forest", "biome", 20), 1, false);
        queue.withdraw("biome");
        assertTrue(queue.offer(card("forest", "biome", 20), 2, false));
    }

    @Test
    void inAFightOnlyImportantOnesShow() {
        assertFalse(queue.offer(card("forest", "biome", 20), 0, true));
        assertTrue(queue.offer(card("wither", "boss", 90), 0, true));
        assertEquals("wither", shown());
    }

    @Test
    void aFightEndsAnUnimportantOne() {
        queue.offer(card("forest", "biome", 20), 0, false);
        queue.tick(20, true);
        queue.tick(26, true);
        assertNull(shown());
    }
}
