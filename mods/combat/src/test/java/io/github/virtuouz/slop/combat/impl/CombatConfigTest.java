package io.github.virtuouz.slop.combat.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.virtuouz.slop.core.api.config.ConfigFile;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CombatConfigTest {
    @TempDir Path folder;

    @Test
    void aDurationAloneDoesNotEnableTheSwapLock() throws IOException {
        assertFalse(CombatConfig.DEFAULT.lockAbilitiesOnSwap());
        CombatConfig old = load("{\"ability_swap_lock\": 7}");
        assertFalse(old.lockAbilitiesOnSwap());
        assertEquals(7, old.abilitySwapLock());
        CombatConfig enabled = load("{\"lock_abilities_on_swap\": true}");
        assertTrue(enabled.lockAbilitiesOnSwap());
        assertEquals(3, enabled.abilitySwapLock());
    }

    @Test
    void earlyMobMovementDefaultsOffAndHonorsTheServerSetting() throws IOException {
        assertFalse(CombatConfig.DEFAULT.earlyMobMovement());
        assertFalse(load("{}").earlyMobMovement());
        assertTrue(load("{\"early_mob_movement\": true}").earlyMobMovement());
        assertFalse(load("{\"early_mob_movement\": false}").earlyMobMovement());
    }

    private CombatConfig load(String json) throws IOException {
        Path path = folder.resolve("slop_combat.json");
        Files.writeString(path, json);
        ConfigFile<CombatConfig> file =
                new ConfigFile<>(
                        "slop_combat",
                        path,
                        CombatConfig.CODEC,
                        CombatConfig.DEFAULT,
                        CombatConfig.UPGRADE);
        assertTrue(file.load());
        return file.get();
    }

    @Test
    void anOlderFileGetsTheFasterRoll() throws IOException {
        CombatConfig read =
                load("{\"roll_seconds\": 0.6, \"roll_rest_seconds\": 0.2, \"heavy_cost\": 33}");
        assertEquals(RollConfig.DEFAULT, read.roll());
        assertEquals(33, read.heavyCost());
        assertTrue(Files.exists(folder.resolve("slop_combat.json.old")));
    }

    @Test
    void ownValuesStay() throws IOException {
        CombatConfig read = load("{\"roll_seconds\": 0.8, \"roll_rest_seconds\": 0}");
        assertEquals(0.8, read.roll().seconds());
        assertEquals(0, read.roll().restSeconds());
    }

    @Test
    void theOldValuesCanBeSetAgain() throws IOException {
        CombatConfig read = load("{\"config_version\": 2, \"roll_seconds\": 0.6}");
        assertEquals(0.6, read.roll().seconds());
    }
}
