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
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AffixConfigTest {
    @TempDir Path dir;

    private ConfigFile<AffixConfig> file(String json) throws IOException {
        Path path = dir.resolve("test.json");
        Files.writeString(path, json);
        return open(path);
    }

    private static ConfigFile<AffixConfig> open(Path path) {
        return new ConfigFile<>(
                "test", path, AffixConfig.CODEC, AffixConfig.DEFAULT, AffixConfig.UPGRADE);
    }

    private static String resource(String name) throws IOException {
        try (var stream = AffixConfigTest.class.getResourceAsStream("/" + name)) {
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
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
                        {"config_version": 2,
                         "tiers": {"gold": {"chance_percent": 5}},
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
        for (String setting :
                List.of(
                        "\"tiers\": {\"gold\": {\"chance_percent\": 99}}",
                        "\"tiers\": {\"netherite\": {\"health\": 5000}}",
                        "\"keywords\": {\"swift\": {\"values\": {\"speed_bonus\": -1}}}",
                        "\"specific_keyword_chance\": 2")) {
            String json = "{\"config_version\": 2, " + setting + "}";
            var file = file(json);
            assertFalse(file.load(), json);
            assertEquals(AffixConfig.DEFAULT, file.get());
        }
    }

    @Test
    void whomAMoveIsAimedAtIsAWord() throws IOException {
        var file =
                file(
                        """
                        {"config_version": 2, "keywords": {"gravelord": {"values": \
                        {"chain_drag_picks": "other"}}}}\
                        """);
        assertTrue(file.load());
        assertEquals(
                Pick.OTHER.ordinal(), file.get().value(Keywords.GRAVELORD, "chain_drag_picks"));
        assertTrue(Files.readString(dir.resolve("test.json")).contains("\"other\""));
        for (String wrong : List.of("\"nearest\"", "2", "\"OTHER\"")) {
            String json =
                    "{\"config_version\": 2, \"keywords\": {\"gravelord\": {\"values\":"
                            + " {\"chain_drag_picks\": "
                            + wrong
                            + "}}}}";
            var refused = file(json);
            assertFalse(refused.load(), json);
            var error =
                    AffixConfig.CODEC
                            .parse(JsonOps.INSTANCE, JsonParser.parseString(json))
                            .error()
                            .orElseThrow()
                            .message();
            assertTrue(error.contains("chain_drag_picks must be one of main, farthest"), error);
        }
    }

    /** Loads an older file twice, and checks that it was upgraded and kept once. */
    private AffixConfig upgrade(String old) throws IOException {
        var file = file(old);
        Path path = dir.resolve("test.json");
        assertTrue(file.load());
        assertEquals(old, Files.readString(dir.resolve("test.json.old")));
        AffixConfig config = file.get();
        assertEquals(2, config.version());
        assertEquals(AffixConfig.DEFAULT.tiers(), config.tiers());
        assertEquals(AffixConfig.DEFAULT.rewards(), config.rewards());

        String upgraded = Files.readString(path);
        assertTrue(upgraded.contains("\"config_version\": 2"));
        assertTrue(file.load());
        assertTrue(open(path).load());
        assertEquals(config, file.get());
        assertEquals(upgraded, Files.readString(path));
        try (var files = Files.list(dir)) {
            assertEquals(2, files.count(), "only the file and one copy");
        }
        return config;
    }

    @Test
    void fileFromVersion010IsUpgraded() throws IOException {
        AffixConfig config = upgrade(resource("config-0.1.0.json"));
        assertEquals(AffixConfig.DEFAULT.cosmetics(), config.cosmetics());
    }

    @Test
    void fileFromBeforeTheLadderIsUpgraded() throws IOException {
        upgrade(resource("config-before-ladder.json"));
    }

    @Test
    void upgradeKeepsTheUsersOtherChanges() throws IOException {
        var json = JsonParser.parseString(resource("config-before-ladder.json")).getAsJsonObject();
        json.addProperty("enabled", false);
        json.addProperty("max_blast_damage", 40);
        json.addProperty("my_note", "keep me");
        json.getAsJsonObject("cosmetics").addProperty("particles", false);
        json.getAsJsonObject("unlocks").addProperty("world_start", "gold");
        json.getAsJsonObject("keywords").getAsJsonObject("swift").addProperty("weight", 3);
        json.getAsJsonObject("tiers").getAsJsonObject("gold").addProperty("chance_percent", 30);
        json.add("rewards", JsonParser.parseString("{}"));

        AffixConfig config = upgrade(json.toString());
        assertFalse(config.enabled());
        assertEquals(40, config.maxBlastDamage());
        assertFalse(config.cosmetics().particles());
        assertTrue(config.cosmetics().formNames());
        assertEquals(Tier.GOLD, config.unlocks().start());
        assertEquals(3, config.keyword(Keywords.SWIFT).weight());
        assertTrue(Files.readString(dir.resolve("test.json")).contains("keep me"));
    }

    @Test
    void anEarlierCopyIsNeverReplaced() throws IOException {
        Files.writeString(dir.resolve("test.json.old"), "mine");
        String old = "{\"enabled\": false}";
        assertTrue(file(old).load());
        assertEquals("mine", Files.readString(dir.resolve("test.json.old")));
        assertEquals(old, Files.readString(dir.resolve("test.json.old.2")));
    }

    /** A mistake outside the reset settings leaves the file alone until it is fixed. */
    @Test
    void brokenOldFileIsNotTouched() throws IOException {
        String old = "{\"tiers\": {}, \"specific_keyword_chance\": 2}";
        var file = file(old);
        assertFalse(file.load());
        assertEquals(old, Files.readString(dir.resolve("test.json")));
        assertFalse(Files.exists(dir.resolve("test.json.old")));
    }

    /** Without a copy of the old file, it must not be written over. */
    @Test
    void fileThatCannotBeKeptIsNotTouched() throws IOException {
        Files.createDirectory(dir.resolve("test.json.old"));
        String old = "{\"enabled\": false}";
        var file = file(old);
        assertTrue(file.load());
        assertFalse(file.get().enabled());
        assertEquals(old, Files.readString(dir.resolve("test.json")));
        // Saving, as a settings screen would, still keeps a copy first.
        assertTrue(file.save(file.get()));
        assertEquals(old, Files.readString(dir.resolve("test.json.bak")));
    }

    /**
     * Higher tiers are more common than they were, so each has to give less. Compares what 10,000
     * random mobs give on average, with every tier unlocked.
     */
    @Test
    void rewardsStayWithinTwiceWhatTheyWere() throws IOException {
        AffixConfig old =
                AffixConfig.CODEC
                        .parse(
                                JsonOps.INSTANCE,
                                JsonParser.parseString(resource("config-before-ladder.json")))
                        .getOrThrow();
        double before = 0;
        double after = 0;
        for (String item : List.of("iron_ingot", "diamond", "netherite_scrap", "netherite_ingot")) {
            double was = average(old, item);
            double is = average(AffixConfig.DEFAULT, item);
            assertTrue(is <= 2 * was + 1e-9, item + ": " + was + " before, " + is + " now");
            before += was;
            after += is;
        }
        assertTrue(after <= 2 * before, before + " before, " + after + " now");
    }

    private static double average(AffixConfig config, String item) {
        double total = 0;
        for (Tier tier : Tier.values()) {
            for (Reward reward : config.rewards().getOrDefault(tier, List.of())) {
                if (reward.item().getPath().equals(item)) {
                    double each = reward.chance() * (reward.min() + reward.max()) / 2;
                    total += 10_000 * config.tiers().chance(tier) / 100 * each;
                }
            }
        }
        return total;
    }

    @Test
    void rewardChanceIsRolled() {
        RandomSource random = RandomSource.create(12);
        Reward quarter = AffixConfig.DEFAULT.rewards().get(Tier.DIAMOND).getFirst();
        int dropped = 0;
        for (int i = 0; i < 10_000; i++) {
            dropped += quarter.roll(random);
        }
        assertEquals(2_500, dropped, 250);
    }
}
