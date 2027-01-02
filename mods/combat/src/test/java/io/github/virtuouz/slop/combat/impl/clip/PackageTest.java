package io.github.virtuouz.slop.combat.impl.clip;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.combat.impl.move.BladePath;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Plan;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import net.minecraft.resources.ResourceLocation;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

class PackageTest {
    private static final Path MOD = Path.of(System.getProperty("slop.combat.folder"));
    private static final Path RESOURCE = MOD.resolve("src/main/resources");
    private static final Path DATA = RESOURCE.resolve("data/slop_combat/slop_combat");

    @Test
    void installedPackages(@org.junit.jupiter.api.io.TempDir Path tmp)
            throws IOException, InterruptedException {
        try (var files = Files.walk(MOD.resolve("art/trial"))) {
            for (var config : files.filter(p -> p.endsWith("weapon.json")).toList()) {
                var folder = config.getParent().resolve("game");
                var archive = folder.resolve("drawings.tar.xz");
                if (Files.isRegularFile(archive)) {
                    // Read the original samples independently of the clip importer.
                    folder = Files.createTempDirectory(tmp, "drawings");
                    var unpack =
                            new ProcessBuilder(
                                            "python3",
                                            "-c",
                                            """
                                            import pathlib, sys, tarfile
                                            with tarfile.open(sys.argv[1], 'r|xz') as bundle:
                                                for entry in bundle:
                                                    if entry.isfile() and entry.name.endswith('.json'):
                                                        dest = pathlib.Path(sys.argv[2], pathlib.Path(entry.name).name)
                                                        dest.write_bytes(bundle.extractfile(entry).read())
                                            """,
                                            archive.toString(),
                                            folder.toString())
                                    .inheritIO()
                                    .start();
                    assertEquals(0, unpack.waitFor(), archive.toString());
                }
                var binding = JsonParser.parseString(Files.readString(config)).getAsJsonObject();
                var kind = binding.get("item").getAsString();
                var paths = new HashMap<ResourceLocation, BladePath>();
                var source = JsonParser.parseString(Files.readString(folder.resolve("moves.json")));
                var moves = source.isJsonArray() ? source : source.getAsJsonObject().get("moves");
                Iterable<com.google.gson.JsonElement> entries =
                        moves.isJsonArray()
                                ? moves.getAsJsonArray()
                                : moves.getAsJsonObject().asMap().values();
                for (var entry : entries) {
                    var move = entry.getAsJsonObject();
                    String name = move.get("name").getAsString();
                    String id = kind + "/" + name.toLowerCase(java.util.Locale.ROOT);
                    var clip =
                            Clip.read(
                                    Files.readAllBytes(
                                            RESOURCE.resolve(
                                                    "assets/slop_combat/slop_combat/clip/"
                                                            + id
                                                            + ".clip")));
                    var path =
                            BladePath.CODEC
                                    .parse(
                                            JsonOps.INSTANCE,
                                            JsonParser.parseString(
                                                    Files.readString(
                                                            DATA.resolve("path/" + id + ".json"))))
                                    .getOrThrow();
                    paths.put(ResourceLocation.fromNamespaceAndPath("slop_combat", id), path);
                    assertEquals(clip.ticks(), path.ticks());
                    var file = move.get(move.has("file") ? "file" : "world");
                    oracle(
                            folder.resolve(
                                    file == null ? name + ".world.json" : file.getAsString()),
                            clip,
                            binding.has("face_origin")
                                    && binding.getAsJsonArray("face_origin")
                                            .contains(move.get("name")));
                }
                try (var graphs = Files.list(DATA.resolve("graph/" + kind))) {
                    for (var file : graphs.toList()) {
                        var graph =
                                Graph.CODEC
                                        .parse(
                                                JsonOps.INSTANCE,
                                                JsonParser.parseString(Files.readString(file)))
                                        .getOrThrow();
                        Plan.of(ResourceLocation.withDefaultNamespace(kind), graph, paths::get)
                                .getOrThrow();
                    }
                }
            }
        }
    }

    // Compare game-decoded samples with the authoring export, independent of the importer.
    private static void oracle(Path world, Clip clip, boolean orbit) throws IOException {
        var frames = JsonParser.parseString(Files.readString(world)).getAsJsonArray();
        assertEquals(frames.size(), 1 + (int) (clip.ticks() * 4));
        var hips = frames.get(0).getAsJsonObject().getAsJsonObject("tracks").getAsJsonArray("hips");
        // Rotate decoded positions back to the original Blender reference frame.
        double yaw = orbit ? Math.atan2(hips.get(0).getAsDouble(), hips.get(1).getAsDouble()) : 0;
        double mm = 0;
        double degrees = 0;
        for (var frame : frames) {
            var row = frame.getAsJsonObject();
            double t = row.get("tick").getAsDouble();
            var tracks = row.getAsJsonObject("tracks");
            var root = tracks.getAsJsonArray("hips");
            String keys =
                    "hips waist chest head arm.r elbow.r wrist.r leg.r knee.r ankle.r toe.r "
                            + "arm.l elbow.l wrist.l leg.l knee.l ankle.l toe.l "
                            + (tracks.has("hammer") ? "hammer" : "butt");
            int index = 0;
            for (var name : keys.split(" ")) {
                var a = tracks.getAsJsonArray(name);
                var p =
                        new Vector3d(
                                a.get(0).getAsDouble() - root.get(0).getAsDouble(),
                                a.get(2).getAsDouble(),
                                root.get(1).getAsDouble() - a.get(1).getAsDouble());
                var q =
                        new Quaterniond(
                                        a.get(4).getAsDouble(),
                                        -a.get(6).getAsDouble(),
                                        a.get(5).getAsDouble(),
                                        a.get(3).getAsDouble())
                                .normalize();
                if (index == 18) q.rotateX(Math.PI / 2);
                var actual = new Quaterniond(clip.take().turn(index, t, false)).normalize();
                actual.premul(new Quaterniond().rotationY(yaw));
                var decoded = new Vector3d(clip.take().position(index, t, false)).rotateY(-yaw);
                mm = Math.max(mm, 1000 * p.distance(decoded));
                degrees =
                        Math.max(
                                degrees,
                                Math.toDegrees(
                                        2 * Math.acos(Math.min(1, Math.abs(q.dot(actual))))));
                index++;
            }
        }
        System.out.printf(
                java.util.Locale.ROOT, "%s peak %.4f mm %.4f degrees%n", world, mm, degrees);
        assertTrue(mm <= 10 && degrees <= 2, world.toString());
    }
}
