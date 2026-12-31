package io.github.virtuouz.slop.combat.impl.clip;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.combat.impl.move.BladePath;
import io.github.virtuouz.slop.combat.impl.move.Track;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

class ClipCompilerTest {
    // The build passes it on: tests run in a folder of their own.
    private static final Path MOD = Path.of(System.getProperty("slop.combat.folder"));
    private static final Path CROSS = MOD.resolve("art/test/slop_combat_test/cross.gltf");

    @Test
    void longDenseClipsSurvivePacking() {
        var keys =
                java.util.stream.IntStream.rangeClosed(0, 8000)
                        .mapToObj(i -> new Track.Key(i / 4f, 0, 0, 0, 0, 0, 0, 1))
                        .toList();
        var track = Track.checked(new Track(keys)).getOrThrow();
        var body = new java.util.HashMap<String, Track>();
        Clip.BODY.forEach(joint -> body.put(joint, track));
        var read = Clip.read(new Clip(body, java.util.Map.of()).write());
        assertEquals(2000, read.ticks());
        assertEquals(keys, read.body().get("hips").keys());
    }

    private static byte[] drawn(String from, String to) throws IOException {
        String text = Files.readString(CROSS);
        assertTrue(text.contains(from), "The drawing has no " + from);
        return text.replace(from, to).getBytes(StandardCharsets.UTF_8);
    }

    private static void refused(String from, String to, String why) throws IOException {
        byte[] file = drawn(from, to);
        var error =
                assertThrows(IllegalArgumentException.class, () -> ClipCompiler.compile(file), to);
        assertTrue(error.getMessage().contains(why), error.getMessage() + " lacks: " + why);
    }

    @Test
    void theGamesFilesAreWhatTheDrawingsCompileTo() throws IOException {
        for (String[] folders :
                new String[][] {
                    {"art/test", "src/gametest/resources"}, {"art/clips", "src/main/resources"}
                }) {
            Path drawings = MOD.resolve(folders[0]);
            if (!Files.exists(drawings)) {
                continue;
            }
            for (var file : ClipCompiler.files(drawings, MOD.resolve(folders[1])).entrySet()) {
                assertTrue(Files.exists(file.getKey()), "Run compileClips: no " + file.getKey());
                assertArrayEquals(
                        file.getValue(),
                        Files.readAllBytes(file.getKey()),
                        "Run compileClips: outdated " + file.getKey());
            }
        }
    }

    @Test
    void stockCutsLeadWithAnEdgeAtPeakSpeed() throws IOException {
        BladePath sword = stockBlade("sword");
        checkEdge(sword, 3.25, 5);
        checkEdge(sword, 11.25, 13);
        checkEdge(sword, 28.25, 30);
        checkEdge(sword, 63.25, 65);
        checkEdge(stockBlade("passing_cut"), 6.75, 9);
    }

    private static BladePath stockBlade(String name) throws IOException {
        Path file = MOD.resolve("art/clips/slop_combat/" + name + ".gltf");
        return ClipCompiler.compile(Files.readAllBytes(file)).path();
    }

    private static Vector3d tip(Track track, double tick) {
        Track.Pose pose = track.at(tick);
        return pose.turn().transform(new Vector3d(0, 0, 0.9)).add(pose.place());
    }

    // In the blade's frame, Y cuts and X slaps. Ignore motion along the blade.
    private static void checkEdge(BladePath path, double first, double last) {
        Track track = path.tracks().get("main");
        Track roll = path.tracks().get("main_roll");
        double peak = 0;
        double error = 90;
        for (double t = first; t <= last; t += 0.25) {
            Vector3d motion = tip(track, t + 0.25).sub(tip(track, t - 0.25));
            track.at(t).turn().rotateZ(Drawing.roll(roll, t)).transformInverse(motion);
            double speed = Math.hypot(motion.x, motion.y);
            double angle = Math.toDegrees(Math.atan2(Math.abs(motion.x), Math.abs(motion.y)));
            assertTrue(angle < 10, "At " + t + " the edge is off by " + angle + " degrees");
            if (speed > peak) {
                peak = speed;
                error = angle;
            }
        }
        assertTrue(error < 5, "Cut from " + first + " misses the edge by " + error + " degrees");
    }

    @Test
    void bladesSitInTheFistsAndPointAsDrawn() throws IOException {
        BladePath path = ClipCompiler.compile(Files.readAllBytes(CROSS)).path();
        assertEquals(20, path.ticks());
        // In the middle of its cut the right hand is in front of the body and its blade straight
        // ahead, a little up. The left one follows six ticks later as its mirror image.
        for (var hand : new Object[][] {{"main", 3.0, -1}, {"off", 9.0, 1}}) {
            Track.Pose pose = path.tracks().get((String) hand[0]).at((double) hand[1]);
            Vector3d blade = pose.turn().transform(new Vector3d(0, 0, 1));
            // Worked out from art/test/cross.py by itself.
            Vector3d drawn = new Vector3d(-0.182 * (int) hand[2], 0.261, 0.948);
            assertTrue(blade.distance(drawn) < 0.005, hand[0] + " points to " + blade);
            assertEquals((int) hand[2], Math.signum(pose.place().x), "" + pose.place());
        }
        // The same by hand, with limbs that bend at a point: 9 pixels of arm from the shoulder.
        Vector3d fist = path.tracks().get("main").at(3).place();
        assertTrue(fist.distance(new Vector3d(-0.502, 0.875, 0.327)) < 0.01, "" + fist);
    }

    @Test
    void leavingOutKeysChangesNothingToSee() throws IOException {
        byte[] file = Files.readAllBytes(CROSS);
        BladePath path = ClipCompiler.compile(file).path();
        var body = Gltf.read(file).getFirst().nodes();
        var blade = body.get("blade_r");
        Track main = path.tracks().get("main");
        assertTrue(main.keys().size() < blade.size(), "No key was left out");
        for (int i = 0; i < blade.size(); i++) {
            Quaterniond drawn = blade.get(i).turn().rotateY(Math.PI);
            double off = Math.abs(drawn.dot(main.at(blade.get(i).tick()).turn()));
            assertTrue(2 * Math.acos(Math.min(1, off)) < Math.toRadians(0.2), "Key " + i);
        }
    }

    @Test
    void aWristTurnsWithoutMovingTheBladePath() throws IOException {
        var source = JsonParser.parseString(Files.readString(CROSS)).getAsJsonObject();
        var nodes = source.getAsJsonArray("nodes");
        var channels =
                source.getAsJsonArray("animations")
                        .get(0)
                        .getAsJsonObject()
                        .getAsJsonArray("channels");
        var rotation = channels.get(1).getAsJsonObject().deepCopy();
        rotation.getAsJsonObject("target").addProperty("node", nodes.size());
        nodes.add(JsonParser.parseString("{\"name\":\"wrist_r\"}"));
        channels.add(rotation);
        var compiled = ClipCompiler.compile(source.toString().getBytes(StandardCharsets.UTF_8));
        assertEquals(ClipCompiler.compile(Files.readAllBytes(CROSS)).path(), compiled.path());
        var clip = Clip.read(compiled.clip().orElseThrow().write());
        var right = Drawing.body(clip, compiled.path(), 2, false).solve(1, false, true);
        var left = Drawing.body(clip, compiled.path(), 2, true).solve(-1, true, true);
        var q = right.main().bend().wrist();
        var mirrored = left.main().bend().wrist();
        assertEquals(q.x, mirrored.x);
        assertEquals(-q.y, mirrored.y);
        assertEquals(-q.z, mirrored.z);
        assertEquals(.5F, left.main().bend().aside());
        assertTrue(left.other().bend().wrist() == null);
    }

    @Test
    void aClipComesBackFromItsFile() throws IOException {
        Clip clip = ClipCompiler.compile(Files.readAllBytes(CROSS)).clip().orElseThrow();
        byte[] file = clip.write();
        Clip read = Clip.read(file);
        assertArrayEquals(file, read.write());
        for (String joint : Clip.BODY) {
            for (double tick = 0; tick <= 20; tick += 0.5) {
                Track.Pose a = clip.body().get(joint).at(tick);
                Track.Pose b = read.body().get(joint).at(tick);
                assertTrue(a.place().distance(b.place()) < 0.001, joint);
                assertTrue(Math.abs(a.turn().dot(b.turn())) > 0.99999, joint);
            }
        }
        assertThrows(IllegalArgumentException.class, () -> Clip.read(new byte[] {1, 2, 3, 4, 5}));
        assertThrows(
                IllegalArgumentException.class,
                () -> Clip.read(Arrays.copyOf(file, file.length - 1)));
        assertThrows(
                IllegalArgumentException.class,
                () -> Clip.read(Arrays.copyOf(file, file.length + 1)));
    }

    @Test
    void anOwnViewAndFreeTracksAreTaken() throws IOException {
        // Any four joints will do as a stage, and any other one as a thing of its own.
        String nodes = "[{\"name\":\"hips\"}";
        String file = new String(drawn(nodes, nodes), StandardCharsets.UTF_8);
        var json = JsonParser.parseString(file).getAsJsonObject();
        var animations = json.getAsJsonArray("animations");
        var own = animations.get(0).deepCopy().getAsJsonObject();
        own.addProperty("name", "own");
        var channels = own.getAsJsonArray("channels");
        while (channels.size() > 4) {
            channels.remove(4);
        }
        channels.remove(0);
        var again = channels.get(0).deepCopy().getAsJsonObject();
        channels.add(again);
        String[] stage = {"hand_r", "elbow_r", "hand_l", "elbow_l"};
        for (int i = 0; i < stage.length; i++) {
            var node = new com.google.gson.JsonObject();
            node.addProperty("name", stage[i]);
            json.getAsJsonArray("nodes").add(node);
            channels.get(i)
                    .getAsJsonObject()
                    .getAsJsonObject("target")
                    .addProperty("node", json.getAsJsonArray("nodes").size() - 1);
        }
        animations.add(own);
        var compiled = ClipCompiler.compile(json.toString().getBytes(StandardCharsets.UTF_8));
        assertEquals(4, compiled.clip().orElseThrow().own().size());
        assertEquals(4, Clip.read(compiled.clip().get().write()).own().size(), "Lost in the file");

        String free = file.replace("\"name\":\"blade_r\"", "\"name\":\"track_claw\"");
        BladePath path = ClipCompiler.compile(free.getBytes(StandardCharsets.UTF_8)).path();
        assertEquals(java.util.Set.of("claw", "off"), path.tracks().keySet());
    }

    @Test
    void thePathsFileIsTheFormatOfPaths() throws IOException {
        BladePath path = ClipCompiler.compile(Files.readAllBytes(CROSS)).path();
        BladePath read =
                BladePath.CODEC
                        .parse(JsonOps.INSTANCE, JsonParser.parseString(ClipCompiler.json(path)))
                        .getOrThrow();
        assertEquals(path, read);
    }

    @Test
    void brokenDrawingsAreRefusedWithAReason() throws IOException {
        refused("\"version\":\"2.0\"", "\"version\":\"1.0\"", "expected glTF 2.0");
        refused("data:application/octet-stream;base64,", "cross.bin?", "inside the file");
        refused("\"name\":\"chest\"", "\"name\":\"torso\"", "unexpected node torso");
        refused("\"name\":\"head\"", "\"name\":\"chest\"", "two rotation tracks on chest");
        refused("\"LINEAR\"", "\"CUBICSPLINE\"", "linear keys");
        refused("\"count\":81", "\"count\":2000000000", "outside the buffer");
        refused("{\"name\":\"head\"}", "{\"name\":\"head\",\"children\":[1]}", "no children");
        refused("\"animations\"", "\"animation\"", "has no animations");
        assertThrows(
                IllegalArgumentException.class,
                () -> ClipCompiler.compile("not even json {".getBytes(StandardCharsets.UTF_8)));
    }
}
