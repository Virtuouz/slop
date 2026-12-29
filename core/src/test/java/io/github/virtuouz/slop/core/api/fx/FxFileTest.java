package io.github.virtuouz.slop.core.api.fx;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import io.github.virtuouz.slop.core.impl.fx.FlamePlan;
import io.github.virtuouz.slop.core.impl.fx.Lens;
import io.github.virtuouz.slop.core.impl.fx.RingPlan;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class FxFileTest {
    private static final String RING =
            "{\"kind\":\"slop_core:ring\",\"texture\":\"a:b\",\"inner\":1,\"outer\":2}";

    private static FxFile read(String json) throws FxMistake {
        return FxFile.read("test:effect", JsonParser.parseString(json));
    }

    private static String mistake(String json) {
        return assertThrows(FxMistake.class, () -> read(json)).getMessage();
    }

    @Test
    void depthIsOptionalAndBounded() throws FxMistake {
        FxFile file =
                read(
                        """
                        {"layers":[
                        {"kind":"slop_core:ring","texture":"a:b","inner":0,"outer":1,"depth":0.3},
                        {"kind":"slop_core:flame_sheet","from":0,"to":360,"inner":1,"outer":2,"depth":0.3}
                        ]}
                        """);
        assertEquals(.3F, ((RingPlan) file.layers().get(0).plan()).depth());
        assertEquals(.3F, ((FlamePlan) file.layers().get(1).plan()).depth());
        assertTrue(
                mistake("{\"layers\":[" + RING.replace("}", ",\"depth\":1.1}") + "]}")
                        .startsWith("layers[0].depth:"));
    }

    @Test
    void rimTouchesTheLensThroughoutAnOrbit() {
        Vector3f last = null;
        for (int i = 0; i <= 360; i++) {
            double a = Math.toRadians(i);
            Vector3f eye = new Vector3f(12 * (float) Math.sin(a), 0, 12 * (float) Math.cos(a));
            Lens lens = new Lens(eye, .3F, 1);
            Vector3f edge = lens.rim(1, 0, 1, 0);
            assertTrue(edge.distance(lens.surface(1, 0, 1, 1)) < .0001F);
            assertEquals(1, edge.x * edge.x + edge.z * edge.z / .09F, .0001F);
            if (last != null) assertTrue(edge.distance(last) < .07F);
            if (i == 90 || i == 270) assertEquals(.3F, Math.abs(edge.z), .002F);
            last = edge;
        }
    }

    @Test
    void readsEverythingTheDocumentNames() throws FxMistake {
        FxFile file =
                read(
                        """
                        {
                          "life": {"start": 20, "hold": 100, "end": 30},
                          "range": 96, "detail": [10, 20], "warning": false,
                          "values": {"open": {"from": 0.5, "rise": 3, "fall": 24}},
                          "at": {"bone": "halo", "late": 5,
                                 "else": {"bone": "chest", "offset": [0, 1.3, -0.6]}},
                          "layers": [
                            {"kind": "slop_core:ring", "until": 1, "texture": "a:b",
                             "inner": {"by": "open", "points": [[0, 1], [1, 3]]}, "outer": 2,
                             "gap": {"at": 10, "width": 40, "soft": 5}, "blend": "cover"},
                            {"kind": "slop_core:flame_sheet", "at": {"on": "second", "part": "eyes"},
                             "far": {"turn": [0, 90, 0]}, "shape": "wall",
                             "from": -40, "to": 0, "inner": 0, "outer": 3}
                          ]
                        }
                        """);
        assertEquals(new Life(20, 100, 30), file.life());
        assertEquals(96, file.range());
        assertEquals(new FxFile.Value(0.5F, 3, 24), file.values().get("open"));
        FxFile.Layer ring = file.layers().get(0);
        assertEquals(1, ring.until());
        assertEquals("halo", ring.at().bone());
        assertEquals(5, ring.at().late());
        assertEquals("chest", ring.at().otherwise().bone());
        assertEquals(1.3F, ring.at().otherwise().offset()[1]);
        assertTrue(ring.plan().covers());
        assertEquals(2, ((RingPlan) ring.plan()).inner().at(name -> 0.5F));
        FxFile.Layer flame = file.layers().get(1);
        assertTrue(flame.at().second());
        assertEquals(Attach.Part.EYES, flame.at().part());
        assertNotNull(flame.far());
        assertEquals(90, flame.far().turn()[1]);
        assertEquals(FxFile.PLAIN, flame.until());
        assertTrue(((FlamePlan) flame.plan()).wall());
    }

    @Test
    void theShortestFileHasItsDefaults() throws FxMistake {
        FxFile file = read("{\"layers\":[" + RING + "]}");
        assertEquals(new Life(0, -1, 10), file.life());
        assertEquals(64, file.range());
        assertFalse(file.warning());
        assertEquals(Attach.PLAIN, file.layers().get(0).at());
        assertFalse(file.layers().get(0).plan().covers());
        assertEquals(0, ((RingPlan) file.layers().get(0).plan()).depth());
    }

    @Test
    void mistakesAreNamedWithTheirPlace() {
        assertEquals("an effect is a part in { }", mistake("[]"));
        assertEquals("layers: is needed", mistake("{}"));
        assertEquals("layers: at least one layer is needed", mistake("{\"layers\":[]}"));
        assertEquals(
                "layers[0].inner: a number or a curve, not \"wide\"",
                mistake(
                        "{\"layers\":["
                                + RING.replace("\"inner\":1", "\"inner\":\"wide\"")
                                + "]}"));
        assertEquals(
                "layers[0].raduis: is not known here",
                mistake("{\"layers\":[" + RING.replace("}", ",\"raduis\":2}") + "]}"));
        assertEquals("lief: is not known here", mistake("{\"lief\":{},\"layers\":[" + RING + "]}"));
        assertTrue(
                mistake("{\"layers\":[{\"kind\":\"slop_core:rnig\"}]}")
                        .startsWith("layers[0].kind: \"slop_core:rnig\" is no kind; there are "));
        assertEquals(
                "layers[0].texture: is needed",
                mistake("{\"layers\":[{\"kind\":\"slop_core:ring\",\"inner\":1,\"outer\":2}]}"));
        assertEquals(
                "life.hold: from -1.0 to 72000.0, not -5.0",
                mistake("{\"life\":{\"hold\":-5},\"layers\":[" + RING + "]}"));
        assertEquals(
                "values.age: is an input every effect has; choose another name",
                mistake("{\"values\":{\"age\":{}},\"layers\":[" + RING + "]}"));
        assertEquals(
                "at.else: is only for when a bone is named",
                mistake("{\"at\":{\"else\":{}},\"layers\":[" + RING + "]}"));
        assertEquals(
                "layers[0].blend: light or cover, not \"add\"",
                mistake("{\"layers\":[" + RING.replace("}", ",\"blend\":\"add\"}") + "]}"));
    }

    @Test
    void aCurveMayOnlyFollowWhatIsThere() {
        String curve = "{\"by\":\"opne\",\"points\":[[0,1],[1,2]]}";
        assertTrue(
                mistake("{\"layers\":[" + RING.replace("\"inner\":1", "\"inner\":" + curve) + "]}")
                        .startsWith("layers[0].inner.by: \"opne\" is no input; there are age, "));
        // Once the file names it, it is one.
        assertNotNull(
                assertDoesNotThrowRead(
                        "{\"values\":{\"opne\":{}},\"layers\":["
                                + RING.replace("\"inner\":1", "\"inner\":" + curve)
                                + "]}"));
    }

    private static FxFile assertDoesNotThrowRead(String json) {
        try {
            return read(json);
        } catch (FxMistake mistake) {
            throw new AssertionError(mistake);
        }
    }

    @Test
    void aWarningMustBeSeenOnEverySetting() {
        // Added light alone can't be seen against a bright sky.
        assertTrue(
                mistake("{\"warning\":true,\"layers\":[" + RING + "]}")
                        .startsWith("warning: a warning needs a layer"));
        // And what covers must not be left out when detail is turned down.
        String covers = RING.replace("}", ",\"blend\":\"cover\"}");
        assertTrue(
                mistake(
                                "{\"warning\":true,\"layers\":["
                                        + covers.replace("}", ",\"until\":1}")
                                        + "]}")
                        .startsWith("warning: a warning needs a layer"));
        assertTrue(
                assertDoesNotThrowRead("{\"warning\":true,\"layers\":[" + covers + "]}").warning());
    }

    private static String plumes(String more) {
        return """
        {"layers": [{"kind": "slop_core:flame_sheet", "shape": "plumes", "plumes": 3,
          "from": 10, "to": 90, "inner": 0, "outer": 3%s}]}
        """
                .formatted(more);
    }

    @Test
    void aPlumeMayHaveItsOwnLengthAndCurl() throws FxMistake {
        FxFile file = read(plumes(", \"lengths\": [1, 0.8, 0.5], \"curls\": [1, 0, -1]"));
        FlamePlan plan = (FlamePlan) file.layers().get(0).plan();
        assertEquals(0.5F, plan.lengths()[2]);
        assertEquals(-1, plan.curls()[2]);
        assertEquals(0, ((FlamePlan) read(plumes("")).layers().get(0).plan()).lengths().length);
    }

    @Test
    void saysWhenTheListDoesNotFitThePlumes() {
        assertTrue(mistake(plumes(", \"lengths\": [1, 0.8]")).contains("a list of 3 numbers"));
        assertTrue(mistake(plumes(", \"lengths\": [1, 0.8, 2]")).contains("lengths"));
        assertTrue(mistake(plumes(", \"curls\": [1, 9, 0]")).contains("curls"));
    }
}
