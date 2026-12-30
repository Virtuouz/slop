package io.github.virtuouz.slop.combat.impl.move;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class CalibrationTest {
    @Test
    void swordLeavesRoomForThicknessAtBothLimits() throws IOException {
        try (var file =
                getClass()
                        .getResourceAsStream(
                                "/data/slop_combat/slop_combat/calibration/straight_sword.json")) {
            var json =
                    JsonParser.parseString(new String(file.readAllBytes(), StandardCharsets.UTF_8))
                            .getAsJsonObject();
            var sword = Calibration.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
            assertEquals(.9, sword.base());
            for (double length : new double[] {sword.min(), sword.max()}) {
                var tip = sword.sections().get("edge").getLast().scale(length / sword.base());
                assertTrue(tip.length() + .01 + 1.0 / 64 <= length);
                assertTrue(tip.z > length * .9);
            }
            json.addProperty("max", .8);
            assertTrue(Calibration.CODEC.parse(JsonOps.INSTANCE, json).isError());
            json.addProperty("max", .9);
            json.addProperty("min", .9);
            assertTrue(Calibration.CODEC.parse(JsonOps.INSTANCE, json).isSuccess());
            json.addProperty("base", .7);
            json.addProperty("min", .6);
            assertTrue(Calibration.CODEC.parse(JsonOps.INSTANCE, json).isError());
        }
    }
}
