package io.github.virtuouz.slop.armor.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.virtuouz.slop.core.api.config.ConfigFile;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ArmorConfigTest {
    @TempDir Path dir;

    /** What is found was called tiers before issue #330. */
    @Test
    void anOlderFileKeepsWhatItsOwnerSet() throws IOException {
        Path path = dir.resolve("test.json");
        Files.writeString(
                path,
                """
                {"tiers": {"tier_4_armor": 0.7, "tier_5_armor": 1.5, "weights": [1, 2, 3, 4, 5],
                 "boss_chance": 0.3}, "reroll_levels": 7}\
                """);
        ConfigFile<ArmorConfig> file =
                new ConfigFile<>(
                        "test", path, ArmorConfig.CODEC, ArmorConfig.DEFAULT, ArmorConfig.UPGRADE);
        assertTrue(file.load());
        ArmorConfig.Found found = file.get().found();
        assertEquals(0.7, found.armor(4));
        assertEquals(1.5, found.armor(5));
        assertEquals(List.of(1, 2, 3, 4, 5), found.weights());
        assertEquals(0.3, found.bossChance());
        assertEquals(ArmorConfig.DEFAULT.found().deepChestChance(), found.deepChestChance());
        assertEquals(7, file.get().rerollLevels());
    }
}
