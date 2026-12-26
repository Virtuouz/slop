package io.github.virtuouz.slop.biomes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SettingsTest {
    @TempDir Path folder;

    @Test
    void aMissingFileIsWrittenWithTheDefaults() throws IOException {
        Path file = folder.resolve("slop_biomes.json");
        assertEquals(Settings.DEFAULTS, Settings.load(file));
        assertTrue(Files.readString(file).contains("\"common\": 1.0"));
    }

    @Test
    void biomesCanBeLeftOutOrSwitchedOff() throws IOException {
        Path file = folder.resolve("slop_biomes.json");
        Files.writeString(file, "{\"left_out\": [\"a:wood\"], \"common\": 0.5}");
        Settings settings = Settings.load(file);
        assertEquals(0.5, settings.common());
        assertFalse(settings.allows("a:wood"));
        assertTrue(settings.allows("a:moor"));
        assertFalse(new Settings(false, 1, List.of()).allows("a:moor"));
        assertFalse(new Settings(true, 0, List.of()).allows("a:moor"));
        assertTrue(Files.readString(file).contains("\"enabled\""), "completed");
    }

    @Test
    void aBrokenFileIsKept() throws IOException {
        Path file = folder.resolve("slop_biomes.json");
        Files.writeString(file, "{\"common\": -1}");
        assertEquals(Settings.DEFAULTS, Settings.load(file));
        assertEquals("{\"common\": -1}", Files.readString(file));
    }
}
