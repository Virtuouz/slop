package io.github.virtuouz.slop.fortune.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.virtuouz.slop.core.api.config.ConfigFile;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FortuneConfigTest {
    @TempDir Path dir;

    private FortuneConfig read(String json) throws IOException {
        Path path = dir.resolve("test.json");
        Files.writeString(path, json);
        var file =
                new ConfigFile<>(
                        "test",
                        path,
                        FortuneConfig.CODEC,
                        FortuneConfig.DEFAULT,
                        FortuneConfig.UPGRADE);
        assertTrue(file.load());
        return file.get();
    }

    @Test
    void enchantmentsCountNothing() {
        assertEquals(0, FortuneConfig.DEFAULT.strongEnchantment());
        assertEquals(0, FortuneConfig.DEFAULT.otherEnchantment());
    }

    @Test
    void anOlderFileTakesTheNewDefaults() throws IOException {
        FortuneConfig read =
                read("{\"strong_enchantment\": 20.0, \"other_enchantment\": 2.5, \"loot\": false}");
        assertEquals(0, read.strongEnchantment());
        assertEquals(0, read.otherEnchantment());
        assertEquals(false, read.loot());
        assertEquals(2, read.version());
    }

    @Test
    void pointsSomebodySetStay() throws IOException {
        FortuneConfig read = read("{\"strong_enchantment\": 10.0, \"other_enchantment\": 1.0}");
        assertEquals(10, read.strongEnchantment());
        assertEquals(1, read.otherEnchantment());
    }

    @Test
    void aCurrentFileKeepsTheOldNumbers() throws IOException {
        FortuneConfig read = read("{\"config_version\": 2, \"strong_enchantment\": 20.0}");
        assertEquals(20, read.strongEnchantment());
    }
}
