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
import io.github.virtuouz.slop.core.impl.gear.EffectHooks;
import io.github.virtuouz.slop.core.impl.gear.EffectTypes;
import io.github.virtuouz.slop.weapons.api.score.EnchantmentPower;
import io.github.virtuouz.slop.weapons.api.score.PowerCurve;
import io.github.virtuouz.slop.weapons.api.score.ScoreSettings;
import io.github.virtuouz.slop.weapons.api.score.Scores;
import io.github.virtuouz.slop.weapons.api.score.WeaponBase;
import io.github.virtuouz.slop.weapons.api.score.WeaponStats;
import io.github.virtuouz.slop.weapons.impl.BowWeapon;
import io.github.virtuouz.slop.weapons.impl.LesserSpells;
import io.github.virtuouz.slop.weapons.impl.WeaponConfig;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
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
        // Command-only trial gear has no crafted or loot rolls to publish.
        var trial = types.remove("great_hammer");
        assertEquals(0, trial.weight());
        assertEquals(4.70588235, trial.heldSize());
        // The wiki lists casting gear alongside the weapons that supply its rolls.
        Path casting =
                Path.of(
                        "../../../../magic/src/main/resources/data/slop_magic/slop_weapons/weapon_type");
        files(casting)
                .forEach((name, json) ->
                        types.put(
                                name, WeaponType.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow()));
        Map<String, WeaponSize> sizes = read("size", WeaponSize.CODEC);

        Map<String, Material> materials = read("material", Material.CODEC);

        // Of a crafted weapon that is all of one material, before what the material gives and
        // takes.
        JsonObject damage = new JsonObject();
        JsonObject held = new JsonObject();
        types.forEach((name, type) -> {
            WeaponBase base = new WeaponBase(type.attackSpeed(), 1, type.damageFactor());
            JsonObject ofMaterials = new JsonObject();
            materials.forEach((material, data) ->
                    ofMaterials.addProperty(
                            material,
                            round(plain(settings, base, place(curve, data.level())).damage())));
            damage.add(name, ofMaterials);
            held.addProperty(name, held(sizes, type, type.size()));
        });
        JsonObject heldNamed = new JsonObject();
        read("named", Named.CODEC)
                .forEach((name, named) -> {
                    WeaponType type = types.get(named.type().getPath());
                    heldNamed.addProperty(name, held(sizes, type, named.size().or(type::size)));
                });

        JsonObject strengths = new JsonObject();
        for (Map.Entry<String, JsonObject> effect : files("effect").entrySet()) {
            // What comes with a shape for free never rolls, so it has no strengths.
            if (!effect.getValue().has("price")) continue;
            JsonObject ofTypes = new JsonObject();
            types.forEach((name, type) ->
                    ofTypes.add(
                            name,
                            strengths(
                                    settings,
                                    effect.getValue(),
                                    type,
                                    place(curve, materials.get("netherite").level()))));
            strengths.add(effect.getKey(), ofTypes);
        }

        JsonObject facts = new JsonObject();
        facts.add("config", WeaponConfig.CODEC.encodeStart(JsonOps.INSTANCE, config).getOrThrow());
        // Arcane materials gain and pay only once this is true.
        facts.addProperty("spells", LesserSpells.exist());
        JsonObject draws = new JsonObject();
        types.forEach((name, type) -> {
            if (!type.ranged()) return;
            JsonObject draw = new JsonObject();
            draw.addProperty("full", BowWeapon.drawTicks(type.attackSpeed(), false, 1));
            draw.addProperty("bone", BowWeapon.drawTicks(type.attackSpeed(), true, 1));
            draw.addProperty("bonus", BowWeapon.BONUS);
            draw.addProperty("margin", BowWeapon.MARGIN);
            draw.addProperty("stagger", BowWeapon.STAGGER);
            draws.add(name, draw);
        });
        facts.add("draws", draws);
        facts.add("damage", damage);
        facts.add("held", held);
        facts.add("held_named", heldNamed);
        facts.add("effects", strengths);
        return facts;
    }

    /** Where a crafted weapon of this level is on the power curve. */
    private static double place(PowerCurve curve, double level) {
        return curve.score(level * EnchantmentPower.SWORD_SPEED);
    }

    private static double held(
            Map<String, WeaponSize> sizes, WeaponType type, Optional<String> size) {
        return round(
                type.heldSize()
                        * size.map(id -> sizes.get(id.replaceFirst("^.*:", "")))
                                .map(found -> found.factor(type.item()))
                                .orElse(1.0));
    }

    private static WeaponStats plain(ScoreSettings settings, WeaponBase base, double score) {
        return Scores.build(settings, score, base, List.of(), List.of());
    }

    /** The weakest and strongest roll on a crafted weapon of netherite with no other effect. */
    private static JsonArray strengths(
            ScoreSettings settings, JsonObject effect, WeaponType type, double place) {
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
        double[] ends = new double[2];
        for (int i = 0; i < 2; i++) {
            EffectShare rolled =
                    EffectShare.rolled(share.get(i).getAsDouble(), price.price())
                            .withMaximum(maximum);
            ends[i] =
                    Scores.build(settings, place, base, List.of(), List.of(rolled))
                            .effects()
                            .getFirst()
                            .value();
        }
        return range(ends[0], ends[1]);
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
        return files(DATA.resolve(folder));
    }

    private static Map<String, JsonObject> files(Path folder) throws IOException {
        Map<String, JsonObject> found = new TreeMap<>();
        try (Stream<Path> files = Files.list(folder)) {
            for (Path file : files.toList()) {
                found.put(
                        file.getFileName().toString().replace(".json", ""),
                        JsonParser.parseString(Files.readString(file)).getAsJsonObject());
            }
        }
        return found;
    }
}
