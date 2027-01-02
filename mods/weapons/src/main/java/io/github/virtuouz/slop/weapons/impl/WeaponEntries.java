package io.github.virtuouz.slop.weapons.impl;

import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;

public final class WeaponEntries {
    public record Parts(
            String blade, String handle, double damage, double speed, boolean combatTab) {}

    public static final Map<String, Parts> ITEMS = load();

    private WeaponEntries() {}

    private static Map<String, Parts> load() {
        var entries = new TreeMap<String, Parts>();
        try (var stream = WeaponEntries.class.getResourceAsStream("/slop_weapon_items.json")) {
            if (stream == null) throw new IllegalStateException("Missing slop_weapon_items.json");
            JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8))
                    .getAsJsonObject()
                    .entrySet()
                    .forEach(entry -> {
                        var row = entry.getValue().getAsJsonObject();
                        entries.put(
                                entry.getKey(),
                                new Parts(
                                        row.getAsJsonArray("parts").get(0).getAsString(),
                                        row.getAsJsonArray("parts").get(1).getAsString(),
                                        row.get("damage").getAsDouble(),
                                        row.get("speed").getAsDouble(),
                                        row.has("combat_tab")
                                                && row.get("combat_tab").getAsBoolean()));
                    });
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return Collections.unmodifiableMap(entries);
    }
}
