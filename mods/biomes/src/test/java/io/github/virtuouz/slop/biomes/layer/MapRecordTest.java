package io.github.virtuouz.slop.biomes.layer;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.virtuouz.slop.biomes.layer.MapRecord.Made;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class MapRecordTest {
    @Test
    void itSaysWhatIsDifferent() {
        Made old = new Made(Map.of("a:gone", "1", "a:moved", "1", "a:same", "1"), "x");
        Made now = new Made(Map.of("a:new", "1", "a:moved", "2", "a:same", "1"), "y");
        assertEquals(
                Optional.of("new: a:new; gone: a:gone; changed: a:moved; other settings"),
                old.changes(now));
        assertEquals(Optional.empty(), old.changes(old));
    }

    @Test
    void withoutBiomesSettingsDoNotMatter() {
        assertEquals(Optional.empty(), new Made(Map.of(), "").changes(new Made(Map.of(), "x")));
    }
}
