package io.github.virtuouz.slop.biomes.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class PlacesTest {
    @Test
    void overlaysKeepWeightsAndRemoveNames() {
        var base = JsonParser.parseString("{chance: 0.25, kinds: {'a:keep': 1, 'a:crypt': 2}}");
        var changes =
                JsonParser.parseString(
                        "{base: 'a:land', kinds: {'a:keep': null}, styles: {'b:pale': 0.5}}");
        Parts parts = new Parts(Map.of(PartKind.PLACES, Map.of("a:land", base)));
        Places places =
                PartKind.PLACES.read(parts.resolve(PartKind.PLACES, changes, new ArrayList<>()));
        assertEquals(
                new Places(Optional.of(0.25), Map.of("a:crypt", 2.0), Map.of("b:pale", 0.5)),
                places);
        assertThrows(UnsupportedOperationException.class, () -> places.styles().clear());
    }

    @Test
    void mistakesAreRefused() {
        for (String json :
                List.of(
                        "{chance: -0.01}",
                        "{chance: 1.01}",
                        "{kinds: {'a:keep': -1}}",
                        "{styles: {'a:pale': 101}}",
                        "{kinds: {keep: 1}}",
                        "{style: {}}")) {
            assertThrows(
                    Mistake.class,
                    () -> PartKind.PLACES.read(JsonParser.parseString(json).getAsJsonObject()),
                    json);
        }
    }
}
