package io.github.virtuouz.slop.biomes.layer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.virtuouz.slop.biomes.data.Shape;
import io.github.virtuouz.slop.biomes.data.Shape.Point;
import java.util.List;
import org.junit.jupiter.api.Test;

class SiteTest {
    private static final Shape BASIN =
            new Shape(List.of(new Point(0, -28), new Point(55, -28), new Point(127, 0)), 7, 1);

    private record Land(Within within, double height) implements Site.Land {
        private interface Within {
            boolean has(double x, double z);
        }

        @Override
        public boolean ours(double x, double z) {
            return within.has(x, z);
        }

        @Override
        public double height(double x, double z) {
            return height;
        }
    }

    private static Site search(Shape shape, Land land) {
        return Site.search(shape, land, 0, 0, 1024, 386);
    }

    private static Land round(double radius) {
        return new Land((x, z) -> Math.hypot(x - 100, z + 60) < radius, 80);
    }

    @Test
    void aSmallLandGetsASmallerBasinAndATinyOneNone() {
        assertEquals(1, search(BASIN, round(230)).scale());
        assertEquals(0.75, search(BASIN, round(140)).scale());
        assertNull(search(BASIN, round(100)));
        assertEquals(80, search(BASIN, round(230)).level(), 1e-9);
    }

    @Test
    void aRiverOrLowLandKeepsItAway() {
        Land river =
                new Land(
                        (x, z) -> Math.abs(x) < 400 && Math.abs(z) < 400 && Math.abs(x - 40) > 8,
                        80);
        Site site = search(BASIN, river);
        assertNotNull(site);
        assertTrue(Math.abs(site.x() - 40) > site.reach() + 8, "Over the river: " + site);
        assertNull(search(BASIN, new Land((x, z) -> true, 62)));
    }

    @Test
    void aCanyonTurnsToWhereItFits() {
        Shape canyon =
                new Shape(List.of(new Point(0, -20), new Point(14, -20), new Point(40, 0)), 0, 4);
        Land strip = new Land((x, z) -> Math.abs(x) < 300 && Math.abs(z) < 110, 80);
        Site site = search(canyon, strip);
        assertNotNull(site);
        assertTrue(Math.abs(Math.sin(site.turn())) < 0.5, "Across the strip: " + site);
    }

    @Test
    void terracesCanBeWalked() {
        assertEquals(-28, BASIN.height(0));
        assertEquals(-28, BASIN.height(55));
        assertEquals(0, BASIN.height(127));
        assertEquals(0, BASIN.height(500));
        int level = 0;
        for (double at = 0; at < 127; at++) {
            double rise = BASIN.height(at + 1) - BASIN.height(at);
            assertTrue(rise >= 0 && rise <= 1, "Rises by " + rise + " at " + at);
            level += at > 55 && rise == 0 ? 1 : 0;
        }
        assertTrue(level > 25, "Only " + level + " blocks are level on the way down");
    }

    @Test
    void aCraterHasARim() {
        Shape crater =
                new Shape(List.of(new Point(0, -15), new Point(40, 10), new Point(70, 0)), 0, 1);
        assertEquals(-15, crater.height(0));
        assertEquals(10, crater.height(40));
        assertEquals(5, crater.height(55));
    }
}
