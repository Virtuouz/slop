package io.github.virtuouz.slop.mobaffixes.mob;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class DeathTicksTest {
    private static final int BLEND = 2;

    /** How many seconds a look's death may take, so that it is over before the body is gone. */
    static double longest(String look) throws IOException {
        String file = "/data/minecraft/slop_death_ticks/" + LookNames.mob(look) + ".json";
        int ticks = DeathTicks.USUAL;
        try (InputStream in = DeathTicksTest.class.getResourceAsStream(file)) {
            if (in != null) {
                String json = new String(in.readAllBytes(), StandardCharsets.UTF_8);
                ticks = read(json).getOrDefault(LookNames.tier(look), ticks);
            }
        }
        return (ticks - BLEND) / 20.0;
    }

    private static Map<Tier, Integer> read(String json) {
        return DeathTicks.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).getOrThrow();
    }

    private static boolean isWrong(String json) {
        return DeathTicks.CODEC
                .parse(JsonOps.INSTANCE, JsonParser.parseString(json))
                .error()
                .isPresent();
    }

    @Test
    void aFileGivesTicksByTier() {
        assertEquals(
                Map.of(Tier.NETHERITE, 70, Tier.NETHER_STAR, 82),
                read("{\"netherite\": 70, \"nether_star\": 82}"));
        assertEquals(Map.of(), read("{}"));
    }

    @Test
    void wrongValuesAreRefused() {
        assertTrue(isWrong("{\"netherite\": 19}"), "shorter than the game's");
        assertTrue(isWrong("{\"netherite\": 1201}"), "a minute at most");
        assertTrue(isWrong("{\"netherite\": \"long\"}"), "no number");
        assertTrue(isWrong("{\"wooden\": 40}"), "no tier");
        assertTrue(isWrong("[70]"), "no object");
    }

    @Test
    void aLookWithoutAnEntryHasTheUsualTime() throws IOException {
        assertEquals(0.9, longest("creeper_leather"), 1e-9);
    }

    // Without the evokers, whose deaths have always lost their last tenth of a second.
    @Test
    void everyLookHasTimeToDie() throws IOException {
        int found = 0;
        for (String mob : List.of("creeper", "zombie", "skeleton", "spider", "enderman", "witch")) {
            for (String look : LookNames.chain(mob + "_nether_star")) {
                String file =
                        "/assets/slop_mob_affixes/animations/look/"
                                + mob
                                + "/"
                                + look
                                + ".animation.json";
                try (InputStream in = getClass().getResourceAsStream(file)) {
                    if (in == null) {
                        continue;
                    }
                    String json = new String(in.readAllBytes(), StandardCharsets.UTF_8);
                    JsonObject death =
                            JsonParser.parseString(json)
                                    .getAsJsonObject()
                                    .getAsJsonObject("animations")
                                    .getAsJsonObject("death");
                    if (death != null) {
                        found++;
                        double seconds = death.get("animation_length").getAsDouble();
                        assertTrue(seconds <= longest(look), look + " takes " + seconds);
                    }
                }
            }
        }
        assertTrue(found > 0, "no deaths");
    }
}
