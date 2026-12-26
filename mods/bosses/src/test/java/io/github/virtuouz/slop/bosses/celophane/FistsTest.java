package io.github.virtuouz.slop.bosses.celophane;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.List;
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

    /** They wait for the parts of her fight that they belong to. */
    @Test
    void theBarrageAndTheHandsOnlyComeWhenOrdered() throws IOException {
        try (Reader in =
                new InputStreamReader(
                        FistsTest.class.getResourceAsStream(
                                "/data/slop_bosses/boss_fight/celophane.json"),
                        StandardCharsets.UTF_8)) {
            JsonObject attacks =
                    JsonParser.parseReader(in).getAsJsonObject().getAsJsonObject("attacks");
            for (String name : List.of(CelophaneAttacks.BARRAGE, CelophaneAttacks.RISING_HANDS)) {
                assertTrue(attacks.getAsJsonObject(name).get("off").getAsBoolean(), name);
            }
        }
    }
}
