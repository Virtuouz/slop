package io.github.virtuouz.slop.combat.impl.clip;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.combat.impl.move.BladePath;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Support;
import io.github.virtuouz.slop.combat.impl.move.Track;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Map;
import java.util.function.Consumer;
import org.joml.Vector3d;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class SupportBakeTest {
    private static final Path MOD = Path.of(System.getProperty("slop.combat.folder"));
    private static final Path SOURCE = MOD.resolve("src/test/resources/support");
    private static final Path HOLD = SOURCE.resolve("trial/hold.gltf");

    @Test
    void everyExistingClipIsReproducedByteForByte(@org.junit.jupiter.api.io.TempDir Path tmp)
            throws IOException, InterruptedException {
        for (String set : new String[] {"main", "gametest"}) {
            var resources = MOD.resolve("src/" + set + "/resources");
            var drawings = MOD.resolve(set.equals("main") ? "art/clips" : "art/test");
            var files = new java.util.HashMap<>(ClipCompiler.files(drawings, resources));
            if (set.equals("main")) {
                try (var sources = Files.walk(MOD.resolve("art/trial"))) {
                    for (var file : sources.filter(p -> p.endsWith("weapon.json")).toList()) {
                        String kind =
                                JsonParser.parseString(Files.readString(file))
                                        .getAsJsonObject()
                                        .get("item")
                                        .getAsString();
                        Path out = tmp.resolve(kind);
                        // A paired package inserts a second grip after the standard import.
                        Path importer = file.resolveSibling("import_clips.py");
                        if (!Files.isRegularFile(importer))
                            importer = MOD.resolve("art/import_weapon.py");
                        var compiler =
                                new ProcessBuilder(
                                                "python3",
                                                importer.toString(),
                                                file.resolveSibling("game").toString(),
                                                out.toString())
                                        .inheritIO()
                                        .start();
                        assertEquals(0, compiler.waitFor(), file.toString());
                        try (var result = Files.list(out)) {
                            for (var entry :
                                    result.filter(p -> p.toString().endsWith(".clip")).toList()) {
                                var path =
                                        resources
                                                .resolve("assets/slop_combat/slop_combat/clip")
                                                .resolve(kind)
                                                .resolve(entry.getFileName());
                                assertTrue(Files.exists(path), path.toString());
                                files.put(path, Files.readAllBytes(entry));
                            }
                        }
                    }
                }
            }
            try (var assets = Files.walk(resources.resolve("assets"))) {
                var clips = assets.filter(p -> p.toString().endsWith(".clip")).toList();
                assertFalse(clips.isEmpty());
                for (var clip : clips) {
                    assertArrayEquals(Files.readAllBytes(clip), files.get(clip), clip.toString());
                }
            }
        }
    }

    @Test
    void scytheHeelFollowsTheKneeThroughTheRecoil() throws IOException {
        var plant = MOD.resolve("art/trial/scythe/main/plant.gltf");
        var compiled = ClipCompiler.compile(Files.readAllBytes(plant));
        var support = compiled.support().orElseThrow();
        var clip = Clip.read(compiled.clip().orElseThrow().write());
        SupportBake.validate(support, clip, compiled.path());

        // Preserve the sharp recoil regression independently of the current choreography.
        var body = new java.util.HashMap<>(clip.body());
        body.put(
                "knee_l",
                new Track(
                        java.util.List.of(
                                new Track.Key(0, 0, 0, 0, 0, 0, 0, 1),
                                new Track.Key(1.5f, 0, 0, 0, 0, 0, 0, 1),
                                new Track.Key(1.75f, 0, 0, 0, .8f, 0, 0, .6f),
                                new Track.Key(clip.ticks(), 0, 0, 0, .8f, 0, 0, .6f))));
        var recoil = new Clip(body, clip.own());
        var heel = SupportBake.step(support.art(), recoil).feet().get("left_heel");
        assertTrue(heel.keys().stream().anyMatch(key -> key.tick() == 1.625));
    }

    @Test
    void hurtTracksFollowThePackedBodyWithoutChangingTheBlade() throws IOException {
        var base = ClipCompiler.compile(Files.readAllBytes(HOLD));
        var drawing = JsonParser.parseString(Files.readString(HOLD)).getAsJsonObject();
        drawing.getAsJsonObject("extras").addProperty("slop_hurt", true);
        var compiled = ClipCompiler.compile(drawing.toString().getBytes(StandardCharsets.UTF_8));
        var tracks = compiled.path().tracks();
        assertEquals(base.path().tracks().size() + 3, tracks.size());
        base.path().tracks().forEach((name, track) -> assertEquals(track, tracks.get(name)));
        for (double t : new double[] {0, .25, .625, 1}) {
            var hips = compiled.support().orElseThrow().pelvis().at(t).place();
            assertTrue(hips.distance(tracks.get("hurt_pelvis").at(t).place()) < .001);
            var chest = tracks.get("hurt_chest").at(t).place();
            var head = tracks.get("hurt_head").at(t).place();
            assertTrue(hips.y < chest.y && chest.y < head.y);
        }
    }

    @Test
    void thePackedHipRoundTripsInBothHands() throws IOException {
        var compiled = ClipCompiler.compile(Files.readAllBytes(HOLD));
        var clip = Clip.read(compiled.clip().orElseThrow().write());
        var files = ClipCompiler.files(SOURCE, MOD);
        assertEquals(3, files.size());
        var bytes = files.get(MOD.resolve("data/trial/slop_combat/support/hold.json"));
        var json = JsonParser.parseString(new String(bytes, StandardCharsets.UTF_8));
        var support = Support.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
        assertEquals(compiled.support().orElseThrow(), support);
        SupportBake.validate(support, clip, compiled.path());
        var art = support.art();
        assertEquals(.3, art.entries().get("catch"));
        assertFalse(art.entries().containsKey("ring"));
        assertEquals(.7, art.cosmetic().get("ring"));
        assertEquals("main", art.sockets().get(Graph.Side.OFF).track());
        assertEquals(.02, art.strike().get("edge").radius());
        assertEquals(-.8, art.solid().get("shaft").start().get(2));
        for (double t : new double[] {0, .125, .25, .3, .5, .7, 1}) {
            var hip = support.pelvis().at(t).place();
            assertTrue(
                    new Vector3f(2, 12, (float) t - 1).distance(Drawing.place(hip, false)) < 1e-6);
            assertTrue(
                    new Vector3f(-2, 12, (float) t - 1).distance(Drawing.place(hip, true)) < 1e-6);
            var fist = compiled.path().tracks().get("main").at(t).place();
            assertTrue(new Vector3d(-4, 13, 1 - t).mul(Support.PIXEL).distance(fist) < .00001);
            var heel = support.feet().get("right_heel").at(t).place();
            assertEquals(0, heel.y, 1e-6);
            assertEquals(-Support.PIXEL, heel.z + art.root().at(t).place().z, 1e-6);
            assertEquals(
                    4 * Support.PIXEL,
                    support.feet().get("right_toe").at(t).place().z - heel.z,
                    1e-6);
        }
        // Pin the existing renderer's direct interpretation of raw SLCP hips until P2.
        var raw = clip.body().get("hips").at(0).place();
        assertEquals(11.2, Drawing.place(raw, false).y, 1e-5);
    }

    @Test
    void cuesUseClipWindowsAndLeaveThePathAlone() throws IOException {
        var original = ClipCompiler.compile(Files.readAllBytes(HOLD));
        assertTrue(original.support().orElseThrow().art().cues().isEmpty());
        var drawing = JsonParser.parseString(Files.readString(HOLD)).getAsJsonObject();
        var art = drawing.getAsJsonObject("extras").getAsJsonObject("slop_support");
        var cues =
                JsonParser.parseString(
                        """
                        [{"tick":0.25,"at":"shaft","point":0.4,"file":"slop_bosses:morwenna_halo",
                          "strength":0.5,"on":"hit","until":0.75},
                         {"tick":0.5,"at":"ground","file":"pack:other"}]
                        """);
        art.add("cues", cues);
        var compiled = ClipCompiler.compile(drawing.toString().getBytes(StandardCharsets.UTF_8));
        assertEquals(original.path(), compiled.path());
        assertArrayEquals(
                original.clip().orElseThrow().write(), compiled.clip().orElseThrow().write());
        var json = JsonParser.parseString(ClipCompiler.json(compiled.support().orElseThrow()));
        var packed = Support.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow().art().cues();
        var first = packed.getFirst();
        assertEquals(.4, first.point());
        assertEquals(.5, first.strength());
        assertFalse(first.accepts(Support.Trigger.HIT, .24));
        assertFalse(first.accepts(Support.Trigger.TIME, .25));
        assertTrue(first.accepts(Support.Trigger.HIT, .25));
        assertFalse(first.accepts(Support.Trigger.HIT, .75));
        assertFalse(packed.getLast().accepts(Support.Trigger.TIME, .5));
        assertTrue(packed.getLast().accepts(Support.Trigger.GROUND, .5));
        cues.getAsJsonArray().get(1).getAsJsonObject().addProperty("tick", 2);
        refused("cue outside clip", data -> data.add("cues", cues));
    }

    @Test
    void checkBetweenKeysEvenWhenBothEndsFit() throws IOException {
        var compiled = ClipCompiler.compile(Files.readAllBytes(HOLD));
        var clip = Clip.read(compiled.clip().orElseThrow().write());
        var support = compiled.support().orElseThrow();
        var data = JsonParser.parseString(ClipCompiler.json(support)).getAsJsonObject();
        var offsets =
                data.getAsJsonObject("art")
                        .getAsJsonObject("sockets")
                        .getAsJsonObject("off")
                        .getAsJsonArray("offset");
        // Turn the shaft through 90 degrees and compensate at the key. Halfway
        // there the sliding grip cuts the corner and loses the other hand.
        offsets.set(1, JsonParser.parseString("[0.25,0.703125,0,0,0,0,0,1]"));
        var changed = Support.CODEC.parse(JsonOps.INSTANCE, data).getOrThrow();
        var keys = new ArrayList<Track.Key>();
        for (float t = 0; t <= 1; t += .25f) {
            var at = compiled.path().tracks().get("main").at(t);
            var p = at.place();
            var q = at.turn();
            if (t == .25f) q.identity();
            keys.add(
                    new Track.Key(
                            t,
                            (float) p.x,
                            (float) p.y,
                            (float) p.z,
                            (float) q.x,
                            (float) q.y,
                            (float) q.z,
                            (float) q.w));
        }
        var path = new BladePath(Map.of("main", new Track(keys)));
        var error =
                assertThrows(
                        IllegalArgumentException.class,
                        () -> SupportBake.validate(changed, clip, path));
        assertTrue(
                error.getMessage().contains("off grip out of reach at 0.125"), error::getMessage);
    }

    private static void refused(String why, Consumer<JsonObject> change) throws IOException {
        var drawing = JsonParser.parseString(Files.readString(HOLD)).getAsJsonObject();
        change.accept(drawing.getAsJsonObject("extras").getAsJsonObject("slop_support"));
        var error =
                assertThrows(
                        IllegalArgumentException.class,
                        () ->
                                ClipCompiler.compile(
                                        drawing.toString().getBytes(StandardCharsets.UTF_8)));
        assertTrue(error.getMessage().contains(why), error::getMessage);
    }

    @Test
    void rejectImpossibleSecondGripAndBrokenSupport() throws IOException {
        refused("version", art -> art.addProperty("version", 2.5));
        refused(
                "off grip out of reach",
                art ->
                        art.getAsJsonObject("sockets")
                                .getAsJsonObject("off")
                                .getAsJsonArray("offset")
                                .get(2)
                                .getAsJsonArray()
                                .set(3, JsonParser.parseString("-4")));
        refused("missing socket main", art -> art.getAsJsonObject("sockets").remove("main"));
        refused(
                "overlap",
                art ->
                        art.getAsJsonArray("spans")
                                .get(1)
                                .getAsJsonObject()
                                .addProperty("from", .2));
        refused("marker outside", art -> art.getAsJsonObject("entries").addProperty("catch", 2));
        refused(
                "missing track",
                art ->
                        art.getAsJsonObject("solid")
                                .getAsJsonObject("shaft")
                                .addProperty("track", "lost"));
        refused(
                "drifts",
                art ->
                        art.getAsJsonArray("root")
                                .get(1)
                                .getAsJsonArray()
                                .set(1, JsonParser.parseString("1")));
        refused(
                "quarter-tick",
                art ->
                        art.getAsJsonArray("root")
                                .get(1)
                                .getAsJsonArray()
                                .set(7, JsonParser.parseString("2")));
    }
}
