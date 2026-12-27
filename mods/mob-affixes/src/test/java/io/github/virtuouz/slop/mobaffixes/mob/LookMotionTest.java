package io.github.virtuouz.slop.mobaffixes.mob;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class LookMotionTest {
    private final List<String> mistakes = new ArrayList<>();

    private LookMotion read(String json) {
        return LookMotion.read(JsonParser.parseString(json).getAsJsonObject(), mistakes::add);
    }

    @Test
    void withoutTheFieldsNothingChanges() {
        LookMotion usual = read("{\"size\": 2, \"strikes\": {\"headbutt\": 0.5}}");
        assertEquals(LookMotion.USUAL, usual);
        assertEquals(LookMotion.USUAL, read("{\"hurt\": {}, \"death\": {}}"));
        assertFalse(usual.hurtToEnd());
        assertEquals(Set.of(), usual.hurtLoops());
        assertEquals(Set.of(), usual.ownRecovery());
        // As the game does it: red from the hit, and until the body is gone.
        assertFalse(usual.red(0, 0));
        assertTrue(usual.red(10, 0));
        assertTrue(usual.red(0, 1200));
        assertEquals(List.of(), mistakes);
    }

    @Test
    void eachFieldIsRead() {
        LookMotion motion =
                read(
                        """
                        {
                          "hurt": { "to_end": true, "loops": ["unburdened"], "steady": ["husk_4"], "planted": ["arm"] },
                          "death": { "red_ticks": 10 },
                          "own_recovery": ["headbutt", "ember_spit"]
                        }
                        """);
        assertEquals(
                new LookMotion(
                        true,
                        Set.of("unburdened"),
                        Optional.of(Set.of("husk_4")),
                        Set.of("arm"),
                        10,
                        Set.of("headbutt", "ember_spit")),
                motion);
        assertEquals(List.of(), mistakes);
        // Naming none is something else than leaving it out.
        assertEquals(Optional.of(Set.of()), read("{\"hurt\": {\"steady\": []}}").steady());
    }

    @Test
    void theRedOfADeathEnds() {
        LookMotion motion = read("{\"death\": {\"red_ticks\": 10}}");
        assertTrue(motion.red(10, 0), "a hit");
        assertTrue(motion.red(0, 10));
        assertFalse(motion.red(0, 11));
        assertFalse(read("{\"death\": {\"red_ticks\": 0}}").red(10, 1), "not even the flash");
    }

    @Test
    void aWrongValueIsToldAndLeavesTheOthers() {
        LookMotion motion =
                read(
                        """
                        {
                          "hurt": { "to_end": "yes", "loops": ["unburdened"], "to_ned": true, "steady": "leg" },
                          "death": { "red_ticks": -1 },
                          "own_recovery": "headbutt"
                        }
                        """);
        assertEquals(
                new LookMotion(
                        false,
                        Set.of("unburdened"),
                        Optional.empty(),
                        Set.of(),
                        Integer.MAX_VALUE,
                        Set.of()),
                motion);
        assertEquals(5, mistakes.size(), mistakes.toString());
        mistakes.clear();
        assertEquals(LookMotion.USUAL, read("{\"hurt\": true, \"death\": 10}"));
        assertEquals(2, mistakes.size(), mistakes.toString());
    }

    @Test
    void ourOwnFilesHaveNoMistakes() throws IOException {
        int found = 0;
        for (String mob :
                List.of("creeper", "zombie", "skeleton", "spider", "enderman", "witch", "evoker")) {
            for (String look : LookNames.chain(mob + "_nether_star")) {
                String file = "/assets/slop_mob_affixes/looks/" + mob + "/" + look + ".json";
                try (InputStream in = getClass().getResourceAsStream(file)) {
                    if (in == null) {
                        continue;
                    }
                    found++;
                    String text = new String(in.readAllBytes(), StandardCharsets.UTF_8);
                    JsonObject json = JsonParser.parseString(text).getAsJsonObject();
                    LookMotion motion =
                            LookMotion.read(json, mistake -> mistakes.add(look + ": " + mistake));
                    Set<String> named = new HashSet<>(motion.planted());
                    motion.steady().ifPresent(named::addAll);
                    if (!named.isEmpty()) {
                        Set<String> bones = bones(mob, look);
                        named.stream()
                                .filter(bone -> !bones.contains(bone))
                                .forEach(bone -> mistakes.add(look + ": no bone " + bone));
                    }
                }
            }
        }
        assertTrue(found > 0, "no look files");
        assertEquals(List.of(), mistakes);
    }

    private Set<String> bones(String mob, String look) throws IOException {
        String file = "/assets/slop_mob_affixes/geo/look/" + mob + "/" + look + ".geo.json";
        try (InputStream in = getClass().getResourceAsStream(file)) {
            JsonObject model =
                    JsonParser.parseString(new String(in.readAllBytes(), StandardCharsets.UTF_8))
                            .getAsJsonObject();
            Set<String> names = new HashSet<>();
            model.getAsJsonArray("minecraft:geometry")
                    .get(0)
                    .getAsJsonObject()
                    .getAsJsonArray("bones")
                    .forEach(bone -> names.add(bone.getAsJsonObject().get("name").getAsString()));
            return names;
        }
    }
}
