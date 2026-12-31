package io.github.virtuouz.slop.combat.impl.move.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.move.Ask;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Plan;
import io.github.virtuouz.slop.combat.impl.move.Profile;
import io.github.virtuouz.slop.combat.impl.move.Profile.Condition;
import io.github.virtuouz.slop.combat.impl.move.Run;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class TerrainTest {
    private static final Path DATA =
            Path.of(
                    System.getProperty("slop.combat.folder"),
                    "src/gametest/resources/data/slop_combat_test/slop_combat");

    @Test
    void lessRoomCanSelectAnotherOpener() throws IOException {
        var file = JsonParser.parseString(Files.readString(DATA.resolve("profile/exits.json")));
        var rows =
                JsonParser.parseString(
                                """
                                [{"clearance":[[0,2,1],[0,5,4]]},{"clearance":[[0,2,1]]},{}]
                                """)
                        .getAsJsonArray();
        file.getAsJsonObject().getAsJsonObject("rules").add("openers", rows);
        var profile = Profile.CODEC.parse(JsonOps.INSTANCE, file).getOrThrow();
        assertEquals(3, profile.rules().orElseThrow().openers().size());
        rows.remove(2);
        assertTrue(Profile.CODEC.parse(JsonOps.INSTANCE, file).error().isPresent());
        rows.add(rows.get(0));
        rows.add(JsonParser.parseString("{}"));
        assertTrue(Profile.CODEC.parse(JsonOps.INSTANCE, file).error().isPresent());
        assertTrue(
                Profile.Opener.CODEC
                        .parse(JsonOps.INSTANCE, JsonParser.parseString("{\"clearance\":[[0,2]]}"))
                        .error()
                        .isPresent());
    }

    @Test
    void onlySteelCanTakeTheEarlyRebound() throws IOException {
        var file = JsonParser.parseString(Files.readString(DATA.resolve("profile/exits.json")));
        var wrath =
                file.getAsJsonObject()
                        .getAsJsonObject("rules")
                        .getAsJsonObject("nodes")
                        .getAsJsonObject("wrath");
        wrath.add(
                "exits",
                JsonParser.parseString(
                        """
                        [{"on":"auto","open":3,"yield_at":8,"late":0,"when":["weapon_stop"],
                          "target":{"graph":"slop_combat_test:exits","node":"middle","entry":"low"}},
                         {"on":"auto","open":3,"yield_at":8,"late":0}]
                        """));
        var profile = Profile.CODEC.parse(JsonOps.INSTANCE, file).getOrThrow();
        var graph =
                Graph.CODEC
                        .parse(
                                JsonOps.INSTANCE,
                                JsonParser.parseString(
                                        Files.readString(DATA.resolve("graph/exits.json"))))
                        .getOrThrow();
        var id = ResourceLocation.parse("slop_combat_test:exits");
        var plan = new Plan(id, graph, Map.of(), profile);
        var ask = new Ask(id, 1.6, 1, 1, false, Set.of(), Steering.NONE);
        var run = Run.begin(1, plan, ask, 0, r -> true).orElseThrow();
        var auto = Rules.Order.automatic(run);
        var steel = Set.of(Condition.WEAPON_STOP, Condition.WALL);
        assertTrue(Rules.choose(run, auto, run.time(2), steel).isEmpty());
        assertTrue(Rules.choose(run, auto, run.time(4), Set.of(Condition.WALL)).isEmpty());
        assertEquals("middle", Rules.choose(run, auto, run.time(4), steel).orElseThrow().node());
        assertTrue(Rules.choose(run, auto, auto.due(run), Set.of()).isEmpty());
    }
}
