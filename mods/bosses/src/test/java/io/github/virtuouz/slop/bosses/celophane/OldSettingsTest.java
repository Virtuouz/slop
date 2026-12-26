package io.github.virtuouz.slop.bosses.celophane;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.virtuouz.slop.bosses.config.DoomSettings;
import io.github.virtuouz.slop.bosses.config.LightningSettings;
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
    private static JsonObject lightning(double pause, int volley, int phase, double volleyPause) {
        return OldSettings.changed(
                Optional.empty(),
                Optional.of(
                        new LightningSettings(
                                0.8, 2.5, 9, pause, volley, phase, volleyPause, 0.6, 1)));
    }

    private static void is(String expected, JsonObject changed) {
        assertEquals(JsonParser.parseString(expected), changed);
    }

    @Test
    void whatNobodyChangedSaysNothing() {
        assertEquals(new JsonObject(), OldSettings.changed(Optional.empty(), Optional.empty()));
        assertEquals(
                new JsonObject(),
                OldSettings.changed(
                        Optional.of(DoomSettings.DEFAULT), Optional.of(LightningSettings.DEFAULT)));
    }

    @Test
    void whatWasChangedOfDoomIsWhereItBelongsNow() {
        is(
                """
                {"attacks": {
                  "doom": {"cooldown_seconds": 30.0, "settings": {"hits_per_hand": 8}},
                  "face_beam": {"cooldown_seconds": 20.0, "first_after_seconds": 20.0}}}
                """,
                OldSettings.changed(
                        Optional.of(new DoomSettings(8, 2.0 / 3, 3, 30, 30, 24, 20)),
                        Optional.empty()));
    }

    @Test
    void thePauseIsThatOfThePhasesWithSingleStrikes() {
        is(
                "{\"first_pause_seconds\": 2.0, \"phases\": {\"1\": {\"pause_seconds\": 2.0}}}",
                lightning(2, 3, 1, 6));
        is(
                """
                {"attacks": {"lightning": {"off": true}},
                 "first_pause_seconds": 0.0, "phases": {"1": {"pause_seconds": 0.0}}}
                """,
                lightning(0, 3, 1, 6));
    }

    @Test
    void rowsBeginInThePhaseTheOwnerChose() {
        is(
                """
                {"phases": {"1": {"pause_seconds": 6.0,
                  "attacks": {"lightning": {"settings": {"strikes": 3}}}}}}
                """,
                lightning(4, 3, 0, 6));
        is(
                """
                {"phases": {
                  "2": {"pause_seconds": 4.0,
                   "attacks": {"lightning": {"settings": {"strikes": 1}}}},
                  "3": {"pause_seconds": 6.0,
                   "attacks": {"lightning": {"settings": {"strikes": 3}}}}}}
                """,
                lightning(4, 3, 2, 6));
        // A row of one is none.
        is(
                """
                {"phases": {"2": {"pause_seconds": 4.0,
                  "attacks": {"lightning": {"settings": {"strikes": 1}}}}}}
                """,
                lightning(4, 1, 1, 6));
    }

    /**
     * Every number the config had is one of her file. This compares names only, as her fight may
     * change while the old defaults stay.
     */
    @Test
    void eachHasItsPlaceInHerFile() throws IOException {
        JsonObject file;
        try (InputStream in =
                OldSettingsTest.class.getResourceAsStream(
                        "/data/slop_bosses/boss_fight/celophane.json")) {
            assertNotNull(in);
            file =
                    JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8))
                            .getAsJsonObject();
        }
        Map<String, JsonElement> there = new TreeMap<>();
        leaves(file, "", there);
        Map<String, JsonElement> old = new TreeMap<>();
        leaves(OldSettings.all(DoomSettings.DEFAULT, LightningSettings.DEFAULT), "", old);
        // Only named when an attack is switched off.
        old.keySet().removeIf(path -> path.endsWith(".off"));
        // The first phase has single strikes, as the attack itself says.
        old.remove("phases.1.attacks.lightning.settings.strikes");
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
