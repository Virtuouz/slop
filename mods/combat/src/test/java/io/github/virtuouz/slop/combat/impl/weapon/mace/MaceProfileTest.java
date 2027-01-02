package io.github.virtuouz.slop.combat.impl.weapon.mace;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import org.junit.jupiter.api.Test;

class MaceProfileTest {
    @Test
    void onlySharedPointsCanBreakGuard() throws IOException {
        var root = Path.of(System.getProperty("slop.combat.folder"));
        var graphs = root.resolve("src/main/resources/data/slop_combat/slop_combat/graph/mace");
        var gains = new HashMap<String, Integer>();
        for (String file : List.of("main", "special", "ability")) {
            var graph = JsonParser.parseString(Files.readString(graphs.resolve(file + ".json")));
            for (var node : graph.getAsJsonObject().getAsJsonObject("nodes").asMap().values()) {
                for (var hit : node.getAsJsonObject().getAsJsonArray("blows")) {
                    var b = hit.getAsJsonObject();
                    String id = b.get("id").getAsString();
                    int points = b.get("knock_points").getAsInt();
                    gains.put(id, points);
                    assertTrue(points > 0 && points < 30, id);
                    assertEquals(2 * points, b.get("stagger").getAsInt(), id);
                    assertFalse(b.get("interrupts").getAsBoolean(), id);
                    assertEquals(0, b.get("push_strength").getAsDouble(), id);
                    assertEquals(0, b.get("stagger_ticks").getAsInt(), id);
                }
            }
        }
        for (int i = 0; i < 3; i++) assertEquals(10, gains.get("main_" + i));
        assertEquals(18, gains.get("main_3"));
        assertEquals(18, gains.get("main_4"));
        assertEquals(20, gains.get("abilities_0"));
        assertEquals(20, gains.get("ground_0"));
    }
}
