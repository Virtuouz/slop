package io.github.virtuouz.slop.mobaffixes.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.core.api.config.ConfigFile;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AffixConfigTest {
    @TempDir Path dir;

    private ConfigFile<AffixConfig> file(String json) throws IOException {
        Path path = dir.resolve("test.json");
        Files.writeString(path, json);
        return new ConfigFile<>("test", path, AffixConfig.CODEC, AffixConfig.DEFAULT);
    }

    @Test
    void defaultsSurviveSaving() {
        var json =
                AffixConfig.CODEC.encodeStart(JsonOps.INSTANCE, AffixConfig.DEFAULT).getOrThrow();
        var text = JsonParser.parseString(json.toString());
        assertEquals(
                AffixConfig.DEFAULT, AffixConfig.CODEC.parse(JsonOps.INSTANCE, text).getOrThrow());
    }

    /** After changing a default, copy the new file from build/run/gameTest/config. */
    @Test
    void sampleConfigShowsTheDefaults() throws IOException {
        // Tests run in build/run/test.
        var sample =
                JsonParser.parseString(Files.readString(Path.of("../../../sample-config.json")));
        assertEquals(
                JsonParser.parseString(
                        AffixConfig.CODEC
                                .encodeStart(JsonOps.INSTANCE, AffixConfig.DEFAULT)
                                .getOrThrow()
                                .toString()),
                sample);
    }

    @Test
    void partialFileKeepsItsValuesAndGetsTheRest() throws IOException {
        var file =
                file(
                        """
                        {"tiers": {"gold": {"chance_percent": 5}},
                         "keywords": {"swift": {"values": {"speed_bonus": 0.5}}}}\
                        """);
        assertTrue(file.load());
        AffixConfig config = file.get();
        assertEquals(5, config.tiers().chance(Tier.GOLD));
        assertEquals(1.35, config.tiers().gold().health());
        assertEquals(0.5, config.value(Keywords.SWIFT, "speed_bonus"));
        assertEquals(8, config.value(Keywords.ARMORED, "armor"));
        assertTrue(Files.readString(dir.resolve("test.json")).contains("walking_cataclysm"));
    }

    @Test
    void wrongValuesAreRefused() throws IOException {
        for (String json :
                List.of(
                        "{\"tiers\": {\"gold\": {\"chance_percent\": 99}}}",
                        "{\"tiers\": {\"netherite\": {\"health\": 5000}}}",
                        "{\"keywords\": {\"swift\": {\"values\": {\"speed_bonus\": -1}}}}",
                        "{\"specific_keyword_chance\": 2}")) {
            var file = file(json);
            assertFalse(file.load(), json);
            assertEquals(AffixConfig.DEFAULT, file.get());
        }
    }
}
