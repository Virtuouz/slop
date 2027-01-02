package io.github.virtuouz.slop.weapons.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class WeaponEntriesTest {
    @Test
    void combatTabRequiresExplicitOptIn() throws Exception {
        for (var item : WeaponEntries.ITEMS.entrySet()) {
            String file = "/weapon_entries/" + item.getKey() + ".json";
            try (var in = getClass().getResourceAsStream(file)) {
                var row =
                        JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8))
                                .getAsJsonObject();
                assertEquals(
                        row.has("combat_tab") && row.get("combat_tab").getAsBoolean(),
                        item.getValue().combatTab(),
                        file);
            }
        }
    }
}
