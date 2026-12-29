package io.github.virtuouz.slop.biomes.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.Test;

class LocationTest {
    @Test
    void sharesOnlyChangeNamedSourcesOfOrdinaryLand() {
        var json =
                JsonParser.parseString(
                        """
                        {"a:land":{"instead_of":{"a:wood":true,"a:moor":true},"share":0.3,"shares":{"a:wood":0.1}}}
                        """);
        Location location = Location.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
        assertEquals(json, JsonParser.parseString(location.text()));
        assertEquals("30.0 %, 10.0 % of a:wood", location.dimensions().get("a:land").amounts());
        var spot = json.getAsJsonObject().getAsJsonObject("a:land");
        spot.getAsJsonObject("instead_of").addProperty("a:wood", false);
        assertTrue(Location.CODEC.parse(JsonOps.INSTANCE, json).error().isPresent());
        spot.getAsJsonObject("instead_of").addProperty("a:wood", true);
        spot.remove("share");
        spot.addProperty("every", 3000);
        assertTrue(Location.CODEC.parse(JsonOps.INSTANCE, json).error().isPresent());
    }
}
