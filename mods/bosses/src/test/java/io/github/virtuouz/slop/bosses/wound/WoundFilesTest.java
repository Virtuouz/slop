package io.github.virtuouz.slop.bosses.wound;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.bosses.client.wound.FistModel;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;

/** The Wounds that come with the mod, and the fist in them. */
class WoundFilesTest {
    private static final List<String> LOOKS = List.of("fist", "sky_fist", "uppercut", "sleeve");

    private static Reader open(String path) {
        var in = WoundFilesTest.class.getResourceAsStream(path);
        assertNotNull(in, path + " is missing");
        return new InputStreamReader(in, StandardCharsets.UTF_8);
    }

    /** One with no usual number in it, so that all of them are written. */
    private static JsonElement all() {
        WoundLook odd =
                new WoundLook(
                        20,
                        9,
                        1,
                        true,
                        20,
                        20,
                        1,
                        new WoundLook.Times(2, 2, 2),
                        new WoundLook.Ring(1, 1, 1),
                        new WoundLook.Fist(3, true),
                        new WoundLook.Colors(1, 2, 3, 4, 5, 6));
        return WoundLook.CODEC.encodeStart(JsonOps.INSTANCE, odd).getOrThrow();
    }

    private static Set<String> names(JsonElement file) {
        Set<String> names = new TreeSet<>();
        for (var entry : file.getAsJsonObject().entrySet()) {
            names.add(entry.getKey());
            if (entry.getValue().isJsonObject()) {
                names(entry.getValue()).forEach(name -> names.add(entry.getKey() + "." + name));
            }
        }
        return names;
    }

    private static WoundLook look(String name) throws IOException {
        try (Reader in = open("/data/slop_bosses/slop_wound/" + name + ".json")) {
            JsonElement file = JsonParser.parseReader(in);
            WoundLook look = WoundLook.CODEC.parse(JsonOps.INSTANCE, file).getOrThrow();
            assertEquals(names(all()), names(file), name + " doesn't name every number");
            return look;
        }
    }

    @Test
    void theyAreRight() throws IOException {
        for (String name : LOOKS) {
            look(name);
        }
        assertTrue(look("uppercut").flat());
        assertTrue(look("uppercut").fist().opens());
        assertEquals(0, look("sleeve").fist().size());
    }

    /** The edge of the ring is that of the danger: nothing else may lie across it. */
    @Test
    void aTearInTheGroundStaysInItsRing() throws IOException {
        WoundLook look = look("uppercut");
        double farthest = WoundLook.FARTHEST_EDGE * look.length() / 2;
        assertTrue(farthest < look.ring().radius(), "its ends: " + farthest);
        double echo = look.echoes() == 0 ? 0 : look.echoSide(1) + look.width() / 2 * 0.87;
        assertTrue(look.echoes() <= 2 && echo < look.ring().radius(), "beside it: " + echo);
    }

    /** However large somebody asks for it, it can still be sent to the players. */
    @Test
    void ofAnySizeItCanBeSent() throws IOException {
        for (String name : LOOKS) {
            for (double size : new double[] {0.1, 1, 10}) {
                WoundLook.CODEC.encodeStart(JsonOps.INSTANCE, look(name).sized(size)).getOrThrow();
            }
        }
    }

    /** Its arm has to reach from the tear to the ground, or its end would be seen in the air. */
    @Test
    void theArmIsLongEnough() throws IOException {
        FistModel fist;
        try (Reader in = open("/assets/slop_bosses/mesh/celophane_fist.json")) {
            fist = FistModel.read(in);
        }
        for (String name : LOOKS) {
            WoundLook look = look(name);
            if (look.fist().size() > 0) {
                double way = look.flat() ? look.height() : Math.hypot(look.height(), look.behind());
                double has = (fist.arm() + fist.knuckles()) * look.fist().size();
                assertTrue(has >= way, name + ": " + has + " of " + way);
            }
        }
    }

    @Test
    void everySkinHasItsPictures() {
        assertFalse(Wounds.SKINS.isEmpty());
        for (String skin : Wounds.SKINS) {
            for (String part : List.of("", "_glow")) {
                String path = "/assets/slop_bosses/textures/effect/celophane_fist_" + skin + part;
                assertNotNull(getClass().getResource(path + ".png"), path);
            }
        }
    }

    /** The fist is that of the form she has, and a form that nobody named has the usual one. */
    @Test
    void theSkinGoesWithTheForm() {
        Map<String, String> skins = Map.of(Wounds.USUAL, Wounds.GALAXY, "second", Wounds.NIGHT);
        assertEquals(Wounds.GALAXY, Wounds.skinOf("", skins));
        assertEquals(Wounds.NIGHT, Wounds.skinOf("second", skins));
        assertEquals(Wounds.GALAXY, Wounds.skinOf("third", skins));
        assertEquals(Wounds.PORCELAIN, Wounds.skinOf("", Map.of()));
    }
}
