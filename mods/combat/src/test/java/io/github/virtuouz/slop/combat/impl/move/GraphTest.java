package io.github.virtuouz.slop.combat.impl.move;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.combat.impl.data.Loaded;
import java.io.IOException;
import java.util.List;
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
        wrong("pair", "{\"swing\":10}", "{\"swing\":0}", "swing: must be 1.0 to 100.0");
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
        wrong("pair", "[0,2,12]", "[0,2,120]", "turn: ");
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
        assertTrue(path("[0,0,1,0,0,0,0,1]").contains("2 to 512 keys"));
        assertTrue(path("[1,0,1,0,0,0,0,1],[4,0,1,0,0,0,0,1]").contains("begin at tick 0"));
        assertTrue(path(ok + ",[4,0,1,0,0,0,0,1]").contains("can't follow"));
        assertTrue(path("[0,0,1,0,0,0,0,1],[4,0,1,0,0,0,0,2]").contains("length 1"));
        assertTrue(path("[0,0,1,0,0,0,0,1],[4,0,1,0,0,1,0,0]").contains("170 degrees"));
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
