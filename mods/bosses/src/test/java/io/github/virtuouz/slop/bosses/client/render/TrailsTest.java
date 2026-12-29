package io.github.virtuouz.slop.bosses.client.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.Reader;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import software.bernie.geckolib.cache.object.GeoBone;

/** What the files say trails is there in the models, or nothing of it would. */
class TrailsTest {
    private static Path assets(String folder) throws URISyntaxException {
        return Path.of(TrailsTest.class.getResource("/assets/slop_bosses/" + folder).toURI());
    }

    @TestFactory
    Stream<DynamicTest> theirBonesAreInTheModels() throws IOException, URISyntaxException {
        List<Path> files;
        try (Stream<Path> all = Files.list(assets("trails"))) {
            files = all.toList();
        }
        return files.stream()
                .map(file ->
                        DynamicTest.dynamicTest(file.getFileName().toString(), () -> check(file)));
    }

    private static void check(Path file) throws IOException, URISyntaxException {
        Map<String, String> parents = new HashMap<>();
        String model = file.getFileName().toString().replace(".json", ".geo.json");
        try (Reader reader = Files.newBufferedReader(assets("geo/entity/" + model))) {
            JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
            for (JsonElement geometry : json.getAsJsonArray("minecraft:geometry")) {
                for (JsonElement bone : geometry.getAsJsonObject().getAsJsonArray("bones")) {
                    JsonObject b = bone.getAsJsonObject();
                    String parent = b.has("parent") ? b.get("parent").getAsString() : "";
                    parents.put(b.get("name").getAsString(), parent);
                }
            }
        }
        try (Reader reader = Files.newBufferedReader(file)) {
            Trails trails = Trails.read(reader);
            for (Trails.Limb limb : trails.body()) {
                assertTrue(parents.containsKey(limb.from()), limb.from());
                assertTrue(parents.containsKey(limb.to()), limb.to());
            }
            for (Trails.Chains kind : trails.chains()) {
                for (List<String> chain : kind.bones()) {
                    assertTrue(parents.containsKey(chain.getFirst()), chain.getFirst());
                    for (int i = 1; i < chain.size(); i++) {
                        assertEquals(chain.get(i - 1), parents.get(chain.get(i)), chain.get(i));
                    }
                }
            }
            for (Trails.Floating kind : trails.floating()) {
                kind.bones().forEach(bone -> assertTrue(parents.containsKey(bone), bone));
            }
        }
    }

    /** Bones without boxes, as the model has them. */
    private static Map<String, GeoBone> model(String name) throws Exception {
        Map<String, GeoBone> bones = new HashMap<>();
        try (Reader reader = Files.newBufferedReader(assets("geo/entity/" + name + ".geo.json"))) {
            JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
            for (JsonElement geometry : json.getAsJsonArray("minecraft:geometry")) {
                for (JsonElement element : geometry.getAsJsonObject().getAsJsonArray("bones")) {
                    JsonObject b = element.getAsJsonObject();
                    GeoBone parent =
                            b.has("parent") ? bones.get(b.get("parent").getAsString()) : null;
                    GeoBone bone =
                            new GeoBone(
                                    parent, b.get("name").getAsString(), false, 0.0, false, false);
                    // GeckoLib counts x the other way round.
                    bone.setPivotX(-b.getAsJsonArray("pivot").get(0).getAsFloat());
                    bone.setPivotY(b.getAsJsonArray("pivot").get(1).getAsFloat());
                    bone.setPivotZ(b.getAsJsonArray("pivot").get(2).getAsFloat());
                    bones.put(bone.getName(), bone);
                }
            }
        }
        return bones;
    }

    private static Vector3f place(GeoBone bone, Matrix4f world, Vec3 at) {
        return new Matrix4f(world)
                .mul(Aim.carried(bone))
                .transformPosition(
                        new Vector3f(bone.getPivotX(), bone.getPivotY(), bone.getPivotZ()))
                .add(at.toVector3f());
    }

    /** She stands turned aside, then races off to the east. */
    @Test
    void whatTrailsIsBehindInTheWorld() throws Exception {
        Map<String, GeoBone> model = model("aveline");
        Trails trails;
        try (Reader reader = Files.newBufferedReader(assets("trails/aveline.json"))) {
            trails = Trails.read(reader).at(3);
        }
        Trailing trailing = new Trailing();
        assertTrue(trailing.begin(trails, 3, model::get));
        Matrix4f world = new Matrix4f().rotateY(0.7F).scale(0.3175F / 16);
        List<String> late = List.of("s3_ash_shoulder_left", "s3_ash_hip_side_r", "tail_left_tip");
        for (int i = 0; i <= 90; i++) {
            // What was drawn is not what the next animation begins from.
            model.values()
                    .forEach(bone -> {
                        bone.updateRotation(0, 0, 0);
                        bone.updatePosition(0, 0, 0);
                    });
            Vec3 at = new Vec3(Math.max(0, i - 60) * 0.2, 0, 0);
            Map<String, Vector3f> made = new HashMap<>();
            late.forEach(name -> made.put(name, place(model.get(name), world, at)));
            trailing.bend(world, at, false, i / 60.0, 1);
            for (String name : late) {
                Vector3f off = place(model.get(name), world, at).sub(made.get(name));
                if (i <= 60) {
                    assertEquals(0, off.length(), 0.001F, name);
                } else if (i == 75) {
                    assertTrue(off.x < -0.2 && Math.abs(off.x) > Math.abs(off.z), name + off);
                }
            }
        }
    }
}
