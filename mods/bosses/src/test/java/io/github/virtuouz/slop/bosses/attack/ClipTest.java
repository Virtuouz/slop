package io.github.virtuouz.slop.bosses.attack;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** A clip's moment falls where it should, whatever the settings say. */
class ClipTest {
    private final Clip clip = new Clip("blow", 100, 40);

    @Test
    void itPlaysAtItsOwnSpeedIfThatFits() {
        assertEquals(new Clip.Fit(0, 1), clip.fit(40));
    }

    @Test
    void withALittleMoreOrLessTimeItIsStretched() {
        assertEquals(new Clip.Fit(0, 0.8F), clip.fit(50));
        assertEquals(new Clip.Fit(0, 1.25F), clip.fit(32));
        assertEquals(32, clip.leastTicks());
    }

    @Test
    void withMuchMoreTimeItBeginsLater() {
        assertEquals(new Clip.Fit(30, 0.8F), clip.fit(80));
    }

    /** That is a mistake in the settings, but the blow still falls when it hits. */
    @Test
    void withMuchLessItIsAsFastAsItHasToBe() {
        assertEquals(new Clip.Fit(0, 4), clip.fit(10));
    }
}
