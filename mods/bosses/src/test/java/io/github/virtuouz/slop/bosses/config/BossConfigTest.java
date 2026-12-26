package io.github.virtuouz.slop.bosses.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.virtuouz.slop.core.api.config.ConfigFile;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BossConfigTest {
    @TempDir Path dir;

    /** From before everyone got a bag, when a share of the damage counted. */
    @Test
    void anOlderFileIsTakenOver() throws IOException {
        Path path = dir.resolve("test.json");
        String old =
                """
                {"group": {"max_extra_players": 2, "reward_min_damage_percent": 25.0},
                 "bosses": {"aveline": {"health": 777}}}\
                """;
        Files.writeString(path, old);
        ConfigFile<BossConfig> file =
                new ConfigFile<>(
                        "test", path, BossConfig.CODEC, BossConfig.DEFAULT, BossConfig.UPGRADE);
        assertTrue(file.load());
        assertEquals(2, file.get().group().maxExtraPlayers());
        assertEquals(777, file.get().bosses().aveline().health());
        assertEquals(40, file.get().weaponDropPercent());
        String upgraded = Files.readString(path);
        assertFalse(upgraded.contains("reward_min_damage_percent"));
        assertEquals(old, Files.readString(dir.resolve("test.json.old")));
        assertTrue(file.load());
        assertEquals(upgraded, Files.readString(path));
    }
}
