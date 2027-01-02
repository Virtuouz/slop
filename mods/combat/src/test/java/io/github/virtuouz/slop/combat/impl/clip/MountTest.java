package io.github.virtuouz.slop.combat.impl.clip;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class MountTest {
    private static final Path MOD = Path.of(System.getProperty("slop.combat.folder"));
    private static final String ASSETS = "assets/slop_combat/slop_combat/";
    private static final float PIXEL = .9375f / 16;

    @Test
    void bothEndsThroughTheSlide() throws IOException {
        check(MOD.resolve("src/main/resources"), "battle_axe", 1.89F);
        for (var name : new String[] {"lance", "glaive", "spear", "staff", "ultra_greatsword"}) {
            for (var root : new String[] {"src/main/resources", "grip-input"}) {
                var resources = MOD.resolve(root);
                if (Files.isRegularFile(resources.resolve(ASSETS + "clip/" + name + "/main.clip")))
                    check(resources, name, 3);
            }
        }
    }

    private void check(Path folder, String name, float length) throws IOException {
        var socket = MOD.resolve("src/client/resources/" + ASSETS + "mount/" + name + ".json");
        int samples = 0;
        float peak = 0, slide = 0;
        try (var files = Files.list(folder.resolve(ASSETS + "clip/" + name))) {
            for (var file : files.filter(f -> f.toString().endsWith(".clip")).toList()) {
                var clip = Clip.read(Files.readAllBytes(file));
                if (clip.take() == null) continue;
                var json =
                        folder.resolve(
                                "data/slop_combat/slop_combat/path/"
                                        + name
                                        + "/"
                                        + file.getFileName().toString().replace(".clip", ".json"));
                var path =
                        JsonParser.parseString(Files.readString(json))
                                .getAsJsonObject()
                                .getAsJsonObject("tracks")
                                .getAsJsonArray("main");
                float mount =
                        Files.exists(socket)
                                ? JsonParser.parseString(Files.readString(socket))
                                        .getAsJsonObject()
                                        .get("socket")
                                        .getAsFloat()
                                : clip.take().initialMount();
                var raw = new DrawnMotion(DrawnMotion.Layers.RAW);
                for (var key : path) {
                    var row = key.getAsJsonArray();
                    double t = row.get(0).getAsDouble();
                    var server =
                            new Vector3f(
                                    row.get(1).getAsFloat(),
                                    row.get(2).getAsFloat(),
                                    row.get(3).getAsFloat());
                    var turn =
                            new Quaternionf(
                                            row.get(4).getAsFloat(),
                                            row.get(5).getAsFloat(),
                                            row.get(6).getAsFloat(),
                                            row.get(7).getAsFloat())
                                    .normalize();
                    var axis = turn.transform(new Vector3f(0, 0, -1));
                    var pose = clip.take().pose(t, false);
                    var item = clip.take().item(pose, t, false);
                    var delta = raw.pivot(clip.take(), t, false, pose.main(), item, mount);
                    slide = Math.max(slide, delta.length() * PIXEL);
                    var wrist = pose.main().point(new Vector3f(-1, 9, 0));
                    var grip = wrist.add(delta).mul(PIXEL);
                    grip.set(grip.x, 24 * PIXEL - grip.y, -grip.z);
                    var blade = item.main().blade().mul(1, -1, -1);
                    // Compare a full shaft in both directions from the exported pivot.
                    for (float end : new float[] {-length, length})
                        peak =
                                Math.max(
                                        peak,
                                        new Vector3f(grip)
                                                .fma(mount + end, blade)
                                                .distance(new Vector3f(server).fma(end, axis)));
                    samples++;
                }
            }
        }
        System.out.printf(
                java.util.Locale.ROOT,
                "%s %d samples, peak %.4f mm, slide %.4f mm%n",
                name,
                samples,
                peak * 1000,
                slide * 1000);
        assertTrue(samples > 0 && peak <= .02, name + " shaft error " + peak);
    }
}
