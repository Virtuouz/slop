package io.github.virtuouz.slop.bosses.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/** His model, the list of when each of its boxes is drawn, and the clips have to fit together. */
class BulaPartsTest {
    private static JsonObject read(String file) throws IOException {
        try (Reader reader =
                new InputStreamReader(
                        BulaPartsTest.class.getResourceAsStream("/assets/slop_bosses/" + file),
                        StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }

    /** The number of boxes on each bone. */
    private static Map<String, Integer> boxes(String model) throws IOException {
        Map<String, Integer> boxes = new HashMap<>();
        for (JsonElement bone :
                read("geo/entity/" + model + ".geo.json")
                        .getAsJsonArray("minecraft:geometry")
                        .get(0)
                        .getAsJsonObject()
                        .getAsJsonArray("bones")) {
            JsonObject about = bone.getAsJsonObject();
            boxes.put(about.get("name").getAsString(), about.getAsJsonArray("cubes").size());
        }
        return boxes;
    }

    @Test
    void everyBoxHasItsLine() throws IOException {
        Map<String, Integer> lines = new HashMap<>();
        read("wear/bula_worn.json")
                .getAsJsonObject("bones")
                .entrySet()
                .forEach(bone -> lines.put(bone.getKey(), bone.getValue().getAsJsonArray().size()));
        assertEquals(boxes("bula_worn"), lines);
    }

    @Test
    void everyInstrumentHasPartsThatWake() throws IOException {
        JsonObject parts = read("wear/bula_worn.json");
        Set<String> names = new HashSet<>();
        for (JsonElement element : parts.getAsJsonArray("instruments")) {
            JsonObject instrument = element.getAsJsonObject();
            String name = instrument.get("name").getAsString();
            names.add(name);
            assertTrue(!instrument.getAsJsonArray("wakes").isEmpty(), name + " has no bones");
            for (JsonElement bone : instrument.getAsJsonArray("wakes")) {
                boolean wakes = false;
                for (JsonElement line :
                        parts.getAsJsonObject("bones").getAsJsonArray(bone.getAsString())) {
                    int kind = line.getAsJsonArray().get(0).getAsInt() & 7;
                    wakes |= kind == 3;
                }
                assertTrue(wakes, bone + " never wakes");
            }
        }
        assertEquals(
                Arrays.stream(Bula.Instrument.values())
                        .map(Bula.Instrument::id)
                        .collect(Collectors.toSet()),
                names);
    }

    @Test
    void theClipsMoveBonesBothModelsHave() throws IOException {
        Set<String> worn = boxes("bula_worn").keySet();
        assertEquals(boxes("bula").keySet(), worn);
        JsonObject clips =
                read("animations/entity/bula.animation.json").getAsJsonObject("animations");
        for (Map.Entry<String, JsonElement> clip : clips.entrySet()) {
            JsonObject bones = clip.getValue().getAsJsonObject().getAsJsonObject("bones");
            assertTrue(worn.containsAll(bones.keySet()), clip.getKey());
        }
        assertTrue(
                clips.keySet()
                        .containsAll(
                                List.of("idle", "walk", "hurt", "peel", "spawn", "weak_start")));
    }
}
