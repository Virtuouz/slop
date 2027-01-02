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
            String blade,
            String handle,
            double damage,
            double speed,
            boolean combatTab,
            boolean twoHanded,
            boolean shield) {
        /** A weapon whose moves say how many hands it takes. */
        public Parts(String blade, String handle, double damage, double speed, boolean combatTab) {
            this(blade, handle, damage, speed, combatTab, false, false);
        }
    }

    static Parts parts(com.google.gson.JsonObject row) {
        return new Parts(
                row.getAsJsonArray("parts").get(0).getAsString(),
                row.getAsJsonArray("parts").get(1).getAsString(),
                row.get("damage").getAsDouble(),
                row.get("speed").getAsDouble(),
                row.has("combat_tab") && row.get("combat_tab").getAsBoolean(),
                row.has("two_handed") && row.get("two_handed").getAsBoolean(),
                row.has("shield") && row.get("shield").getAsBoolean());
    }

    static Parts of(net.minecraft.world.item.ItemStack stack) {
        var id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem());
        return id.getNamespace().equals("slop_weapons") ? ITEMS.get(id.getPath()) : null;
    }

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
                        entries.put(entry.getKey(), parts(row));
                    });
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return Collections.unmodifiableMap(entries);
    }
}
