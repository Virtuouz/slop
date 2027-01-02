package io.github.virtuouz.slop.testbed;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GraphSamplesTest {
    @TempDir Path pack;

    // These samples exercise the original fractional clock and its embedded first-person keys.
    static void legacySword(JsonObject job, Path pack) throws IOException {
        var root = Path.of("").toAbsolutePath();
        while (!Files.exists(root.resolve("settings.gradle"))) root = root.getParent();
        String folder = "data/slop_combat/slop_combat/moveset/";
        Path target = pack.resolve(folder + "sword.json");
        Files.createDirectories(target.getParent());
        Files.copy(
                root.resolve("mods/combat/src/test/resources/" + folder + "sword_legacy.json"),
                target,
                java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        job.addProperty("datapack", pack.toString());
    }

    private List<JsonObject> replay(String inputs, String fixture) throws IOException {
        var job =
                JsonParser.parseString(
                                """
                                {"profile":"slop_combat:sword","inputs":[%s],"speed":1.6,"ticks":55,"fixture":{%s}}
                                """
                                        .formatted(inputs, fixture))
                        .getAsJsonObject();
        legacySword(job, pack);
        return MoveSamples.play(job).stream()
                .map(s -> JsonParser.parseString(s).getAsJsonObject())
                .toList();
    }

    private static final String TAP =
            """
            {"tick":6,"input":"light"}
            """;

    @Test
    void stockDropsTheEarlyTap() throws IOException {
        var lines = replay(TAP + ",{\"tick\":11,\"input\":\"light\"}", "");
        assertEquals(
                List.of("INPUT", "NODE", "STRIKE", "CONTACT", "INPUT", "DONE"),
                lines.stream()
                        .filter(l -> l.has("event"))
                        .map(l -> l.get("event").getAsString())
                        .toList());
        assertEquals(490, lines.stream().filter(l -> l.has("body")).count());
        assertEquals(
                14,
                lines.stream()
                        .filter(l -> l.has("end"))
                        .findFirst()
                        .orElseThrow()
                        .get("end")
                        .getAsDouble());
        assertEquals(
                List.of(true, false),
                lines.stream()
                        .filter(l -> l.has("accepted"))
                        .map(l -> l.get("accepted").getAsBoolean())
                        .toList());
    }

    @Test
    void contactNeedsAReachableTarget() throws IOException {
        var lines = replay(TAP, "");
        var info = lines.getFirst().getAsJsonObject("recording");
        assertEquals("slop_combat:sword", info.get("profile").getAsString());
        assertEquals(200, info.get("frame_rate").getAsInt());
        assertTrue(
                info.has("commit")
                        && info.has("inputs")
                        && info.has("attributes")
                        && info.has("camera"));
        assertTrue(
                lines.stream()
                        .anyMatch(l ->
                                l.has("hurt")
                                        && l.get("t").getAsDouble() > 9
                                        && l.get("t").getAsDouble() < 11));
        for (String fixture : List.of("\"wall\":1.2", "\"step_aside\":7")) {
            var miss = replay(TAP, fixture);
            assertTrue(miss.stream().noneMatch(l -> l.has("hurt")));
            assertTrue(miss.stream().anyMatch(l -> l.toString().contains("\"event\":\"STRIKE\"")));
        }
    }

    @Test
    void fractionalEndAndStop() throws IOException {
        var heavy = replay("{\"tick\":6,\"input\":\"heavy\"}", "");
        assertTrue(
                heavy.stream()
                        .anyMatch(l ->
                                l.has("event")
                                        && l.get("event").getAsString().equals("DONE")
                                        && l.get("t").getAsDouble() == 24.75));
        var stopped = replay(TAP + ",{\"tick\":8,\"input\":\"stop\"}", "");
        assertTrue(stopped.stream().noneMatch(l -> l.has("hurt")));
        assertTrue(
                stopped.stream()
                        .anyMatch(l ->
                                l.has("event") && l.get("event").getAsString().equals("STOPPED")));
    }

    @Test
    void realLinksAndCancellation() throws IOException {
        var lines =
                replay(
                        TAP
                                + """
                                ,{"tick":7,"input":"light"},{"tick":13,"input":"light"},{"tick":15,"input":"roll"}
                                """,
                        "");
        var events = lines.stream().filter(l -> l.has("event")).toList();
        assertTrue(
                events.stream()
                        .anyMatch(l -> l.has("accepted") && !l.get("accepted").getAsBoolean()));
        assertTrue(
                events.stream()
                        .anyMatch(l ->
                                l.get("event").getAsString().equals("NODE")
                                        && l.get("node").getAsString().equals("middle")
                                        && l.get("t").getAsDouble() == 14));
        assertEquals("ROLLED", events.getLast().get("event").getAsString());
        assertEquals(1, lines.stream().filter(l -> l.has("hurt")).count());
    }
}
