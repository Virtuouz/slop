package io.github.virtuouz.slop.graves.client;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import org.junit.jupiter.api.Test;

final class PictureTest {
    private static final Path MOD = Path.of(System.getProperty("slop.graves.folder"));
    private static final Path ART = MOD.resolve("art/game/textures/grave");
    private static final Path GAME =
            MOD.resolve("src/main/resources/assets/slop_graves/textures/grave");

    @Test
    void theNumbersAreThoseOfTheArt() throws IOException {
        JsonObject art =
                JsonParser.parseString(Files.readString(ART.resolve("grave.json")))
                        .getAsJsonObject();
        JsonObject flame = art.getAsJsonObject("flame");
        assertEquals(flame.get("columns").getAsInt(), Picture.COLUMNS);
        assertEquals(flame.get("rows").getAsInt(), Picture.ROWS);
        JsonObject states = flame.getAsJsonObject("states");
        assertEquals(states.size(), Picture.values().length);
        for (Picture one : Picture.values()) {
            JsonObject state = states.getAsJsonObject(one.name().toLowerCase(Locale.ROOT));
            assertEquals(state.get("row").getAsInt(), one.row, one + " row");
            assertEquals(state.get("frames").getAsInt(), one.frames, one + " frames");
            assertEquals(state.get("fps").getAsInt(), one.fps, one + " fps");
            assertEquals(state.has("loop"), one.loops(), one + " loop");
        }
        for (String sheet : new String[] {"flame.png", "soot.png"}) {
            assertArrayEquals(
                    Files.readAllBytes(ART.resolve(sheet)),
                    Files.readAllBytes(GAME.resolve(sheet)),
                    sheet);
        }
    }

    @Test
    void theLessTimeTheMoreRestless() {
        assertEquals(Picture.CALM, Picture.standing(1));
        assertEquals(Picture.CALM, Picture.standing(0.51));
        assertEquals(Picture.UNEASY, Picture.standing(0.5));
        assertEquals(Picture.UNEASY, Picture.standing(0.26));
        assertEquals(Picture.RESTLESS, Picture.standing(0.25));
        assertEquals(Picture.RESTLESS, Picture.standing(0.084));
        assertEquals(Picture.ENDING, Picture.standing(1 / 12.0));
        assertEquals(Picture.ENDING, Picture.standing(0));
    }

    @Test
    void aStandingFlameNeverStandsStill() {
        for (Picture one :
                new Picture[] {Picture.CALM, Picture.UNEASY, Picture.RESTLESS, Picture.ENDING}) {
            for (int tick = 0; tick < 200; tick++) {
                double next = tick + 20.0 / one.fps + 0.001;
                assertNotEquals(one.frame(tick), one.frame(next), one + " at " + tick);
            }
        }
    }

    @Test
    void theItemsFallAtThePictureTheyWereDrawnFor() {
        // Picture 5, counted from 0 as in the art's own films, begins just after 8 ticks.
        assertEquals(4, Picture.POP.frame(8));
        assertEquals(5, Picture.POP.frame(8.4));
        assertEquals(-1, Picture.POP.frame(27));
        assertEquals(-1, Picture.SAVED.frame(74));
    }
}
