package io.github.virtuouz.slop.combat.impl.move;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.combat.impl.data.Loaded;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** The files of moves and paths, and what is said about a wrong one. */
class GraphTest {
    private static final List<String> MOVES =
            List.of("pair", "leap", "return", "phrase", "ring", "giant", "slam", "steps");

    private static <D, T> T roundTrip(DynamicOps<D> ops, Codec<T> codec, T value) {
        return codec.parse(ops, codec.encodeStart(ops, value).getOrThrow()).getOrThrow();
    }

    @Test
    void whatTheServerSendsArrivesUnchanged() throws IOException {
        for (String move : MOVES) {
            Graph graph = Trace.parse(Graph.CODEC, "/trace/graph/" + move + ".json");
            assertEquals(graph, roundTrip(NbtOps.INSTANCE, Graph.CODEC, graph));
            assertEquals(graph, roundTrip(JsonOps.INSTANCE, Graph.CODEC, graph));
            for (BladePath path : Trace.plan(move).paths().values()) {
                assertEquals(path, roundTrip(NbtOps.INSTANCE, BladePath.CODEC, path));
            }
            assertEquals(Optional.empty(), graph.unbalanced());
        }
    }

    @Test
    void fallCurveAndKnockoutTravelWithTheMove() {
        var json =
                JsonParser.parseString(
                                """
                                {"ways":[{"to":"drop"}],"nodes":{"drop":{"ticks":40,"clip":"test:drop",
                                 "fall_bonus":{"from":2,"full":10,"cap":3},"knockout":5,"blows":[]}}}
                                """)
                        .getAsJsonObject();
        Graph graph = Graph.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
        assertEquals(graph, roundTrip(NbtOps.INSTANCE, Graph.CODEC, graph));
        var step = graph.nodes().get("drop").stride();
        assertEquals(5, step.knockout());
        var curve = step.fallBonus().orElseThrow();
        assertEquals(1, curve.multiplier(1));
        assertEquals(2, curve.multiplier(6));
        assertEquals(3, curve.multiplier(30));
        var node = json.getAsJsonObject("nodes").getAsJsonObject("drop");
        node.addProperty("knockout", 0);
        assertTrue(Graph.CODEC.parse(JsonOps.INSTANCE, json).error().isPresent());
        node.remove("knockout");
        var bonus = node.getAsJsonObject("fall_bonus");
        bonus.addProperty("cap", 4.1);
        assertTrue(Graph.CODEC.parse(JsonOps.INSTANCE, json).error().isPresent());
        bonus.remove("cap");
        bonus.addProperty("full", 2);
        assertTrue(Graph.CODEC.parse(JsonOps.INSTANCE, json).error().isPresent());
    }

    @Test
    void pushAndStopAreOptionalBoundedAndTravelWithTheBlow() {
        var json =
                JsonParser.parseString(
                                """
                                {"id":"a","at":[1,2],"track":"main","edge":"blade","radius":0.1,"damage":1}
                                """)
                        .getAsJsonObject();
        var codec = Graph.Blow.CODEC;
        var plain = codec.parse(JsonOps.INSTANCE, json).getOrThrow();
        assertEquals(
                """
                {"damage":1.0,"track":"main","edge":"blade","radius":0.1,"id":"a","at":[1.0,2.0]}\
                """,
                codec.encodeStart(JsonOps.INSTANCE, plain).getOrThrow().toString());
        assertTrue(plain.impact().pushDirection().isEmpty());
        assertEquals(1, plain.impact().pushStrength());
        assertTrue(plain.impact().hitStop().isEmpty());
        assertEquals(-1, plain.impact().knockPoints());
        json.addProperty("knock_points", -2);
        assertTrue(codec.parse(JsonOps.INSTANCE, json).error().isPresent());
        json.addProperty("knock_points", 20);
        json.addProperty("stagger", 8);
        var hammer = codec.parse(JsonOps.INSTANCE, json).getOrThrow();
        assertEquals(20, hammer.impact().knockPoints());
        assertEquals(8, hammer.stagger());
        json.add("push_direction", JsonParser.parseString("[1,-2,0]"));
        json.addProperty("push_strength", 0.25);
        json.addProperty("hit_stop", 1.2);
        var blow = codec.parse(JsonOps.INSTANCE, json).getOrThrow();
        assertEquals(blow, roundTrip(NbtOps.INSTANCE, codec, blow));
        assertEquals(json, codec.encodeStart(JsonOps.INSTANCE, blow).getOrThrow());
        json.addProperty("swing", "rise_right");
        json.addProperty("contact", 1.5);
        var combined = codec.parse(JsonOps.INSTANCE, json).getOrThrow();
        assertEquals(combined, roundTrip(NbtOps.INSTANCE, codec, combined));
        assertEquals(json, codec.encodeStart(JsonOps.INSTANCE, combined).getOrThrow());
        for (String bad : List.of("[0,0,0]", "[1,2]", "[1e999,0,0]")) {
            json.add("push_direction", JsonParser.parseString(bad));
            assertTrue(codec.parse(JsonOps.INSTANCE, json).error().isPresent(), bad);
        }
        json.remove("push_direction");
        for (String key : List.of("hit_stop", "push_strength")) {
            for (double bad : List.of(-0.1, 2.1, Double.NaN)) {
                json.addProperty(key, bad);
                assertTrue(codec.parse(JsonOps.INSTANCE, json).error().isPresent(), key);
            }
            json.addProperty(key, 0);
            assertTrue(codec.parse(JsonOps.INSTANCE, json).result().isPresent());
        }
    }

    @Test
    void eachPassKeepsItsOwnMarkAndCues() {
        var json =
                JsonParser.parseString(
                                """
                                {"ways":[{"to":"cut"}],"edges":{"blade":[[0,0,0],[0,0,1]]},
                                 "nodes":{"cut":{"ticks":40,"clip":"test:cut","blows":[]}}}
                                """)
                        .getAsJsonObject();
        var blows = json.getAsJsonObject("nodes").getAsJsonObject("cut").getAsJsonArray("blows");
        for (int i = 0; i < 19; i++) {
            blows.add(
                    JsonParser.parseString(
                            """
                            {"id":"hit%d","at":[%d,%d],"contact":%d,"track":"main","edge":"blade",
                             "radius":0.1,"damage":0.05,"sound":"test:s%d","cue":"test:c%d"}
                            """
                                    .formatted(i, 2 * i, 2 * i + 1, 2 * i + 1, i, i)));
        }
        Graph graph = Graph.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
        assertEquals(graph, roundTrip(NbtOps.INSTANCE, Graph.CODEC, graph));
        var last = graph.nodes().get("cut").blows().getLast();
        assertEquals(37.0, last.contact().orElseThrow());
        assertEquals("test:s18", last.sound().orElseThrow().toString());
        assertEquals("test:c18", last.cue().orElseThrow().toString());
        blows.get(1).getAsJsonObject().addProperty("contact", 3.01);
        assertTrue(Graph.CODEC.parse(JsonOps.INSTANCE, json).error().isPresent());
    }

    @Test
    void bothFeetMustBeReleasedAtTheCurrentClipTick() {
        var root =
                new Track(
                        List.of(
                                new Track.Key(0, 0, 0, 0, 0, 0, 0, 1),
                                new Track.Key(8, 0, 0, 0, 0, 0, 0, 1)));
        var art =
                new Support.Art(
                        2,
                        root,
                        List.of(
                                new Support.Span("left_toe", Support.Mode.PLANT, 0, 2),
                                new Support.Span("left_toe", Support.Mode.RELEASE, 2, 8),
                                new Support.Span("right_toe", Support.Mode.RELEASE, 0, 6),
                                new Support.Span("right_toe", Support.Mode.PIVOT, 6, 8)),
                        Map.of(),
                        Map.of(),
                        Map.of(),
                        Map.of(),
                        Map.of(),
                        List.of());
        assertFalse(art.freeFeet(1.99));
        assertTrue(art.freeFeet(2));
        assertTrue(art.freeFeet(5.99));
        assertFalse(art.freeFeet(6));
        assertFalse(art.freeFeet(8));
    }

    @Test
    void liftAndSprintSurviveTheRegistry() {
        var json =
                JsonParser.parseString(
                        """
                        {"ways":[{"to":"up"}],"nodes":{"up":{"ticks":8,"clip":"test:up",
                        "step":[[0,0,0,0],[8,0,0,5]],"inherit_speed":true,
                        "lift":[[1,0],[2.5,1.5],[5,1.5],[6,0]],"blows":[]}}}
                        """);
        Graph graph = Graph.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
        assertEquals(graph, roundTrip(NbtOps.INSTANCE, Graph.CODEC, graph));
        assertEquals(graph, roundTrip(JsonOps.INSTANCE, Graph.CODEC, graph));
        var step = graph.nodes().get("up").stride();
        assertTrue(step.inheritSpeed());
        assertEquals(0, step.height(0));
        assertEquals(.75, step.height(1.75));
        assertEquals(1.5, step.height(4));
        assertEquals(.75, step.height(5.5));
        assertEquals(0, step.height(7));
        var node = json.getAsJsonObject().getAsJsonObject("nodes").getAsJsonObject("up");
        for (String valid :
                List.of(
                        "[[1,0],[3,1],[4,1]]",
                        "[[0,2],[4,1]]",
                        "[[0,1],[2,0],[3,0],[4,1],[5,0],[6,2],[8,0]]")) {
            node.add("lift", JsonParser.parseString(valid));
            var arcs = Graph.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
            assertEquals(arcs, roundTrip(NbtOps.INSTANCE, Graph.CODEC, arcs));
            var path = arcs.nodes().get("up").stride();
            assertEquals(path.lift().getFirst().blocks(), path.height(0));
            assertEquals(path.lift().getLast().blocks(), path.height(8));
        }
        for (String bad :
                List.of(
                        "[[1,1],[3,1],[4,0]]",
                        "[[1,0],[3,-1],[4,0]]",
                        "[[1,0],[3,1],[3,0]]",
                        "[[1,0],[3,1],[9,0]]",
                        "[[1,0],[3,0],[4,0]]",
                        "[[0,-1],[3,1],[4,1]]")) {
            node.add("lift", JsonParser.parseString(bad));
            assertTrue(Graph.CODEC.parse(JsonOps.INSTANCE, json).error().isPresent(), bad);
        }
    }

    @Test
    void longVaultEasesIntoAndOutOfTheHang() {
        var json =
                JsonParser.parseString(
                        """
                        {"ways":[{"to":"up"}],"nodes":{"up":{"ticks":2000,"clip":"test:up",
                        "turn":[[0,2,360]],"tilt":120,
                        "step":[[0,0,0,0],[40,0,0,120]],
                        "lift":[[0,0],[10,50],[25,50],[35,0]],"ease_lift":true,"cross_edges":true}}}
                        """);
        var graph = Graph.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
        assertEquals(graph, roundTrip(NbtOps.INSTANCE, Graph.CODEC, graph));
        var step = graph.nodes().get("up").stride();
        assertEquals(7.8125, step.height(2.5));
        assertEquals(50, step.height(10));
        assertEquals(50, step.height(24.75));
        assertEquals(42.1875, step.height(27.5));
        assertTrue(step.crossEdges());
    }

    /** Changes one piece of a good file and expects the error to name the place. */
    private static void wrong(String move, String from, String to, String error)
            throws IOException {
        String text = Trace.json("/trace/graph/" + move + ".json").toString();
        assertTrue(text.contains(from), move + " has no " + from);
        JsonElement json = JsonParser.parseString(text.replace(from, to));
        Loaded<Graph> loaded = Loaded.codec(Graph.CODEC).parse(JsonOps.INSTANCE, json).getOrThrow();
        assertTrue(loaded.value().isEmpty(), "Accepted " + to);
        assertTrue(loaded.error().contains(error), "\"" + loaded.error() + "\" lacks: " + error);
    }

    @Test
    void mistakesInAMoveAreNamed() throws IOException {
        wrong("pair", "\"to\":\"turn\"", "\"to\":\"trun\"", "nodes: lift: there is no node trun");
        wrong("pair", "\"to\":\"cross\"", "\"to\":\"lift\"", "nothing leads to cross");
        wrong("pair", "\"clock\"", "\"clokc\"", "unknown field [clokc]");
        wrong("pair", "{\"swing\":10}", "{}", "clock: needs either swing or least");
        wrong("pair", "{\"swing\":10}", "{\"swing\":0}", "swing: must be 1.0 to 4194304.0");
        wrong(
                "pair",
                "\"at\":[2,4],\"track\":\"main\"",
                "\"at\":[4,2],\"track\":\"main\"",
                "blows: a must lie");
        wrong("pair", "\"id\":\"b\"", "\"id\":\"a\"", "there are two called a");
        wrong("pair", "\"edge\":\"short\"", "\"edge\":\"long\"", "there is no edge long");
        wrong("pair", "\"radius\":0.07", "\"radius\":-1", "radius: must be");
        wrong("pair", "\"from\":\"air\"", "\"from\":\"flying\"", "must be one of [ground, sprint");
        wrong("pair", "[5,0,0,0.65]", "[1,0,0,0.65]", "step: ticks must rise");
        wrong("pair", "[5,0,0,0.65]", "[5,0,0]", "must be [tick, x, y, z]");
        wrong("pair", "[0,2,12]", "[0,2,-120]", "turn: ");
        wrong("leap", "\"land\":[16,17]", "\"land\":[16,18]", "flight: ");
        wrong("leap", "{\"least\":1.6}", "{\"swing\":10}", "can't follow a weapon's speed");
        wrong("phrase", "\"back\":[[0,0,0,0]", "\"back\":[[0,0,0,1]", "steer: step: must begin");
        wrong("phrase", "\"steer\":{\"forward\"", "\"steer\":{\"up\"", "must be forward, back");
        wrong(
                "slam",
                "\"to\":\"flip\"",
                "\"to\":\"smash\"",
                "leap leads to smash, which has no flight");
        wrong("leap", "[0,5,8]", "[0,6,8]", "turn: must end before the launch");
        wrong("return", "\"back\":58", "\"back\":20", "must lock, leave and come back");
        wrong("return", "\"at\":[43,57]", "\"at\":[43,60]", "back must lie between");
    }

    @Test
    void mistakesInAPathAreNamed() {
        String ok = "[0,0,1,0,0,0,0,1],[4,0,1,0,0,0,0,1]";
        assertEquals("", path(ok));
        assertTrue(path("[0,0,1,0,0,0,0,1]").contains("at least 2 keys"));
        assertTrue(path("[1,0,1,0,0,0,0,1],[4,0,1,0,0,0,0,1]").contains("begin at tick 0"));
        assertTrue(path(ok + ",[4,0,1,0,0,0,0,1]").contains("can't follow"));
        assertTrue(path("[0,0,1,0,0,0,0,1],[4,0,1,0,0,0,0,2]").contains("length 1"));
        assertTrue(path("[0,0,1,0,0,0,0,1],[4,0,1,0,0,1,0,0]").contains("180 degrees"));
        assertTrue(path("[0,0,1,0],[4,0,1,0]").contains("a key is [tick"));
    }

    private static String path(String keys) {
        return Loaded.codec(BladePath.CODEC)
                .parse(
                        JsonOps.INSTANCE,
                        JsonParser.parseString("{\"tracks\":{\"main\":[" + keys + "]}}"))
                .getOrThrow()
                .error();
    }

    @Test
    void aMoveNeedsItsPath() {
        Plan pair = Trace.plan("pair");
        var id = ResourceLocation.parse("trace:pair");
        assertEquals(
                "nodes: lift: clip: there is no path trace:pair_lift",
                Plan.of(
                                id,
                                pair.graph(),
                                path ->
                                        path.getPath().endsWith("lift")
                                                ? null
                                                : pair.paths().get("cross"))
                        .error()
                        .orElseThrow()
                        .message());
        // The lift's is only half as long.
        String shorter =
                Plan.of(id, pair.graph(), path -> pair.paths().get("lift"))
                        .error()
                        .orElseThrow()
                        .message();
        assertTrue(shorter.contains("ends at tick 10.0, the node needs 20.0"), shorter);
    }

    @Test
    void aNodeThatPaysTooMuchIsReported() throws IOException {
        String text = Trace.json("/trace/graph/pair.json").toString().replace("0.95", "1.95");
        Graph graph =
                Graph.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(text)).getOrThrow();
        assertTrue(
                graph.unbalanced()
                        .orElseThrow()
                        .contains("cross isn't balanced: its blows do 150 %"));
    }
}
