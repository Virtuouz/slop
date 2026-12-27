package io.github.virtuouz.slop.bosses.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.virtuouz.slop.core.api.config.ConfigFile;
import io.github.virtuouz.slop.core.api.gear.score.ScoreRange;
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

    /** Only a number that is still the old default changes. */
    @Test
    void anOlderFileGetsTheHealthForGroups() throws IOException {
        for (int combat : new int[] {75, 90}) {
            Path path = dir.resolve("group" + combat + ".json");
            Files.writeString(
                    path,
                    """
                    {"config_version": 1, "group": {
                      "health_percent_per_extra_player": 60.0,
                      "combat_health_percent_per_extra_player": %d.0}}\
                    """
                            .formatted(combat));
            ConfigFile<BossConfig> file =
                    new ConfigFile<>(
                            "test", path, BossConfig.CODEC, BossConfig.DEFAULT, BossConfig.UPGRADE);
            assertTrue(file.load());
            assertEquals(BossConfig.UPGRADE.version(), file.get().version());
            assertEquals(60, file.get().group().health(false));
            assertEquals(combat == 75 ? 50 : 90, file.get().group().health(true));
        }
    }

    /** Until version 2 a weapon was asked for by steps from 1 to 5. */
    @Test
    void anOlderFileAsksForWeaponsByScore() throws IOException {
        Path path = dir.resolve("weapons.json");
        Files.writeString(
                path,
                """
                {"config_version": 2, "bosses": {
                  "aveline": {"weapon_min_tier": 4, "weapon_max_tier": 5},
                  "morwenna": {"weapon_min_tier": 5, "weapon_max_tier": 2},
                  "ondine": {"weapon_min_tier": 0, "weapon_max_tier": 0},
                  "celophane": {"health": 777}}}\
                """);
        ConfigFile<BossConfig> file =
                new ConfigFile<>(
                        "test", path, BossConfig.CODEC, BossConfig.DEFAULT, BossConfig.UPGRADE);
        assertTrue(file.load());
        var bosses = file.get().bosses();
        assertEquals(ScoreRange.old(4, 5), bosses.aveline().weaponScore());
        // It took the lower of the two for both then.
        assertEquals(ScoreRange.old(2, 2), bosses.morwenna().weaponScore());
        assertEquals(new ScoreRange(0, 0), bosses.ondine().weaponScore());
        assertEquals(
                BossConfig.DEFAULT.bosses().celophane().weaponScore(),
                bosses.celophane().weaponScore());
        assertFalse(Files.readString(path).contains("weapon_min_tier"));
    }

    /** Aveline's death is longer since version 4, unless someone has set their own. */
    @Test
    void anOlderFileShowsAllOfAvelinesDeath() throws IOException {
        for (double seconds : new double[] {3, 5}) {
            Path path = dir.resolve("death" + seconds + ".json");
            Files.writeString(
                    path,
                    "{\"config_version\": 3, \"bosses\": {\"aveline\": {\"death_seconds\": "
                            + seconds
                            + "}, \"celophane\": {\"death_seconds\": 3.0}}}");
            ConfigFile<BossConfig> file =
                    new ConfigFile<>(
                            "test", path, BossConfig.CODEC, BossConfig.DEFAULT, BossConfig.UPGRADE);
            assertTrue(file.load());
            var bosses = file.get().bosses();
            assertEquals(seconds == 3 ? 7.2 : 5, bosses.aveline().deathSeconds());
            assertEquals(3, bosses.celophane().deathSeconds());
        }
    }
}
