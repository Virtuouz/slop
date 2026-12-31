package io.github.virtuouz.slop.combat.impl.move;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.move.engine.Rules;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class MomentumTest {
    private static JsonObject fixture(String kind) throws IOException {
        var file =
                Path.of(
                        System.getProperty("slop.combat.folder"),
                        "src/gametest/resources/data/slop_combat_test/slop_combat",
                        kind,
                        "exits.json");
        return JsonParser.parseString(Files.readString(file)).getAsJsonObject();
    }

    private static Track track(float x, float y) {
        return new Track(
                List.of(
                        new Track.Key(0, 0, 0, 0, 0, 0, 0, 1),
                        new Track.Key(8, x, y, 0, 0, 0, 0, 1)));
    }

    private static Run start(boolean left) throws IOException {
        var graph = fixture("graph");
        graph.remove("clock");
        var profile = fixture("profile");
        var rule =
                profile.getAsJsonObject("rules").getAsJsonObject("nodes").getAsJsonObject("wrath");
        rule.add(
                "momentum",
                JsonParser.parseString(
                        """
                        {"direction":[1,0,0],"minimum":0.3,"full":0.5,"decay":4,
                        "curve":[[0,0,0],[4,10,3],[8,14,7]]}
                        """));
        rule.getAsJsonArray("exits")
                .get(0)
                .getAsJsonObject()
                .add("when", JsonParser.parseString("[\"momentum\"]"));
        var id = ResourceLocation.parse("slop_combat_test:exits");
        var path = new BladePath(Map.of("main", track(4, 0), "body", track(0, 2)));
        var plan =
                new Plan(
                        id,
                        Graph.CODEC.parse(JsonOps.INSTANCE, graph).getOrThrow(),
                        Map.of("wrath", path),
                        Profile.CODEC.parse(JsonOps.INSTANCE, profile).getOrThrow());
        var ask = new Ask(id, 1.6, 1, 1, left, Set.of(), Steering.NONE);
        return Run.begin(1, plan, ask, 0, r -> true).orElseThrow();
    }

    @Test
    void samePressLosesTheCarriedEntryAsTheFighterWaits() throws IOException {
        for (boolean left : List.of(false, true)) {
            var run = start(left);
            assertEquals(10, run.time(4));
            assertEquals(14, run.end());
            assertEquals(
                    new Momentum(new Vec3(left ? -.5 : .5, 0, 0), new Vec3(0, .25, 0)),
                    Momentum.at(run, 14));
            var order = Rules.Order.attack(Graph.Input.LIGHT, Steering.NONE, 11, 12);
            assertEquals("low", Rules.choose(run, order, 14, Set.of()).orElseThrow().entry());
            assertEquals("catch", Rules.choose(run, order, 16, Set.of()).orElseThrow().entry());
            assertEquals(Momentum.REST, Momentum.at(run, 18));
            var next = run.linked(run.plan(), run.ask(), "wrath", 14, 2, false);
            assertEquals(15.5, next.time(4));
            assertEquals(2, next.tick(14));
            assertEquals(
                    6.5, run.linked(run.plan(), run.ask(), "wrath", 16, 0, false).time(4) - 16);
        }
    }

    @Test
    void rejectsAReversingClockAndIgnoresOpposingTravel() throws IOException {
        var settings = Momentum.settings(start(false).plan(), "wrath").orElseThrow();
        assertEquals(0, settings.speed(new Momentum(new Vec3(-1, 0, 0), Vec3.ZERO), false));
        assertTrue(
                Momentum.Settings.CODEC
                        .parse(
                                JsonOps.INSTANCE,
                                JsonParser.parseString(
                                        """
                                        {"decay":2,"curve":[[0,0,0],[4,5,3],[8,7,2]]}
                                        """))
                        .error()
                        .isPresent());
    }
}
