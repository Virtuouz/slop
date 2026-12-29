package io.github.virtuouz.slop.biomes.atmosphere;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import io.github.virtuouz.slop.biomes.data.Atmosphere;
import io.github.virtuouz.slop.biomes.data.Mistake;
import io.github.virtuouz.slop.biomes.data.PartKind;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AtmosphereTest {
    private static final Atmosphere FULL = new Atmosphere(1, Optional.empty(), 1, 1);

    private static Atmosphere read(String mood) {
        return PartKind.MOOD.read(JsonParser.parseString(mood).getAsJsonObject()).client();
    }

    @Test
    void oldFilesHaveNoExtraEffects() {
        assertEquals(Atmosphere.NONE, read("{fog:'#223344'}"));
        assertEquals(Atmosphere.NONE, read("{client:{}}"));
        for (String bad :
                new String[] {"fog:1.01", "fog:-1.01", "pulse:-1", "darken:2", "period:0.1"}) {
            Mistake mistake = assertThrows(Mistake.class, () -> read("{client:{" + bad + "}}"));
            assertTrue(mistake.getMessage().contains("client"));
        }
    }

    @Test
    void thinFogFadesOutAndStaysWithinView() {
        Atmosphere thin = read("{client:{fog:-0.75}}");
        Blend view = new Blend();
        for (int i = 0; i < 100; i++) {
            view.tick(thin, 64, false, 0.1);
        }
        float strength = view.fog(1);
        assertEquals(-0.75F, strength);
        assertEquals(29.6F, Blend.fogStart(strength, 8, 80), 0.001F);
        assertEquals(128, Blend.fogEnd(strength, 80, 160));
        assertEquals(160, Blend.fogEnd(strength, 160, 160));
        view.tick(Atmosphere.NONE, 64, false, 0.05);
        assertTrue(view.fog(1) > strength && view.fog(1) < 0);
        assertEquals(36, Blend.fogEnd(1, 80, 160));
        assertEquals(80, Blend.fogEnd(0, 80, 160));
    }

    @Test
    void lowFogThinsWithHeight() {
        Atmosphere low = read("{client:{fog:0.8,fog_top:80}}");
        assertEquals(0.8F, low.fogAt(-20));
        assertEquals(0.4F, low.fogAt(72));
        assertEquals(0, low.fogAt(80));
        assertEquals(0, low.fogAt(100));
        assertEquals(1, FULL.fogAt(200));
    }

    @Test
    void crossingAndTurningBackContinueFromTheLastFrame() {
        Blend view = new Blend();
        view.tick(FULL, 80, false, 0.05);
        float inside = view.fog(1);
        assertTrue(inside > 0 && inside < 0.1F);
        assertEquals(inside / 2, view.fog(0.5F));
        assertEquals(1 - inside, view.sky(1));
        view.tick(Atmosphere.NONE, 80, false, 0.05);
        assertEquals(inside, view.fog(0));
        assertTrue(view.fog(1) > 0 && view.fog(1) < inside);
        for (int i = 0; i < 120; i++) {
            view.tick(Atmosphere.NONE, 80, false, 0.05);
        }
        assertClear(view);
    }

    @Test
    void thePulseIsSlowEvenAfterALongPauseAndCanBeHidden() {
        Blend view = new Blend();
        for (int i = 1; i <= 160; i++) {
            float before = view.daylight();
            view.tick(FULL, 80, false, 0.05);
            assertTrue(Math.abs(view.daylight() - before) < 0.003);
            assertTrue(view.daylight() >= 0.88F && view.daylight() <= 1);
            if (i == 80) {
                assertEquals(0.88F, view.daylight(), 0.001F);
            }
        }
        assertEquals(1, view.daylight());
        view.tick(FULL, 80, false, 100);
        assertTrue(view.daylight() > 0.999F);
        for (int i = 0; i < 160; i++) {
            view.tick(FULL, 80, true, 0.05);
            assertEquals(1, view.daylight());
        }
        assertEquals(1, view.fog(1));
        assertEquals(0, view.sky(1));
        view.clear();
        assertClear(view);
    }

    private static void assertClear(Blend view) {
        assertEquals(0, view.fog(0));
        assertEquals(0, view.fog(1));
        assertEquals(1, view.sky(0));
        assertEquals(1, view.sky(1));
        assertEquals(1, view.daylight());
    }

    @Test
    void localSwitchLeavesTheFileAlone(@TempDir Path folder) throws IOException {
        Path path = folder.resolve("slop_biomes_client.json");
        assertTrue(AtmosphereSettings.load(path));
        assertTrue(Files.readString(path).contains("\"enabled\": true"));
        Files.writeString(path, "{\"enabled\":false}");
        assertFalse(AtmosphereSettings.load(path));
        Files.writeString(path, "{");
        assertFalse(AtmosphereSettings.load(path));
        assertEquals("{", Files.readString(path));
    }
}
