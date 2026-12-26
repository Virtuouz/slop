package io.github.virtuouz.slop.bosses.morwenna;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;

/** What owners set in {@code config/slop_bosses.json} before her numbers had a file. */
class OldSettingsTest {
    private static JsonObject changed(String morwenna) {
        MorwennaConfig read =
                MorwennaConfig.CODEC
                        .parse(JsonOps.INSTANCE, JsonParser.parseString(morwenna))
                        .getOrThrow();
        return OldSettings.changed(Optional.of(read));
    }

    @Test
    void whatNobodyChangedSaysNothing() {
        assertEquals(new JsonObject(), OldSettings.changed(Optional.empty()));
        assertEquals(new JsonObject(), changed("{}"));
        assertEquals(new JsonObject(), changed("{\"dance\": {\"range\": 24, \"seconds\": 10}}"));
    }

    @Test
    void whatWasChangedIsWhereItBelongsNow() {
        assertEquals(
                JsonParser.parseString(
                        """
                        {"first_pause_seconds": 5.0,
                         "phases": {"1": {"pause_seconds": 9.0}},
                         "attacks": {
                          "dance": {"range": [0, 30.0],
                           "settings": {"seconds": 6.0, "pillar": {"damage": 4.0, "width": 3.0},
                            "rings": {"damage": 4.0}}},
                          "answer": {"cooldown_seconds": 7.0,
                           "settings": {"rings": {"damage": 4.0}}},
                          "teleport": {"cooldown_seconds": 20.0, "settings": {"decoys": 1}}},
                         "boss": {"close_range": 5.0, "nuns": {"ember_damage": 3.0}}}
                        """),
                changed(
                        """
                        {"dance": {"first_seconds": 5, "pause_seconds": 9, "range": 30,
                          "seconds": 6, "ring_pillars": 12, "pillar": {"damage": 4, "width": 3}},
                         "teleport": {"pause_seconds": 20, "decoys": 1, "close_range": 5,
                          "answer_radius": 3, "answer_pause_seconds": 7},
                         "nuns": {"ember_damage": 3}}
                        """));
    }

    /**
     * Every number the config had is one of her file, but for the three of the closed rings that
     * are no more. This compares names only, as her fight may change while the old defaults stay.
     */
    @Test
    void eachHasItsPlaceInHerFile() throws IOException {
        JsonObject file;
        try (InputStream in =
                OldSettingsTest.class.getResourceAsStream(
                        "/data/slop_bosses/boss_fight/morwenna.json")) {
            assertNotNull(in);
            file =
                    JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8))
                            .getAsJsonObject();
        }
        Map<String, JsonElement> there = new TreeMap<>();
        leaves(file, "", there);
        Map<String, JsonElement> old = new TreeMap<>();
        leaves(OldSettings.all(MorwennaConfig.DEFAULT), "", old);
        // 19 of the dance, 3 of them for both kinds of rings too, 15 of the teleport and 12 of the
        // nuns.
        assertEquals(52, old.size());
        old.keySet().forEach(path -> assertNotNull(there.get(path), path));
    }

    private static void leaves(JsonObject json, String path, Map<String, JsonElement> into) {
        json.entrySet()
                .forEach(entry -> {
                    if (entry.getValue().isJsonObject()) {
                        leaves(
                                entry.getValue().getAsJsonObject(),
                                path + entry.getKey() + ".",
                                into);
                    } else {
                        into.put(path + entry.getKey(), entry.getValue());
                    }
                });
    }
}
