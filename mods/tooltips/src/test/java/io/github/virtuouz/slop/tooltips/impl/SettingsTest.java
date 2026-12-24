package io.github.virtuouz.slop.tooltips.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SettingsTest {
    @TempDir Path folder;

    @Test
    void aMissingFileIsWrittenWithEverySetting() throws IOException {
        Path file = folder.resolve("slop_tooltips.json");
        assertEquals(Settings.DEFAULTS, Settings.load(file));
        assertTrue(Files.readString(file).contains("\"wrap_width_share\": 0.45"));
    }

    @Test
    void valuesAreKeptAndMissingOnesAdded() throws IOException {
        Path file = folder.resolve("slop_tooltips.json");
        Files.writeString(file, "{\"scroll\": false}");
        assertFalse(Settings.load(file).scroll());
        String written = Files.readString(file);
        assertTrue(written.contains("\"scroll\": false"));
        assertTrue(written.contains("\"wrap\": true"));
    }

    @Test
    void aBrokenFileIsLeftAlone() throws IOException {
        Path file = folder.resolve("slop_tooltips.json");
        for (String broken : new String[] {"{", "[]", "{\"wrap_width_share\": 9}"}) {
            Files.writeString(file, broken);
            assertEquals(Settings.DEFAULTS, Settings.load(file));
            assertEquals(broken, Files.readString(file));
        }
    }
}
