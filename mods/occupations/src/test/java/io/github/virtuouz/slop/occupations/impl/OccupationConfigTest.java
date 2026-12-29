package io.github.virtuouz.slop.occupations.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.Test;

class OccupationConfigTest {
    @Test
    void oldSettingsKeepTheirShares() {
        JsonObject file = new JsonObject();
        file.addProperty("alone_percent", 0);
        file.addProperty("place_percent", 63);
        OccupationConfig read = OccupationConfig.CODEC.parse(JsonOps.INSTANCE, file).getOrThrow();
        assertEquals(0, read.alonePercent());
        assertEquals(63, read.placePercent());
        assertEquals(1.4, read.wildMinimumPercent());
        file.addProperty("wild_minimum_percent", 0);
        assertEquals(
                0,
                OccupationConfig.CODEC
                        .parse(JsonOps.INSTANCE, file)
                        .getOrThrow()
                        .wildMinimumPercent());
        file.addProperty("wild_minimum_percent", 101);
        assertTrue(OccupationConfig.CODEC.parse(JsonOps.INSTANCE, file).isError());
    }
}
