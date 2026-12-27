package io.github.virtuouz.slop.bosses.celophane;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** The Wound beside her has to be where her arm goes in. */
class FistsTest {
    @Test
    void theCracksAreWhereHerModelHasThem() throws IOException {
        try (Reader in =
                new InputStreamReader(
                        FistsTest.class.getResourceAsStream(
                                "/assets/slop_bosses/geo/entity/celophane.geo.json"),
                        StandardCharsets.UTF_8)) {
            JsonArray bones =
                    JsonParser.parseReader(in)
                            .getAsJsonObject()
                            .getAsJsonArray("minecraft:geometry")
                            .get(0)
                            .getAsJsonObject()
                            .getAsJsonArray("bones");
            check(bones, "crack_left", FistsAttack.LEFT_CRACK);
            check(bones, "crack_right", FistsAttack.RIGHT_CRACK);
        }
    }

    private static void check(JsonArray bones, String name, Vec3 expected) {
        for (JsonElement each : bones) {
            if (each.getAsJsonObject().get("name").getAsString().equals(name)) {
                JsonArray at = each.getAsJsonObject().getAsJsonArray("pivot");
                // The front of a model is to the north.
                assertEquals(expected.x, at.get(0).getAsDouble() / 16, 0.01, name);
                assertEquals(expected.y, at.get(1).getAsDouble() / 16, 0.01, name);
                assertEquals(expected.z, -at.get(2).getAsDouble() / 16, 0.01, name);
                return;
            }
        }
        throw new AssertionError("No " + name);
    }

    /**
     * The barrage waits for the part of her fight that it belongs to. Until then only the fists end
     * with uppercuts, and not before her health is below the first mark.
     */
    @Test
    void theUppercutsComeFromTheSecondPhaseOn() throws IOException {
        JsonObject file;
        try (Reader in =
                new InputStreamReader(
                        FistsTest.class.getResourceAsStream(
                                "/data/slop_bosses/boss_fight/celophane.json"),
                        StandardCharsets.UTF_8)) {
            file = JsonParser.parseReader(in).getAsJsonObject();
        }
        JsonObject attacks = file.getAsJsonObject("attacks");
        assertTrue(attacks.getAsJsonObject(CelophaneAttacks.BARRAGE).get("off").getAsBoolean());
        assertEquals(2, uppercuts(attacks, CelophaneAttacks.BARRAGE));
        assertEquals(0, uppercuts(attacks, CelophaneAttacks.FISTS));
        // Phases count from 1, and what changes in one stays so in the next.
        JsonObject phases = file.getAsJsonObject("phases");
        assertFalse(phases.getAsJsonObject("1").has("attacks"));
        assertEquals(
                2,
                uppercuts(
                        phases.getAsJsonObject("2").getAsJsonObject("attacks"),
                        CelophaneAttacks.FISTS));
    }

    private static int uppercuts(JsonObject attacks, String name) {
        return attacks.getAsJsonObject(name)
                .getAsJsonObject("settings")
                .getAsJsonObject("uppercuts")
                .get("fists")
                .getAsInt();
    }
}
