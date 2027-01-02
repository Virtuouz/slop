package io.github.virtuouz.slop.core.api.fx;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class CurveTest {
    private static final Set<String> INPUTS = Set.of("x", "time", "k");

    private static Curve read(String json) throws FxMistake {
        return Curve.read(JsonParser.parseString(json), "c", INPUTS, false);
    }

    private static Inputs x(float x) {
        return Map.of("x", x, "time", 0F, "k", 3F)::get;
    }

    @Test
    void namedColor() throws FxMistake {
        var id = net.minecraft.resources.ResourceLocation.parse("test:ink");
        Curve.registerColor(id, 0x432109);
        assertEquals(
                0x432109, Curve.color(new com.google.gson.JsonPrimitive(id.toString()), "ink"));
        assertThrows(
                FxMistake.class,
                () -> Curve.color(new com.google.gson.JsonPrimitive("other:ink"), "ink"));
    }

    @Test
    void aPlainNumberStays() throws FxMistake {
        Curve curve = read("2.5");
        assertTrue(curve.isPlain());
        assertEquals(2.5F, curve.at(x(7)));
    }

    @Test
    void pointsAreJoinedAndHoldOutsideThem() throws FxMistake {
        Curve curve = read("{\"by\":\"x\",\"points\":[[0,10],[1,20],[3,0]]}");
        assertFalse(curve.isPlain());
        assertEquals(10, curve.at(x(-5)));
        assertEquals(10, curve.at(x(0)));
        assertEquals(15, curve.at(x(0.5F)));
        assertEquals(20, curve.at(x(1)));
        assertEquals(10, curve.at(x(2)));
        assertEquals(0, curve.at(x(99)));
    }

    @Test
    void easeChangesTheWayBetweenPoints() throws FxMistake {
        Curve smooth = read("{\"by\":\"x\",\"points\":[[0,0],[1,1]],\"ease\":\"smooth\"}");
        assertEquals(0.5F, smooth.at(x(0.5F)), 1e-6);
        assertTrue(smooth.at(x(0.25F)) < 0.25F);
        Curve step = read("{\"by\":\"x\",\"points\":[[0,0],[1,1]],\"ease\":\"step\"}");
        assertEquals(0, step.at(x(0.99F)));
        assertEquals(1, step.at(x(1)));
    }

    @Test
    void everyLetsTheInputRunRound() throws FxMistake {
        Curve curve = read("{\"by\":\"x\",\"every\":40,\"points\":[[0,0],[1,8]]}");
        assertEquals(2, curve.at(x(10)), 1e-5);
        assertEquals(2, curve.at(x(50)), 1e-5);
        assertEquals(2, curve.at(x(4010)), 1e-3);
    }

    @Test
    void timesAndPlusPutCurvesTogether() throws FxMistake {
        Curve curve =
                read(
                        "{\"by\":\"x\",\"points\":[[0,1],[1,2]],\"times\":{\"by\":\"k\",\"points\":[[0,0],[4,8]]},"
                                + "\"plus\":0.5}");
        assertEquals(2 * 6 + 0.5F, curve.at(x(1)));
    }

    @Test
    void wanderDriftsWithinItsAmountAndIsTheSameAtTheSameTime() throws FxMistake {
        Curve curve = read("{\"points\":[[0,5]],\"wander\":[2,40]}");
        float least = 99, most = -99;
        for (int time = 0; time < 4000; time += 7) {
            float t = time;
            Inputs in = name -> name.equals("time") ? t : 0;
            float value = curve.at(in);
            assertEquals(value, curve.at(in));
            least = Math.min(least, value);
            most = Math.max(most, value);
        }
        assertTrue(least >= 3 && most <= 7, least + " to " + most);
        assertTrue(most - least > 2, "it hardly moves: " + least + " to " + most);
    }

    @Test
    void colorsAreJoinedToo() throws FxMistake {
        Curve color =
                Curve.read(
                        JsonParser.parseString(
                                "{\"by\":\"x\",\"points\":[[0,\"#000000\"],[1,\"#ff8040\"]]}"),
                        "c",
                        INPUTS,
                        true);
        assertEquals(0x000000, color.colorAt(x(0)));
        assertEquals(0x804020, color.colorAt(x(0.5F)));
        assertEquals(0xff8040, color.colorAt(x(2)));
        assertEquals(
                0x12ab9f,
                Curve.read(JsonParser.parseString("\"#12ab9f\""), "c", INPUTS, true).colorAt(x(0)));
    }

    @Test
    void mistakesAreNamed() {
        assertEquals("c: a number or a curve, not true", message("true"));
        assertEquals(
                "c.points: a list of pairs [input, result] is needed", message("{\"by\":\"x\"}"));
        assertEquals(
                "c.points[1]: inputs must grow from pair to pair",
                message("{\"by\":\"x\",\"points\":[[1,0],[1,2]]}"));
        assertEquals(
                "c.by: is needed to know what the points follow",
                message("{\"points\":[[0,0],[1,2]]}"));
        assertEquals(
                "c.ease: linear, smooth or step, not \"bouncy\"",
                message("{\"by\":\"x\",\"points\":[[0,0],[1,2]],\"ease\":\"bouncy\"}"));
        assertEquals("c: a curve has no \"point\"", message("{\"by\":\"x\",\"point\":[]}"));
        assertEquals(
                "c.points[0]: a number, not \"a\"",
                message("{\"by\":\"x\",\"points\":[[\"a\",0]]}"));
        assertNotEquals("", message("{\"by\":\"x\",\"points\":[[0,1]],\"wander\":[1,0]}"));
        assertThrows(
                FxMistake.class,
                () -> Curve.read(JsonParser.parseString("\"red\""), "c", INPUTS, true));
    }

    private static String message(String json) {
        return assertThrows(FxMistake.class, () -> read(json)).getMessage();
    }
}
