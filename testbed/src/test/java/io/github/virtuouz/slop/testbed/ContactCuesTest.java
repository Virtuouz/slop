package io.github.virtuouz.slop.testbed;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class ContactCuesTest {
    private final ContactCues cues = new ContactCues();

    private List<String> sample(double frame) {
        var result = new ArrayList<String>();
        cues.sample(frame, (cue, age) -> result.add(cue.kind() + "/" + cue.seed() + "/" + age));
        return result;
    }

    @Test
    void aHeldStrikeKeepsItsFirstMarkForEachVictim() {
        cues.read("contact z sweep cut 143 1 2 3 -30 1 5".split(" "));
        cues.read("contact k sweep cut 143 1 2 4 -7 1 8".split(" "));
        cues.read("contact z sweep cut 146 2 3 4 -30 1 7".split(" "));
        cues.read("contact z reverse cut 170 3 2 1 0 1 9".split(" "));
        assertEquals(List.of(), sample(142.5));
        assertEquals(List.of("CUT/5/3.5", "CUT/8/3.5"), sample(146.5));
        assertEquals(List.of(), sample(167));
        assertEquals(List.of("CUT/9/0.0"), sample(170));
    }

    @Test
    void tailsCanBeSampledDirectlyAndRewoundWithoutAnActor() {
        cues.read("contact n hit flare 1673 0 0 0 10 1 1".split(" "));
        cues.read("contact n end puff 1674 0 0 0 0 1 2".split(" "));
        cues.read("contact n end loot 1674 0 0 0 0 1 3".split(" "));
        assertEquals(List.of("PUFF/2/40.0", "LOOT/3/40.0"), sample(1714));
        assertEquals(List.of("FLARE/1/0.0"), sample(1673));
        assertEquals(List.of("PUFF/2/1.0", "LOOT/3/1.0"), sample(1675));
        assertEquals(List.of("PUFF/2/2.0", "LOOT/3/2.0"), sample(1676));
        assertEquals(List.of("LOOT/3/76.0"), sample(1750));
        cues.read("contact clear".split(" "));
        assertEquals(List.of(), sample(1673));
    }
}
