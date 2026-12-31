package io.github.virtuouz.slop.testbed;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class RemnantTest {
    @Test
    void overlappingRemnantsKeepTheirDepartureAndOwnTint() {
        var clip =
                FigureClip.read(
                        """
                        {"origin":[0,80,0],"tracks":{"hips":[[0,0,0,0,0,0,0,1],
                        [16,60,0,0,0,0,0,1],[17,2,0,0,0,0,0,1]]},"parents":{},
                        "boxes":[],"colors":{},"remnants":[
                        {"sample":0,"start":1,"pale":6,"fade":17,"end":19},
                        {"sample":16,"start":17,"pale":22,"fade":37,"end":41}]}
                        """);
        var first = clip.remnants().getFirst();
        var second = clip.remnants().getLast();
        assertEquals(0, first.tint(0));
        assertEquals(0, clip.pose(first.sample()).get("hips").at().x);
        assertEquals(60, clip.pose(second.sample()).get("hips").at().x);
        assertEquals(2, clip.pose(18).get("hips").at().x);
        assertEquals(0x92ecd4ff, first.tint(17));
        assertEquals(0xf50d0419, second.tint(17));
        assertTrue((first.tint(18) >>> 24) < (first.tint(17) >>> 24));
        assertEquals(0, first.tint(19));
        assertEquals(0x92ecd4ff, second.tint(36));
        assertEquals(0, second.tint(41));
    }
}
