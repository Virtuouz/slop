package io.github.virtuouz.slop.poi.impl;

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
        Path file = folder.resolve("slop_poi.json");
        assertEquals(Settings.DEFAULTS, Settings.load(file));
        assertTrue(Files.readString(file).contains("\"left_out\""));
    }

    @Test
    void placesCanBeLeftOutOrSwitchedOff() throws IOException {
        Path file = folder.resolve("slop_poi.json");
        Files.writeString(file, "{\"left_out\": [\"slop_poi:crypt\"]}");
        Settings settings = Settings.load(file);
        assertFalse(settings.allows("slop_poi:crypt"));
        assertTrue(settings.allows("slop_poi:outpost"));
        assertFalse(new Settings(false, 24, List.of()).allows("slop_poi:outpost"));
    }

    @Test
    void aBrokenFileIsKept() throws IOException {
        Path file = folder.resolve("slop_poi.json");
        Files.writeString(file, "{\"distance\": 1}");
        assertEquals(Settings.DEFAULTS, Settings.load(file));
        assertEquals("{\"distance\": 1}", Files.readString(file));
    }
}
