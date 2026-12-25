package io.github.virtuouz.slop.armor.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.core.api.gear.effect.PriceType;
import io.github.virtuouz.slop.core.impl.gear.EffectHooks;
import io.github.virtuouz.slop.core.impl.gear.EffectTypes;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.Test;

/**
 * Writes what the wiki has to know and only the code says to {@code wiki/facts/armor.json}: the
 * settings, and how strong each effect rolls. The wiki is built without Java, so the file is
 * committed.
 */
class WikiFactsTest {
    // Tests run in build/run/test.
    private static final Path FILE = Path.of("../../../../../wiki/facts/armor.json");
    private static final Path EFFECTS =
            Path.of("../../../src/main/resources/data/slop_armor/slop_armor/effect");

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
        assertEquals(before, now, "wiki/facts/armor.json was old. It is new now: commit it");
    }

    private static JsonObject facts() throws IOException {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        // For the prices of effects.
        EffectHooks.register();
        JsonObject effects = new JsonObject();
        try (Stream<Path> files = Files.list(EFFECTS)) {
            List<Path> sorted = files.sorted().toList();
            for (Path file : sorted) {
                effects.add(
                        file.getFileName().toString().replace(".json", ""),
                        strengths(
                                JsonParser.parseString(Files.readString(file)).getAsJsonObject()));
            }
        }
        JsonObject facts = new JsonObject();
        facts.add(
                "config",
                ArmorConfig.CODEC.encodeStart(JsonOps.INSTANCE, ArmorConfig.DEFAULT).getOrThrow());
        facts.add("effects", effects);
        return facts;
    }

    /** The weakest and strongest roll. */
    private static JsonArray strengths(JsonObject effect) {
        PriceType price =
                EffectTypes.PRICES
                        .codec()
                        .parse(JsonOps.INSTANCE, effect.get("price"))
                        .getOrThrow();
        double maximum =
                effect.has("maximum")
                        ? effect.get("maximum").getAsDouble()
                        : Double.POSITIVE_INFINITY;
        JsonArray range = new JsonArray();
        effect.getAsJsonArray("share")
                .forEach(share -> {
                    double strength =
                            Armor.strength(
                                    share.getAsDouble(),
                                    price.price(),
                                    maximum,
                                    ArmorConfig.DEFAULT);
                    range.add(Math.round(strength * 1000) / 1000.0);
                });
        return range;
    }
}
