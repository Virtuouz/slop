package io.github.virtuouz.slop.mobaffixes.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.core.api.config.ConfigFile;
import io.github.virtuouz.slop.core.api.gear.score.ScoreRange;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AffixConfigTest {
    private static final int CURRENT = AffixConfig.UPGRADE.version();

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
    void theCombatEngineHasItsOwnGroupHealth() {
        GroupRules rules = new GroupRules(10, 150, 4, 60, 30, 64, 5);
        assertEquals(10, rules.health(false));
        assertEquals(150, rules.health(true));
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
    void theNewZombieBoxReachesOlderFilesButNotOverAnOwnersBox() throws IOException {
        for (double width : new double[] {4.3, 4}) {
            var file =
                    file(
                            "{\"config_version\": 3, \"sizes\": {\"mobs\": {\"minecraft:zombie\":"
                                    + " {\"nether_star\": {\"scale\": 3.4, \"width\": "
                                    + width
                                    + ", \"height\": 7.7}}}}}");
            assertTrue(file.load());
            var box = file.get().sizes().mobs().get("minecraft:zombie").get(Tier.NETHER_STAR);
            assertEquals(width == 4.3 ? 3 : 4, box.width());
            assertEquals(width == 4.3 ? 5 : 7.7, box.height());
        }
    }

    /** Before version 13 a boss dropped everything itself, and a share of the damage counted. */
    @Test
    void anOlderFileSharesTheRewardsWithTheBags() throws IOException {
        for (int version : new int[] {3, 11, 12}) {
            Files.deleteIfExists(dir.resolve("test.json.old"));
            JsonObject rewards = new JsonObject();
            rewards.add("netherite", encode(Reward.BEFORE_BAGS.get(Tier.NETHERITE)));
            rewards.add(
                    "nether_star",
                    JsonParser.parseString("[{\"item\": \"stick\", \"min\": 1, \"max\": 1}]"));
            var file =
                    file(
                            "{\"config_version\": "
                                    + version
                                    + ", \"minibosses\": {\"group\": {\"max_extra_players\": 2,"
                                    + " \"reward_min_damage_percent\": 10.0}}, \"rewards\": "
                                    + rewards
                                    + "}");
            assertTrue(file.load());
            AffixConfig config = file.get();
            assertEquals(CURRENT, config.version());
            assertEquals(2, config.minibosses().group().maxExtraPlayers());
            assertEquals(
                    AffixConfig.DEFAULT.rewards().get(Tier.NETHERITE),
                    config.rewards().get(Tier.NETHERITE));
            assertEquals(1, config.rewards().get(Tier.NETHER_STAR).size(), "the owner's own");
            assertFalse(
                    Files.readString(dir.resolve("test.json"))
                            .contains("reward_min_damage_percent"));
        }
    }

    /** Before version 14 it was off. An owner's own number stays. */
    @Test
    void anOlderFileGetsTheHealthForGroups() throws IOException {
        var file =
                file(
                        """
                        {"config_version": 13, "minibosses": {"group": {
                          "health_percent_per_extra_player": 0.0,
                          "threshold_percent_per_extra_player": 60.0,
                          "combat_health_percent_per_extra_player": 175.0}}}\
                        """);
        assertTrue(file.load());
        GroupRules rules = file.get().minibosses().group();
        assertEquals(GroupRules.DEFAULT.health(false), rules.health(false));
        assertEquals(50, rules.health(false));
        assertEquals(50, rules.thresholdPerExtraPlayer());
        assertEquals(175, rules.health(true));
    }

    /** Since version 15 it counts for swings only. An owner's own number stays. */
    @Test
    void anOlderFileGetsTheHealthAgainstSwings() throws IOException {
        String older =
                """
                {"config_version": 14, "tiers": {"nether_star": {"combat_health_percent": %s}}}\
                """;
        for (double[] change : new double[][] {{25, 55}, {40, 40}}) {
            var file = file(older.formatted(change[0]));
            assertTrue(file.load());
            assertEquals(change[1], file.get().tiers().miniboss(Tier.NETHER_STAR).combatHealth());
        }
    }

    /**
     * Since version 17 the spider bosses are slower and hit harder. An owner's own number stays.
     */
    @Test
    void anOlderFileGetsTheNewBlowsOfTheSpiders() throws IOException {
        Map<String, Double> old =
                Map.of(
                        "slash_windup_seconds", 0.5,
                        "slash_damage", 0.7,
                        "web_pounce_damage", 10.0,
                        "silk_spit_damage", 7.0,
                        "silk_lash_damage", 7.0,
                        "ambush_windup_seconds", 1.0,
                        "ambush_drop_damage", 11.0);
        String older =
                """
                {"config_version": %d, "keywords": {"silk_tyrant": {"values": {"%s": %s}}}}
                """;
        for (int version : new int[] {15, 16}) {
            for (var entry : old.entrySet()) {
                String name = entry.getKey();
                double now = Keywords.SILK_TYRANT.values().get(name);
                assertTrue(now > entry.getValue(), name);
                var untouched = file(older.formatted(version, name, entry.getValue()));
                assertTrue(untouched.load());
                assertEquals(now, untouched.get().value(Keywords.SILK_TYRANT, name), name);

                double own = entry.getValue() + 0.05;
                var changed = file(older.formatted(version, name, own));
                assertTrue(changed.load());
                assertEquals(own, changed.get().value(Keywords.SILK_TYRANT, name), name);
            }
        }
    }

    /** A file of the version before this one gets the limit for farms with the spiders' blows. */
    @Test
    void aVersion16FileGetsTheFarmLimitAndTheNewBlows() throws IOException {
        var file =
                file(
                        """
                        {"config_version": 16, "keywords": {"silk_tyrant": {"values": \
                        {"slash_damage": 0.7, "silk_spit_damage": 5.0}}}}\
                        """);
        assertTrue(file.load());
        AffixConfig config = file.get();
        assertEquals(FarmRules.DEFAULT, config.farmLimit());
        assertEquals(
                Keywords.SILK_TYRANT.values().get("slash_damage"),
                config.value(Keywords.SILK_TYRANT, "slash_damage"));
        assertEquals(5.0, config.value(Keywords.SILK_TYRANT, "silk_spit_damage"));
    }

    /** Since version 16. The new damage of its blows is made for the longer warnings. */
    @Test
    void anOlderFileGetsTheLongerWarningsOfTheGravelord() throws IOException {
        String older =
                """
                {"config_version": 15, "keywords": {"gravelord": {"values": {
                  "cleave_windup_seconds": %s,
                  "enraged_cleave_windup_seconds": 0.4,
                  "unburdened_fall_windup_seconds": 1.0}}}}\
                """;
        for (double[] change : new double[][] {{0.6, 1.1}, {0.7, 0.7}}) {
            var file = file(older.formatted(change[0]));
            assertTrue(file.load());
            var now = file.get();
            assertEquals(change[1], now.value(Keywords.GRAVELORD, "cleave_windup_seconds"));
            assertEquals(0.8, now.value(Keywords.GRAVELORD, "enraged_cleave_windup_seconds"));
            assertEquals(1.25, now.value(Keywords.GRAVELORD, "unburdened_fall_windup_seconds"));
        }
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

    // Netherite and Protection IV on Normal leave 0.36 D (0.2 + D / 125) of a blow of D.
    @Test
    void eachCleaveKeepsItsDamagePerSecondThroughProtectionFour() {
        // The kind of swing, and its ticks from one to the next before and now.
        var kinds =
                Map.of(
                        "cleave", new int[] {49, 64},
                        "enraged_cleave", new int[] {39, 52},
                        "unburdened_cleave", new int[] {44, 56},
                        "unburdened_enraged_cleave", new int[] {34, 46});
        var defaults = AffixConfig.DEFAULT;
        assertEquals(1, defaults.value(Keywords.GRAVELORD, "cleave_damage"));
        kinds.forEach((kind, ticks) -> {
            for (var tier : Map.of("netherite", 30, "nether_star", 50).entrySet()) {
                double old = tier.getValue();
                double now =
                        old
                                * defaults.value(
                                        Keywords.GRAVELORD,
                                        kind + "_" + tier.getKey() + "_multiplier");
                assertEquals(
                        old * (25 + old) / ticks[0],
                        now * (25 + now) / ticks[1],
                        1e-3,
                        kind + " " + tier.getKey());
            }
        });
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
        assertEquals(CURRENT, config.version());
        assertEquals(AffixConfig.DEFAULT.tiers(), config.tiers());
        assertEquals(AffixConfig.DEFAULT.rewards(), config.rewards());

        String upgraded = Files.readString(path);
        assertTrue(upgraded.contains("\"config_version\": " + CURRENT));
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
    void onlyHitboxesTheOwnerNeverChangedGetTheNewWidth() throws IOException {
        var file =
                file(
                        """
                        {"config_version": 3, "rewards": {"gold": []},
                         "sizes": {"mobs": {"minecraft:creeper": {
                           "netherite": {"scale": 2.2, "width": 2.3},
                           "nether_star": {"scale": 3.5, "width": 4.0}}}}}\
                        """);
        assertTrue(file.load());
        var sizes = file.get().sizes().mobs().get("minecraft:creeper");
        assertEquals(3.5, sizes.get(Tier.NETHERITE).width());
        assertEquals(4.0, sizes.get(Tier.NETHER_STAR).width());
        assertEquals(List.of(), file.get().rewards().get(Tier.GOLD));
    }

    @Test
    void onlySizesLeftAtTheirOldDefaultAreChanged() {
        var file =
                JsonParser.parseString(
                                """
                                {"sizes": {"mobs": {"a:mob": {
                                  "netherite": {"scale": 2, "width": 2.0},
                                  "nether_star": {"scale": 3, "width": 2, "height": 5}}}}}\
                                """)
                        .getAsJsonObject();
        var old = new SizeSettings(2, 2, 0);
        var now = new SizeSettings(2.5, 3, 4);
        SizeSettings.resize(
                file,
                List.of(
                        new SizeSettings.Resize("a:mob", Tier.NETHERITE, old, now),
                        new SizeSettings.Resize("a:mob", Tier.NETHER_STAR, old, now),
                        new SizeSettings.Resize("a:other", Tier.NETHERITE, old, now)));
        assertEquals(
                JsonParser.parseString(
                        """
                        {"sizes": {"mobs": {"a:mob": {
                          "netherite": {"scale": 2.5, "width": 3.0, "height": 4.0},
                          "nether_star": {"scale": 3, "width": 2, "height": 5}}}}}\
                        """),
                file);
    }

    @Test
    void aFileThatHasTheWeaponsIsNotGivenThemAgain() throws IOException {
        var file =
                file(
                        """
                        {"config_version": 3, "rewards": {"gold": \
                        [{"item": "minecraft:stick", "min": 1, "max": 1, "chance": 1.0}]}}\
                        """);
        assertTrue(file.load());
        assertEquals(1, file.get().rewards().get(Tier.GOLD).size());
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
                if (reward instanceof Reward.Item found && found.item().getPath().equals(item)) {
                    double each = found.chance() * (found.min() + found.max()) / 2;
                    total += 10_000 * config.tiers().chance(tier) / 100 * each;
                }
            }
        }
        return total;
    }

    /** A version 2 file as written before weapons, with some rewards changed by the owner. */
    private static JsonObject versionTwo() {
        JsonObject json =
                AffixConfig.CODEC
                        .encodeStart(JsonOps.INSTANCE, AffixConfig.DEFAULT)
                        .getOrThrow()
                        .getAsJsonObject()
                        .deepCopy();
        json.addProperty("config_version", 2);
        Reward.BEFORE_BAGS.forEach((tier, rewards) ->
                json.getAsJsonObject("rewards").add(tier.getSerializedName(), encode(rewards)));
        for (var tier : json.getAsJsonObject("rewards").entrySet()) {
            var entries = tier.getValue().getAsJsonArray();
            entries.remove(entries.size() - 1);
        }
        return json;
    }

    @Test
    void oldNamedDefaultsMoveToFilesButAPersonalChanceStays() throws IOException {
        var json = versionTwo();
        json.addProperty("config_version", 17);
        var rewards = json.getAsJsonObject("rewards");
        rewards.add("netherite", encode(List.of(OldDefaults.weapon(Reward.GOOD, 0.4, 0.25))));
        var custom = OldDefaults.weapon(Reward.BEST, 0.4, 0.19);
        rewards.add("nether_star", encode(List.of(custom)));
        var file = file(json.toString());
        assertTrue(file.load());
        assertEquals(
                List.of(Reward.WEAPONS.get(Tier.NETHERITE)),
                file.get().rewards().get(Tier.NETHERITE));
        assertEquals(List.of(custom), file.get().rewards().get(Tier.NETHER_STAR));
    }

    private static JsonElement encode(List<Reward> rewards) {
        return Reward.CODEC.listOf().encodeStart(JsonOps.INSTANCE, rewards).getOrThrow();
    }

    private AffixConfig loadVersionTwo(JsonObject json) throws IOException {
        String old = json.toString();
        var file = file(old);
        assertTrue(file.load());
        assertEquals(old, Files.readString(dir.resolve("test.json.old")));
        String upgraded = Files.readString(dir.resolve("test.json"));
        assertTrue(upgraded.contains("\"config_version\": " + CURRENT));
        AffixConfig config = file.get();
        // Weapons are added once.
        assertTrue(file.load());
        assertEquals(upgraded, Files.readString(dir.resolve("test.json")));
        assertEquals(config, file.get());
        return config;
    }

    @Test
    void anOldFileGetsTheWeaponsAndKeepsTheOwnersChanges() throws IOException {
        JsonObject json = versionTwo();
        json.getAsJsonObject("tiers").getAsJsonObject("gold").addProperty("chance_percent", 30);
        var star = json.getAsJsonObject("rewards").getAsJsonArray("nether_star");
        star.get(0).getAsJsonObject().addProperty("max", 5);
        star.add(JsonParser.parseString("{\"item\": \"mymod:relic\", \"min\": 1, \"max\": 1}"));

        AffixConfig config = loadVersionTwo(json);
        assertEquals(30, config.tiers().chance(Tier.GOLD));
        List<Reward> rewards = config.rewards().get(Tier.NETHER_STAR);
        assertEquals(5, rewards.size());
        assertEquals(5, ((Reward.Item) rewards.get(0)).max());
        assertEquals("mymod:relic", ((Reward.Item) rewards.get(3)).item().toString());
        // A list the owner changed gets the weapon as it was, not the one that shares with the
        // bags.
        assertEquals(Reward.BEFORE_BAGS.get(Tier.NETHER_STAR).getLast(), rewards.get(4));
        for (Tier tier : List.of(Tier.IRON, Tier.DIAMOND, Tier.NETHERITE)) {
            assertEquals(AffixConfig.DEFAULT.rewards().get(tier), config.rewards().get(tier));
        }
    }

    @Test
    void rewardsTakenOutStayOut() throws IOException {
        JsonObject json = versionTwo();
        JsonObject rewards = json.getAsJsonObject("rewards");
        rewards.getAsJsonArray("nether_star").remove(2);
        rewards.add("netherite", new JsonArray());
        rewards.remove("iron");

        AffixConfig config = loadVersionTwo(json);
        assertEquals(3, config.rewards().get(Tier.NETHER_STAR).size());
        assertEquals(List.of(), config.rewards().get(Tier.NETHERITE));
        assertFalse(config.rewards().containsKey(Tier.IRON));
        assertEquals(
                AffixConfig.DEFAULT.rewards().get(Tier.DIAMOND),
                config.rewards().get(Tier.DIAMOND));
    }

    @Test
    void allRewardsTakenOutStayOut() throws IOException {
        JsonObject json = versionTwo();
        json.add("rewards", new JsonObject());
        assertEquals(Map.of(), loadVersionTwo(json).rewards());
    }

    @Test
    void aBrokenOldFileWithRewardsIsNotTouched() throws IOException {
        JsonObject json = versionTwo();
        json.addProperty("specific_keyword_chance", 2);
        for (String old :
                List.of(json.toString(), "{ oops", "{\"config_version\": 2, \"rewards\": 5}")) {
            var file = file(old);
            assertFalse(file.load(), old);
            assertEquals(old, Files.readString(dir.resolve("test.json")));
            assertFalse(Files.exists(dir.resolve("test.json.old")));
        }
    }

    /** Version 10 made the bosses tougher. */
    @Test
    void oldBalanceDefaultsMoveAndTheOwnersValuesStay() throws IOException {
        String old =
                """
                {"config_version": 3,
                 "tiers": {"netherite": {"health": 300}, "nether_star": {"health": 700}},
                 "keywords": {
                   "gravelord": {"values": {"vulnerable_seconds": 6, \
                "vulnerable_after_moves": 8}},
                   "hexmother": {"values": {"curse_heal_per_mark": 0.4}},
                   "silk_tyrant": {"values": {"cocoon_break_percent": 20}}},
                 "rewards": {"nether_star": [{"item": "stick", "min": 1, "max": 1}]}}\
                """;
        var file = file(old);
        assertTrue(file.load());
        assertEquals(old, Files.readString(dir.resolve("test.json.old")));
        AffixConfig config = file.get();
        assertEquals(CURRENT, config.version());
        assertEquals(900, config.tiers().miniboss(Tier.NETHERITE).health());
        assertEquals(700, config.tiers().miniboss(Tier.NETHER_STAR).health());
        assertEquals(8, config.value(Keywords.GRAVELORD, "vulnerable_seconds"));
        assertEquals(8, config.value(Keywords.GRAVELORD, "vulnerable_after_moves"));
        assertEquals(0.1, config.value(Keywords.HEXMOTHER, "curse_heal_per_mark"));
        assertEquals(20, config.value(Keywords.SILK_TYRANT, "cocoon_break_percent"));
        // The weapons of version 3 aren't added a second time.
        assertEquals(1, config.rewards().get(Tier.NETHER_STAR).size());
    }

    /** The steps from 1 to 5 that a weapon was asked for by until version 14. */
    @Test
    void anOlderFileAsksForWeaponsByScore() throws IOException {
        JsonObject json =
                JsonParser.parseString(Files.readString(Path.of("../../../sample-config.json")))
                        .getAsJsonObject();
        json.addProperty("config_version", 14);
        var steps =
                Map.of(
                        "iron",
                        "[1, 2]",
                        "diamond",
                        "[2, 3]",
                        "netherite",
                        "[3, 4]",
                        "nether_star",
                        "[4, 5]");
        steps.forEach((tier, asked) -> {
            JsonArray list = json.getAsJsonObject("rewards").getAsJsonArray(tier);
            JsonObject weapon =
                    list.get(list.size() - 1).getAsJsonObject().getAsJsonObject("weapon");
            weapon.remove("score");
            weapon.add("tiers", JsonParser.parseString(asked));
        });
        // One the owner chose.
        json.getAsJsonObject("rewards")
                .add(
                        "gold",
                        JsonParser.parseString(
                                "[{\"weapon\": {\"tiers\": [5, 5]}, \"chance\": 0.5}]"));
        var file = file(json.toString());
        assertTrue(file.load());
        for (String tier : steps.keySet()) {
            Tier of = Tier.valueOf(tier.toUpperCase(Locale.ROOT));
            assertEquals(AffixConfig.DEFAULT.rewards().get(of), file.get().rewards().get(of));
        }
        var gold = (Reward.Weapon) file.get().rewards().get(Tier.GOLD).getFirst();
        assertEquals(ScoreRange.old(5, 5), gold.weapon().score());
        assertEquals(0.5, gold.chance());
    }

    @Test
    void wrongWeaponEntriesAreRefused() throws IOException {
        for (String entry :
                List.of(
                        "{\"weapon\": {\"score\": [265, 170]}}",
                        "{\"weapon\": {\"score\": [170]}}",
                        "{\"weapon\": {\"score\": [170, 1001]}}",
                        "{\"weapon\": {\"tiers\": [4, 5]}}",
                        "{\"weapon\": {\"score\": [170, 265], \"type\": \"Not An Id\"}}",
                        "{\"weapon\": {\"score\": [170, 265]}, \"item\": \"stick\", \"min\": 1, \"max\": 1}")) {
            var file =
                    file(
                            "{\"config_version\": "
                                    + CURRENT
                                    + ", \"rewards\": {\"iron\": ["
                                    + entry
                                    + "]}}");
            assertFalse(file.load(), entry);
        }
    }

    @Test
    void rewardChanceIsRolled() {
        RandomSource random = RandomSource.create(12);
        var quarter = (Reward.Item) AffixConfig.DEFAULT.rewards().get(Tier.DIAMOND).getFirst();
        int dropped = 0;
        for (int i = 0; i < 10_000; i++) {
            dropped += quarter.roll(random);
        }
        assertEquals(2_500, dropped, 250);
    }
}
