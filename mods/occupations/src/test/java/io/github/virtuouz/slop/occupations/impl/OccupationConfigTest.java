package io.github.virtuouz.slop.occupations.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.Test;

class OccupationConfigTest {
    @Test
    void oldGearGetsJustTheNewOdds() {
        JsonObject gear = new JsonObject();
        gear.addProperty("best_score", 117);
        gear.addProperty("drop_percent", 13);
        var rules = GearRules.CODEC.parse(JsonOps.INSTANCE, gear).getOrThrow();
        assertEquals(117, rules.bestScore());
        assertEquals(13, rules.dropPercent());
        assertEquals(10, rules.trimPercent());
        assertEquals(25, rules.gemPercent());
        gear.addProperty("trim_percent", 0);
        gear.addProperty("gem_percent", 100);
        rules = GearRules.CODEC.parse(JsonOps.INSTANCE, gear).getOrThrow();
        assertEquals(0, rules.trimPercent());
        assertEquals(100, rules.gemPercent());
        gear.addProperty("gem_percent", 101);
        assertTrue(GearRules.CODEC.parse(JsonOps.INSTANCE, gear).isError());
    }

    @Test
    void oldSettingsKeepTheirShares() {
        JsonObject file = new JsonObject();
        file.addProperty("alone_percent", 0);
        file.addProperty("place_percent", 63);
        OccupationConfig read = OccupationConfig.CODEC.parse(JsonOps.INSTANCE, file).getOrThrow();
        assertEquals(0, read.alonePercent());
        assertEquals(63, read.placePercent());
        assertTrue(read.matchTiers());
        assertEquals(Spawns.DEFAULT, read.spawns());
        file.addProperty("match_tiers", false);
        assertEquals(
                false,
                OccupationConfig.CODEC.parse(JsonOps.INSTANCE, file).getOrThrow().matchTiers());
        file.addProperty("match_tiers", "wrong");
        assertTrue(OccupationConfig.CODEC.parse(JsonOps.INSTANCE, file).isError());
    }
}
