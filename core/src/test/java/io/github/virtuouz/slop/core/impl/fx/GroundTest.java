package io.github.virtuouz.slop.core.impl.fx;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import io.github.virtuouz.slop.core.api.fx.FxFile;
import io.github.virtuouz.slop.core.api.fx.FxMistake;
import io.github.virtuouz.slop.core.impl.fx.FloorClip.Point;
import io.github.virtuouz.slop.core.impl.fx.FloorClip.Rect;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class GroundTest {
    private static FxFile.Layer layer(String keys) throws FxMistake {
        String file = "{\"at\":{\"ground\":true},\"layers\":[{" + keys + "}]}";
        return FxFile.read("test:ground", JsonParser.parseString(file)).layers().getFirst();
    }

    @Test
    void dropAndFade() throws FxMistake {
        assertTrue(layer("\"kind\":\"slop_core:disc\",\"radius\":1").at().ground());
        RoundPlan wave =
                (RoundPlan)
                        layer(
                                        """
                                        "kind":"slop_core:ring","radius":3,"width":0.2,"speed":0.25,"fade":4
                                        """)
                                .plan();
        assertEquals(1, wave.fadeAt(3, 8));
        assertEquals(.5F, wave.fadeAt(3, 10));
        assertEquals(0, wave.fadeAt(3, 12));
        assertThrows(
                FxMistake.class,
                () ->
                        layer(
                                """
                                "kind":"slop_core:ring","radius":3,"speed":0
                                """));
    }

    @Test
    void aNewShapeIsOnlyPoints() throws FxMistake {
        String drawing =
                """
                "kind":"slop_core:mark","arms":4,"length":{"by":"strength","points":[[1,1],[3,3]]},
                "strokes":[{"points":[{},{"left":0.5},{"forward":1,"width":0}]}]
                """;
        MarkPlan plan = (MarkPlan) layer(drawing).plan();
        assertEquals(0, plan.bankUntil());
        String banks = "\"bank_until\":2," + drawing;
        assertEquals(2, ((MarkPlan) layer(banks).plan()).bankUntil());
        assertThrows(FxMistake.class, () -> layer(banks.replace(":2,", ":3,")));
        assertEquals(3, plan.length().at(name -> 3));
        assertEquals(.5F, plan.strokes().getFirst().points().get(1).left());
        assertThrows(FxMistake.class, () -> layer(drawing.replace("left", "lefft")));
        assertThrows(FxMistake.class, () -> layer(drawing.replace("0.5", "4")));
        assertThrows(FxMistake.class, () -> layer(drawing.replace(":4,", ":17,")));
    }

    @Test
    void theLowerTreadLosesJustTheCoveredArea() {
        Rect bottom = new Rect(0, 0, 1, 1);
        List<Rect> rest = new ArrayList<>();
        bottom.subtract(new Rect(0, .5, 1, 1), rest);
        assertEquals(List.of(new Rect(0, 0, 1, .5)), rest);
        rest.clear();
        bottom.subtract(bottom, rest);
        assertTrue(rest.isEmpty());
    }

    @Test
    void cuttingAtTheEdgeKeepsTheTextureAndRiseContinuous() {
        double x = 14999999;
        List<Point> quad =
                List.of(
                        new Point(x, 0, 0, 0, 0, 0),
                        new Point(x + 1, 0, 1, 1, 0, 1),
                        new Point(x + 1, 1, 1, 1, 1, 1),
                        new Point(x, 1, 0, 0, 1, 0));
        List<Point> clipped = new Rect(x, 0, x + .25, 1).clip(quad);
        assertEquals(4, clipped.size());
        assertEquals(new Point(x + .25, 0, .25F, .25F, 0, .25F), clipped.get(1));
        assertEquals(new Point(x + .25, 1, .25F, .25F, 1, .25F), clipped.get(2));
        assertTrue(new Rect(x + 2, 0, x + 3, 1).clip(quad).isEmpty());
    }
}
