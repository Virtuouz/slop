package io.github.virtuouz.slop.combat.impl.weapon.odachi;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;

class OdachiTest {
    @Test
    void interruptedBankKeepsBaseAndThreeQuartersOfItsBonus() {
        assertEquals(.15, Odachi.payoutBonus(.2, true), 1e-6);
        assertEquals(.20, Odachi.payoutBonus(.2, false), 1e-6);
    }

    @Test
    void noCancelDuringContact() {
        for (int i = 0; i < 14 * 4; i++) assertEquals("", Odachi.catchAt("main", i / 4.0));
        assertEquals("low", Odachi.catchAt("main", 14));
        assertEquals("high", Odachi.catchAt("follow_1", 30));
        assertEquals("wide", Odachi.catchAt("follow_2", 45));
        assertEquals("", Odachi.catchAt("follow_3", 61));
        assertEquals("", Odachi.catchAt("back", 21));
        assertEquals("fold", Odachi.catchAt("back", 20));
        assertEquals("fold", Odachi.catchAt("lower", 16));
        assertEquals("", Odachi.catchAt("slash_high", 4));
    }

    @Test
    void oneShortStrokeAndTheNextOriginalCut() throws IOException {
        var root =
                Path.of(
                        System.getProperty("slop.combat.folder"),
                        "src/main/resources/data/slop_combat/slop_combat/graph/large_katana");
        var graph =
                JsonParser.parseString(Files.readString(root.resolve("slash.json")))
                        .getAsJsonObject();
        var nodes = graph.getAsJsonObject("nodes");
        var original =
                JsonParser.parseString(Files.readString(root.resolve("main.json")))
                        .getAsJsonObject()
                        .getAsJsonObject("nodes");
        assertEquals(7, graph.get("buffer").getAsInt());
        Map.of("guard", "main", "low", "follow_1", "high", "follow_2", "wide", "follow_3")
                .forEach((key, next) -> {
                    var n = nodes.getAsJsonObject("slash_" + key);
                    assertFalse(n.has("step"));
                    assertEquals(7, n.get("ticks").getAsInt());
                    var blows = n.getAsJsonArray("blows");
                    assertEquals(1, blows.size());
                    var cut = blows.get(0).getAsJsonObject();
                    assertEquals(2.0, cut.get("contact").getAsDouble());
                    assertEquals(.6, cut.get("damage").getAsDouble());
                    var links = n.getAsJsonArray("links");
                    assertEquals(
                            next,
                            links.get(links.size() - 1).getAsJsonObject().get("to").getAsString());
                    assertEquals(original.get(next), nodes.get(next));
                    assertTrue(links.size() >= 7);
                });
    }
}
