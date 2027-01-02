package io.github.virtuouz.slop.testbed;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Every combo of the stand that says it can be measured from its files. */
class MoveSamplesTest {
    @Test
    void theStandsMovesPlayFromTheirFiles(@org.junit.jupiter.api.io.TempDir Path pack)
            throws Exception {
        Path root = Path.of("").toAbsolutePath();
        while (!Files.exists(root.resolve("settings.gradle"))) {
            root = root.getParent();
        }
        String text = Files.readString(root.resolve("testbed/film/combat.json"));
        var moves = JsonParser.parseString(text).getAsJsonObject().getAsJsonObject("moves");
        int played = 0;
        for (String name : moves.keySet()) {
            JsonObject job = moves.getAsJsonObject(name).deepCopy();
            if (!job.has("animation")) {
                continue;
            }
            if (name.equals("sword")) GraphSamplesTest.legacySword(job, pack);
            if (job.has("profile")) {
                var inputs = new JsonArray();
                for (var press : job.getAsJsonArray("presses")) {
                    var input = new JsonObject();
                    input.addProperty("tick", MoveSamples.LEAD + press.getAsInt());
                    input.addProperty("input", "light");
                    inputs.add(input);
                }
                job.add("inputs", inputs);
                job.addProperty("ticks", job.get("length").getAsInt() + 26);
            }
            job.addProperty("pair", job.has("off"));
            for (String file : List.of("animation", "moveset")) {
                job.addProperty(file, root.resolve(job.get(file).getAsString()).toString());
            }
            job.add("own_length", job.get("length_own"));
            job.add("length", job.get("length_out"));
            int hits = 0;
            double last = 0;
            for (String line : MoveSamples.play(job)) {
                JsonObject at = JsonParser.parseString(line).getAsJsonObject();
                if (at.has("hurt")) {
                    hits++;
                    continue;
                }
                if (at.has("event")) continue;
                double t = at.get("t").getAsDouble();
                assertTrue(t > last, name + " goes back at " + t);
                last = t;
                JsonObject body = at.getAsJsonObject("body");
                assertTrue(body.has("right_tip") && at.getAsJsonObject("own").has("right_tip"));
                assertEquals(job.has("off"), body.has("left_tip"), name);
            }
            assertEquals(name.equals("hammer") ? 2 : name.equals("sword") ? 3 : 5, hits, name);
            played++;
        }
        assertEquals(4, played);
    }
}
