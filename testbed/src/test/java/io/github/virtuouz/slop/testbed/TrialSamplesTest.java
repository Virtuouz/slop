package io.github.virtuouz.slop.testbed;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TrialSamplesTest {
    private static JsonObject job(String name, String inputs) {
        var job =
                JsonParser.parseString(
                                """
                                {"profile":"slop_combat_test:%s","version":2,"speed":1.6,"scale":2,"ticks":40,
                                 "fixture":{"distance":0.9},"inputs":[%s]}
                                """
                                        .formatted(name, inputs))
                        .getAsJsonObject();
        var root = Path.of("").toAbsolutePath();
        while (!Files.exists(root.resolve("settings.gradle"))) root = root.getParent();
        var pack = root.resolve("mods/combat/src/gametest/resources");
        job.addProperty("datapack", pack.toString());
        job.addProperty("resourcepack", pack.toString());
        return job;
    }

    private static List<JsonObject> play(JsonObject job) throws IOException {
        return MoveSamples.play(job).stream()
                .map(s -> JsonParser.parseString(s).getAsJsonObject())
                .toList();
    }

    private static List<JsonObject> events(List<JsonObject> lines, String kind) {
        return lines.stream()
                .filter(l -> l.has("event") && l.get("event").getAsString().equals(kind))
                .toList();
    }

    private static String light(int tick, String context) {
        return """
        {"tick":%d,"input":"light","context":"%s"}
        """
                .formatted(tick, context);
    }

    @Test
    void firstEligiblePressSurvivesARepeat() throws IOException {
        var lines =
                play(
                        job(
                                "exits",
                                String.join(
                                        ",",
                                        light(6, "still"),
                                        light(8, "roll"),
                                        light(11, "rising"),
                                        light(12, "back"),
                                        light(18, "forward"))));
        assertEquals(
                List.of("graph way", "outside exit window", "saved", "already saved", "saved"),
                events(lines, "INPUT").stream().map(e -> e.get("reason").getAsString()).toList());
        var choices = events(lines, "DECISION");
        assertEquals(
                List.of("air", "start", "start"),
                choices.stream().map(e -> e.get("entry").getAsString()).toList());
        assertEquals(20.5, choices.getLast().get("t").getAsDouble());
        assertEquals("AUTO", choices.getLast().get("input").getAsString());
        assertEquals(14, choices.getFirst().get("t").getAsDouble());
        assertEquals(.9, events(lines, "NODE").getFirst().get("length").getAsDouble());
    }

    @Test
    void lateAndRefusedExits() throws IOException {
        var late = play(job("exits", light(6, "still") + "," + light(24, "roll")));
        assertEquals("low", events(late, "DECISION").getFirst().get("entry").getAsString());
        var expired = play(job("exits", light(6, "still") + "," + light(25, "sprint")));
        assertEquals(
                List.of("wrath", "flurry", "middle"),
                events(expired, "NODE").stream().map(e -> e.get("node").getAsString()).toList());
        var refused = play(job("exits", light(6, "still") + "," + light(11, "back")));
        assertEquals(
                "exit refused", events(refused, "DECISION").getFirst().get("reason").getAsString());
        assertEquals(1, events(refused, "NODE").size());
    }

    @Test
    void flurryAndRoll() throws IOException {
        var start = light(10, "sprint");
        var full = play(job("exits", start));
        assertEquals(
                List.of(12., 14., 16., 18., 25.),
                events(full, "CONTACT").stream().map(e -> e.get("t").getAsDouble()).toList());
        assertEquals(
                List.of("flurry0", "flurry1", "flurry2", "flurry3", "middle"),
                events(full, "CONTACT").stream().map(e -> e.get("blow").getAsString()).toList());
        var cut = play(job("exits", start + ",{\"tick\":11,\"input\":\"roll\"}"));
        assertEquals(13, events(cut, "ROLLED").getFirst().get("t").getAsDouble());
        assertEquals(1, events(cut, "CONTACT").size());
    }

    @Test
    void travelStopsAtTheWall() throws IOException {
        var job = job("motion", light(6, "forward") + "," + light(11, "falling"));
        var fixture = job.getAsJsonObject("fixture");
        fixture.addProperty("distance", 4);
        var free = play(job);
        assertEquals(.75, free.getLast().getAsJsonArray("at").get(2).getAsDouble());
        assertEquals("low", events(free, "DECISION").getFirst().get("entry").getAsString());
        fixture.addProperty("wall", .6);
        assertEquals(.3, play(job).getLast().getAsJsonArray("at").get(2).getAsDouble());
    }

    @Test
    void resolvedTrimReplacesTheStepAndJumpIsSpentOnce() throws IOException {
        var job = job("motion", light(6, "forward") + "," + light(11, "landed crouch"));
        var fixture = job.getAsJsonObject("fixture");
        fixture.addProperty("distance", 8);
        fixture.add("trim_scale", JsonParser.parseString("{\"1\":2}"));
        fixture.add("rise", JsonParser.parseString("{\"7\":0.4,\"8\":-0.4}"));
        var lines = play(job);
        assertEquals(1.5, lines.getLast().getAsJsonArray("at").get(2).getAsDouble());
        assertEquals(
                .4,
                lines.stream()
                        .filter(l -> l.has("at"))
                        .mapToDouble(l -> l.getAsJsonArray("at").get(1).getAsDouble())
                        .max()
                        .orElseThrow());
        assertTrue(
                events(lines, "DECISION")
                        .getFirst()
                        .getAsJsonArray("facts")
                        .contains(JsonParser.parseString("\"LANDED\"")));
        fixture.add("trim_scale", JsonParser.parseString("{\"1\":8}"));
        assertThrows(IllegalArgumentException.class, () -> play(job));
    }

    @Test
    void heldSideTakesTheBoundHeavy() throws IOException {
        var lines =
                play(
                        job(
                                "exits",
                                light(6, "still")
                                        + ",{\"tick\":11,\"input\":\"heavy\",\"context\":\"side\"}"));
        assertEquals("loaded", events(lines, "DECISION").getFirst().get("entry").getAsString());
        assertEquals("shoulder", events(lines, "NODE").getLast().get("node").getAsString());
    }

    @Test
    void wrongGraphIsRejectedBySource(@TempDir Path pack) throws IOException {
        var job = job("exits", light(6, "still"));
        var data =
                Path.of(job.get("datapack").getAsString())
                        .resolve("data/slop_combat_test/slop_combat");
        Path file = pack.resolve("data/slop_combat/slop_combat/profile/sword.json");
        Files.createDirectories(file.getParent());
        Files.copy(data.resolve("profile/exits.json"), file);
        job.addProperty("profile", "slop_combat:sword");
        job.addProperty("datapack", pack.toString());
        Files.createDirectories(pack.resolve("data/slop_combat_test/slop_combat/manifest"));
        Files.copy(
                data.resolve("manifest/exits.json"),
                pack.resolve("data/slop_combat_test/slop_combat/manifest/exits.json"));
        var error = assertThrows(RuntimeException.class, () -> play(job));
        assertTrue(error.getMessage().contains("rules.nodes"), error::getMessage);
    }

    @Test
    void badCompanionCannotSelectLegacy(@TempDir Path pack) throws IOException {
        var job = job("exits", light(6, "still"));
        job.addProperty("profile", "slop_combat:sword");
        job.addProperty("datapack", pack.toString());
        assertThrows(IllegalArgumentException.class, () -> play(job));
        job.remove("version");
        var file = pack.resolve("data/slop_combat/slop_combat/profile/sword.json");
        Files.createDirectories(file.getParent());
        Files.writeString(file, "{\"version\":2}");
        var error = assertThrows(RuntimeException.class, () -> play(job));
        assertTrue(error.getMessage().contains("sword.json"), error::getMessage);
    }
}
