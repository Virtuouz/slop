package io.github.virtuouz.slop.weapons.impl.data;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.core.api.gear.effect.PriceType;
import io.github.virtuouz.slop.core.api.gear.score.EffectShare;
import io.github.virtuouz.slop.core.api.gear.score.Tiers;
import io.github.virtuouz.slop.core.impl.gear.EffectHooks;
import io.github.virtuouz.slop.core.impl.gear.EffectTypes;
import io.github.virtuouz.slop.weapons.api.score.PowerCurve;
import io.github.virtuouz.slop.weapons.api.score.ScoreSettings;
import io.github.virtuouz.slop.weapons.api.score.Scores;
import io.github.virtuouz.slop.weapons.api.score.WeaponBase;
import io.github.virtuouz.slop.weapons.api.score.WeaponStats;
import io.github.virtuouz.slop.weapons.impl.LesserSpells;
import io.github.virtuouz.slop.weapons.impl.Sizes;
import io.github.virtuouz.slop.weapons.impl.WeaponConfig;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.Test;

/**
 * Writes what the wiki has to know and only the code says to {@code wiki/facts/weapons.json}: the
 * settings, and what the score makes of each type and effect. The wiki is built without Java, so
 * the file is committed.
 */
class WikiFactsTest {
    // Tests run in build/run/test.
    private static final Path FILE = Path.of("../../../../../wiki/facts/weapons.json");
    private static final Path DATA =
            Path.of("../../../src/main/resources/data/slop_weapons/slop_weapons");

    @Test
    void wikiFactsAreUpToDate() throws IOException {
        String now =
                new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(facts())
                        + "\n";
        String before = Files.exists(FILE) ? Files.readString(FILE) : "";
        if (!now.equals(before)) {
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, now);
        }
        assertEquals(before, now, "wiki/facts/weapons.json was old. It is new now: commit it");
    }

    private static JsonObject facts() throws IOException {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        // For the prices of effects.
        EffectHooks.register();
        WeaponConfig config = WeaponConfig.DEFAULT;
        PowerCurve curve = read("power_curve", CurveData.CODEC).get("default");
        ScoreSettings settings = new ScoreSettings(curve, config.powerScale(), config.maxShare());
        Map<String, WeaponType> types = read("weapon_type", WeaponType.CODEC);
        Map<String, WeaponSize> sizes = read("size", WeaponSize.CODEC);

        JsonObject damage = new JsonObject();
        JsonObject held = new JsonObject();
        types.forEach((name, type) -> {
            WeaponBase base = new WeaponBase(type.attackSpeed(), 1, type.damageFactor());
            JsonArray tiers = new JsonArray();
            JsonArray factors = new JsonArray();
            for (int tier = 1; tier <= Tiers.COUNT; tier++) {
                tiers.add(
                        range(
                                plain(settings, base, Tiers.score(tier, tier, 0)).damage(),
                                plain(settings, base, Tiers.score(tier, tier, 1)).damage()));
                String size = type.sizes().get(Integer.toString(tier));
                factors.add(
                        round(
                                type.heldSize()
                                        * (size == null
                                                ? Sizes.ofTier(tier)
                                                : sizes.get(size.replaceFirst("^.*:", ""))
                                                        .factor(type.item(), tier))));
            }
            damage.add(name, tiers);
            held.add(name, factors);
        });

        JsonObject strengths = new JsonObject();
        for (Map.Entry<String, JsonObject> effect : files("effect").entrySet()) {
            JsonObject ofTypes = new JsonObject();
            types.forEach((name, type) ->
                    ofTypes.add(name, strengths(settings, effect.getValue(), type)));
            strengths.add(effect.getKey(), ofTypes);
        }

        JsonObject facts = new JsonObject();
        facts.add("config", WeaponConfig.CODEC.encodeStart(JsonOps.INSTANCE, config).getOrThrow());
        // Arcane materials gain and pay only once this is true.
        facts.addProperty("spells", LesserSpells.exist());
        facts.add("damage", damage);
        facts.add("held", held);
        facts.add("effects", strengths);
        return facts;
    }

    private static WeaponStats plain(ScoreSettings settings, WeaponBase base, double score) {
        return Scores.build(settings, score, base, List.of(), List.of());
    }

    /** The weakest and strongest roll at each tier, on a weapon with no other effect. */
    private static JsonArray strengths(ScoreSettings settings, JsonObject effect, WeaponType type) {
        PriceType price =
                EffectTypes.PRICES
                        .codec()
                        .parse(JsonOps.INSTANCE, effect.get("price"))
                        .getOrThrow();
        double maximum =
                effect.has("maximum")
                        ? effect.get("maximum").getAsDouble()
                        : Double.POSITIVE_INFINITY;
        JsonArray share = effect.getAsJsonArray("share");
        WeaponBase base = new WeaponBase(type.attackSpeed(), 1, type.damageFactor());
        JsonArray tiers = new JsonArray();
        for (int tier = 1; tier <= Tiers.COUNT; tier++) {
            double[] ends = new double[2];
            for (int i = 0; i < 2; i++) {
                EffectShare rolled =
                        EffectShare.rolled(share.get(i).getAsDouble(), price.price())
                                .withMaximum(maximum);
                ends[i] =
                        Scores.build(
                                        settings,
                                        Tiers.score(tier, tier, i),
                                        base,
                                        List.of(),
                                        List.of(rolled))
                                .effects()
                                .getFirst()
                                .value();
            }
            tiers.add(range(ends[0], ends[1]));
        }
        return tiers;
    }

    private static JsonArray range(double low, double high) {
        JsonArray range = new JsonArray();
        range.add(round(low));
        range.add(round(high));
        return range;
    }

    private static double round(double value) {
        return Math.round(value * 1000) / 1000.0;
    }

    private static <T> Map<String, T> read(String folder, Codec<T> codec) throws IOException {
        Map<String, T> found = new TreeMap<>();
        files(folder)
                .forEach((name, json) ->
                        found.put(name, codec.parse(JsonOps.INSTANCE, json).getOrThrow()));
        return found;
    }

    private static Map<String, JsonObject> files(String folder) throws IOException {
        Map<String, JsonObject> found = new TreeMap<>();
        try (Stream<Path> files = Files.list(DATA.resolve(folder))) {
            for (Path file : files.toList()) {
                found.put(
                        file.getFileName().toString().replace(".json", ""),
                        JsonParser.parseString(Files.readString(file)).getAsJsonObject());
            }
        }
        return found;
    }
}
