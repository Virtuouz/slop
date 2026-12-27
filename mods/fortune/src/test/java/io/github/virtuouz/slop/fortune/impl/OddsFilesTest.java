package io.github.virtuouz.slop.fortune.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.function.ToDoubleFunction;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;

/** The files that come with the mod hold the numbers the owner chose. */
class OddsFilesTest {
    private static final String[] TIERS = {
        "leather", "gold", "iron", "diamond", "netherite", "nether_star"
    };
    private static final double[] USUAL = {16, 8, 3, 0.9, 0.09, 0.01};

    private static <T> T read(String name, Codec<T> codec) throws IOException {
        String path = "/data/slop_fortune/slop_fortune/" + name + ".json";
        try (Reader reader =
                new InputStreamReader(
                        OddsFilesTest.class.getResourceAsStream(path), StandardCharsets.UTF_8)) {
            return codec.parse(JsonOps.INSTANCE, JsonParser.parseReader(reader)).getOrThrow();
        }
    }

    @Test
    void theChancesOfMobsAreThoseOfTheTable() throws IOException {
        MobOdds odds = read("mobs", MobOdds.CODEC);
        double[][] table = {
            {60, 12, 4.5, 1.3, 0.2, 0, 0},
            {100, 16, 8, 3, 0.9, 0.09, 0.01},
            {133, 20, 14, 10, 3.6, 0.35, 0.05},
            {165, 18, 20, 23, 8, 0.85, 0.15},
            {210, 12, 22, 38, 16, 1.6, 0.4},
            // Beyond the ends nothing changes any more, and in between the steps are even.
            {40, 12, 4.5, 1.3, 0.2, 0, 0},
            {290, 12, 22, 38, 16, 1.6, 0.4},
            {149, 19, 17, 16.5, 5.8, 0.6, 0.1},
        };
        for (double[] row : table) {
            ToDoubleFunction<String> factors = odds.factors(row[0]);
            for (int i = 0; i < TIERS.length; i++) {
                assertEquals(
                        row[i + 1],
                        USUAL[i] * factors.applyAsDouble(TIERS[i]),
                        1e-9,
                        TIERS[i] + " at " + row[0]);
            }
            assertEquals(1, factors.applyAsDouble("another mod's"));
        }
    }

    @Test
    void theStepsOfFindsAreThoseOfTheIssue() throws IOException {
        FindOdds odds = read("finds", FindOdds.CODEC);
        RandomSource random = RandomSource.create(490);
        int n = 200_000;
        int[] counts = new int[4];
        for (int i = 0; i < n; i++) {
            double off = odds.draw(random);
            assertTrue(off >= -45 && off <= 40);
            counts[off < -10 ? 0 : off <= 10 ? 1 : 2]++;
            counts[3] += off > 25 ? 1 : 0;
        }
        double[] wanted = {48, 39, 13, 4};
        for (int i = 0; i < 4; i++) {
            assertEquals(wanted[i], 100.0 * counts[i] / n, 0.5);
        }
    }

    @Test
    void aMistakeIsSaid() {
        for (String json :
                new String[] {
                    "{\"finds\": [{\"from\": 5, \"to\": 1, \"chance\": 1}]}",
                    "{\"finds\": [{\"from\": 1, \"to\": 5, \"chance\": -1}]}"
                }) {
            assertTrue(
                    FindOdds.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).isError());
        }
        for (String json :
                new String[] {
                    "{\"spawns\": [\"natral\"], \"usual_score\": 100, \"scores\": {}}",
                    "{\"spawns\": [], \"usual_score\": 100, \"scores\": {\"many\": {}}}"
                }) {
            assertTrue(
                    MobOdds.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).isError());
        }
    }
}
