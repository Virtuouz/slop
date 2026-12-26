package io.github.virtuouz.slop.biomes.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class LifeTest {
    private static Life read(String fields) {
        return PartKind.LIFE.read(JsonParser.parseString("{" + fields + "}").getAsJsonObject());
    }

    @Test
    void emptyAndMissingAreDifferent() {
        Life life = read("mobs: {}, night: {'minecraft:witch': {limit: 2}}, boss: 'other:boss'");
        assertEquals(Map.of(), life.mobs().orElseThrow());
        assertTrue(life.day().isEmpty());
        assertEquals(2, life.night().orElseThrow().get("minecraft:witch").limit().orElseThrow());
        assertEquals("other:boss", life.boss().orElseThrow());
        assertEquals(1, life.elites());
        assertTrue(life.families().isEmpty());
    }

    @Test
    void mistakesAreRefused() {
        for (String fields :
                List.of(
                        "night: {'minecraft:pig': {limit: 0}}",
                        "day: {'minecraft:pig': {weight: 1.5}}",
                        "end: {'minecraft:pig': {group: {min: 5, max: 2}}}",
                        "nether: {'minecraft:pig': {cost: {budget: -1, charge: 1}}}",
                        "elites: -1",
                        "families: {'minecraft:spider': -0.1}",
                        "families: {spider: 2}",
                        "boss: 'bula'",
                        "nigth: {}")) {
            assertThrows(Mistake.class, () -> read(fields), fields);
        }
    }
}
