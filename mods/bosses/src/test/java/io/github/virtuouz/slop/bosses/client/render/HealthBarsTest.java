package io.github.virtuouz.slop.bosses.client.render;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.virtuouz.slop.bosses.client.render.HealthBars.Bar;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class HealthBarsTest {
    @Test
    void thoseApartStayOverTheirHeads() {
        List<Bar> bars =
                List.of(
                        new Bar(-3, 0, 10, 1, 0.16),
                        new Bar(0, 0, 9, 1, 0.16),
                        new Bar(3, 0, 10, 1, 0.16));
        assertArrayEquals(new double[3], HealthBars.lifts(bars), 1.0E-9);
    }

    /** Three nuns as they kneel around her, looked at from many places. */
    @Test
    void noneCoversAnother() {
        Random random = new Random(353);
        double[][] places = {{3.2, 0.8}, {-3.2, 0.8}, {-0.8, 3.4}};
        for (int view = 0; view < 5000; view++) {
            double turn = random.nextDouble() * Math.PI * 2;
            double away = 5 + random.nextDouble() * 20;
            double height = random.nextDouble() * 6 - 2;
            List<Bar> bars = new ArrayList<>();
            for (double[] place : places) {
                double x = place[0] * Math.cos(turn) - place[1] * Math.sin(turn);
                double depth = away + place[0] * Math.sin(turn) + place[1] * Math.cos(turn);
                bars.add(new Bar(x, height, depth, 1, 0.16));
            }
            double[] lifts = HealthBars.lifts(bars);
            for (int i = 0; i < 3; i++) {
                assertTrue(lifts[i] > -1.0E-9 && lifts[i] < 1, "Near its head: " + lifts[i]);
                for (int j = 0; j < i; j++) {
                    Bar one = bars.get(i);
                    Bar other = bars.get(j);
                    double aside =
                            Math.abs(one.x() / one.depth() - other.x() / other.depth())
                                    - (0.5 / one.depth() + 0.5 / other.depth());
                    double above =
                            Math.abs(
                                            (one.y() + lifts[i]) / one.depth()
                                                    - (other.y() + lifts[j]) / other.depth())
                                    - (0.08 / one.depth() + 0.08 / other.depth());
                    assertTrue(
                            aside > -1.0E-9 || above > -1.0E-9,
                            "View " + view + ": " + i + " on " + j);
                }
            }
        }
    }
}
