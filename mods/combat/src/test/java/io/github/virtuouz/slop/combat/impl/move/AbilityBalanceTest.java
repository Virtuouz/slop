package io.github.virtuouz.slop.combat.impl.move;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;

/** Check the contacts used by docs/combat-moves/balance.py against the shipped blade paths. */
class AbilityBalanceTest {
    @Test
    void sword() throws IOException {
        Map<String, Map<String, Integer>> measured = new TreeMap<>();
        Map<String, Map<String, Integer>> expected = new TreeMap<>();
        for (JsonElement entry : Trace.json("/sword-balance.json").getAsJsonArray()) {
            JsonObject scene = entry.getAsJsonObject();
            String name = scene.get("name").getAsString();
            Map<String, Integer> hits = new TreeMap<>();
            Map<String, Integer> counts = new TreeMap<>();
            scene.getAsJsonObject("hits")
                    .entrySet()
                    .forEach(e -> counts.put(e.getKey(), e.getValue().getAsInt()));
            expected.put(name, counts);
            measured.put(name, hits);
            JsonObject input = new JsonObject();
            input.add("targets", scene.get("targets"));
            input.addProperty("fixedFeet", true);
            input.addProperty("speed", 1.6);
            input.addProperty("move", "slop_combat:sword");
            input.add("press", JsonParser.parseString("[[7,\"light\"],[20,\"light\"]]"));
            count(input, hits);
            input.remove("press");
            input.addProperty("move", "slop_combat:passing_cut");
            count(input, hits);
        }
        assertEquals(expected, measured);
    }

    private static void count(JsonObject input, Map<String, Integer> hits) {
        for (JsonElement contact : new Trace(input).play().getAsJsonArray("contacts")) {
            hits.merge(contact.getAsJsonArray().get(1).getAsString(), 1, Integer::sum);
        }
    }
}
