package io.github.virtuouz.slop.biomes.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class PartsTest {
    private static final Map<String, JsonElement> FILES =
            Map.of(
                    "a:night",
                    json(
                            "{mobs: {zombie: {weight: 5, group: {min: 1, max: 4}}, bat: {weight: 1}}}"),
                    "a:no_bats",
                    json("{mobs: {bat: null}}"),
                    "a:hard",
                    json("{base: 'a:night', mobs: {zombie: {weight: 50}}, animals: 0.5}"),
                    "a:self",
                    json("{base: ['a:night', 'a:self']}"));

    private final Parts parts = new Parts(Map.of(PartKind.LIFE, FILES));
    private final List<String> hints = new ArrayList<>();

    private static JsonElement json(String text) {
        return JsonParser.parseString(text);
    }

    private void becomes(String part, String whole) {
        assertEquals(json(whole), parts.resolve(PartKind.LIFE, json(part), hints));
    }

    @Test
    void anIdIsTheFile() {
        becomes("'a:no_bats'", "{mobs: {}}");
    }

    @Test
    void singlePointsChangeAndTheRestStays() {
        becomes(
                "{base: 'a:hard', mobs: {zombie: {group: {max: 2}}}}",
                "{mobs: {zombie: {weight: 50, group: {min: 1, max: 2}}, bat: {weight: 1}},"
                        + " animals: 0.5}");
        assertTrue(hints.isEmpty());
    }

    @Test
    void listsAreLaidOverEachOther() {
        becomes(
                "['a:hard', 'a:no_bats']",
                "{mobs: {zombie: {weight: 50, group: {min: 1, max: 4}}}, animals: 0.5}");
        assertTrue(hints.isEmpty());
    }

    @Test
    void takingOutWhatIsNotThereIsNoticed() {
        becomes("{base: 'a:no_bats', mobs: {cow: null}}", "{mobs: {}}");
        assertEquals("null takes nothing out, there is no mobs.cow", hints.getLast());
    }

    @Test
    void theFilesStayAsTheyWere() {
        becomes("{base: 'a:night', mobs: null}", "{}");
        becomes("'a:night'", FILES.get("a:night").toString());
    }

    @Test
    void mistakesSayWhatIsWrong() {
        assertEquals("built on itself: a:self > a:self", mistake("'a:self'"));
        assertEquals("there is no usable life file a:none", mistake("{base: 'a:none'}"));
        assertTrue(mistake("5").startsWith("neither"));
        assertTrue(mistake("[{}]").startsWith("a list"));
        assertTrue(mistake("{base: {}}").startsWith("base"));
    }

    @Test
    void onlyAnExplicitRaiseMovesLand() {
        Parts shapes = new Parts(Map.of(PartKind.SHAPE, Map.of("a:high", json("{raise: 8}"))));
        assertEquals(0.0, PartKind.SHAPE.read(json("{}").getAsJsonObject()).raise());
        assertEquals(
                -3.5,
                PartKind.SHAPE
                        .read(
                                shapes.resolve(
                                        PartKind.SHAPE,
                                        json("{base: 'a:high', raise: -3.5}"),
                                        hints))
                        .raise());
        for (String bad : List.of("{raise: -9}", "{raise: 8.1}", "{raise: true}", "{hill: 1}")) {
            assertThrows(Mistake.class, () -> PartKind.SHAPE.read(json(bad).getAsJsonObject()));
        }
    }

    private String mistake(String part) {
        return assertThrows(Mistake.class, () -> parts.resolve(PartKind.LIFE, json(part), hints))
                .getMessage();
    }

    /** The ground's layers lie as they are written, also after another file changed one. */
    @Test
    void orderStays() {
        Parts ground =
                new Parts(
                        Map.of(
                                PartKind.GROUND,
                                Map.of(
                                        "a:soil",
                                        json("{below: {'a:dirt': 2, 'a:clay': 1, 'a:tuff': 4}}"))));
        JsonElement changed = json("{base: 'a:soil', below: {'a:clay': 5, 'a:mud': 1}}");
        assertEquals(
                "{\"below\":{\"a:dirt\":2,\"a:clay\":5,\"a:tuff\":4,\"a:mud\":1}}",
                ground.resolve(PartKind.GROUND, changed, hints).toString());
        assertEquals(
                List.of("a:dirt", "a:clay", "a:dirt"),
                PartKind.GROUND
                        .read(
                                json("{below: [{'a:dirt': 2, 'a:clay': 1}, {'a:dirt': 3}]}")
                                        .getAsJsonObject())
                        .below()
                        .orElseThrow()
                        .list()
                        .stream()
                        .map(Ground.Layers.Layer::block)
                        .toList());
    }
}
