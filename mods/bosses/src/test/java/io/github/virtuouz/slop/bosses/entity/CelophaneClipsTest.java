package io.github.virtuouz.slop.bosses.entity;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** A clip that goes by two names was once scaled twice and sank her out of sight. */
class CelophaneClipsTest {
    /**
     * How far down her body may go, in pixels of the model, of 16 a block: as far as the bow takes
     * her until her chest is at the ground, and the breathing there.
     */
    private static final double DEEPEST = 350;

    /** The bones that carry all of her body. */
    private static final List<String> BODY = List.of("root", "float");

    @Test
    void noClipSinksHerBodyIntoTheGround() throws IOException {
        JsonObject clips;
        try (Reader file =
                new InputStreamReader(
                        CelophaneClipsTest.class.getResourceAsStream(
                                "/assets/slop_bosses/animations/entity/celophane.animation.json"),
                        StandardCharsets.UTF_8)) {
            clips = JsonParser.parseReader(file).getAsJsonObject().getAsJsonObject("animations");
        }
        List<String> sunk = new ArrayList<>();
        for (Map.Entry<String, JsonElement> clip : clips.entrySet()) {
            double depth = 0;
            JsonObject bones = clip.getValue().getAsJsonObject().getAsJsonObject("bones");
            for (String bone : BODY) {
                if (bones.has(bone) && bones.getAsJsonObject(bone).has("position")) {
                    depth += -lowest(bones.getAsJsonObject(bone).getAsJsonObject("position"));
                }
            }
            if (depth > DEEPEST) {
                sunk.add(clip.getKey() + " " + depth);
            }
        }
        assertTrue(sunk.isEmpty(), "Sunk into the ground: " + sunk);
    }

    /** The lowest height among a bone's keys, or 0. */
    private static double lowest(JsonObject position) {
        if (position.has("vector")) {
            return Math.min(0, position.getAsJsonArray("vector").get(1).getAsDouble());
        }
        return position.entrySet().stream()
                .mapToDouble(key -> lowest(key.getValue().getAsJsonObject()))
                .min()
                .orElse(0);
    }
}
