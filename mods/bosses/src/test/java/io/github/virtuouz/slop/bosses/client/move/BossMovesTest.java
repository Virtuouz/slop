package io.github.virtuouz.slop.bosses.client.move;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.virtuouz.slop.bosses.SlopBosses;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;
import software.bernie.geckolib.animation.Animation;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.loading.json.typeadapter.KeyFramesAdapter;
import software.bernie.geckolib.loading.object.BakedAnimations;

/** The scythe that players see is the scythe that hurts them. */
class BossMovesTest {
    private static final List<String> MOVES =
            List.of(
                    "first",
                    "answer",
                    "shaft",
                    "reap",
                    "moon",
                    "verdict",
                    "measure",
                    "waltz",
                    "parting",
                    "fullmoon",
                    "leap",
                    "long_leap");

    private static final double BLOCKS = 0.06;

    private static Reader open(String path) {
        return new InputStreamReader(
                stream(path), StandardCharsets.UTF_8);
    }

    private static InputStream stream(String path) {
        var in = BossMovesTest.class.getResourceAsStream(path);
        assertNotNull(in, path + " is missing");
        return in;
    }

    private static JsonObject json(String path) {
        try (Reader in = open(path)) {
            return JsonParser.parseReader(in).getAsJsonObject();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static GeoBone bone(JsonObject geo, String name, GeoBone parent) {
        for (JsonElement each :
                geo.getAsJsonArray("minecraft:geometry")
                        .get(0)
                        .getAsJsonObject()
                        .getAsJsonArray("bones")) {
            JsonObject bone = each.getAsJsonObject();
            if (bone.get("name").getAsString().equals(name)) {
                JsonArray pivot = bone.getAsJsonArray("pivot");
                GeoBone made = new GeoBone(parent, name, false, 0.0, false, false);
                // As GeckoLib reads it.
                made.updatePivot(
                        -pivot.get(0).getAsFloat(),
                        pivot.get(1).getAsFloat(),
                        pivot.get(2).getAsFloat());
                return made;
            }
        }
        throw new AssertionError("no bone " + name);
    }

    /** The path the engine strikes along, straight between its keys. */
    private static float[] path(JsonArray keys, double tick) {
        float[] before = null;
        for (JsonElement each : keys) {
            float[] key = new float[8];
            for (int i = 0; i < 8; i++) {
                key[i] = each.getAsJsonArray().get(i).getAsFloat();
            }
            if (key[0] >= tick) {
                assertTrue(Math.abs(key[0] - tick) < 1.0E-3, "no key at " + tick);
                return key;
            }
            before = key;
        }
        return before;
    }

    @Test
    void theDrawnScytheIsTheOneThatHurts() {
        BakedAnimations animations =
                KeyFramesAdapter.GEO_GSON.fromJson(
                        json("/assets/slop_bosses/animations/entity/aveline.animation.json")
                                .getAsJsonObject("animations"),
                        BakedAnimations.class);
        JsonObject geo = json("/assets/slop_bosses/geo/entity/aveline.geo.json");
        GeoBone root = bone(geo, "root", null);
        List<GeoBone> carriers = List.of(root, bone(geo, "scythe", root));
        BossMoves.Shape shape = BossMoves.SHAPES.get("aveline");
        // The middle of its turning and a point far out on the blade, from the scythe's bone.
        Vector3f middle = new Vector3f(shape.middle());
        for (String move : MOVES) {
            Animation animation = animations.getAnimation("fight_" + move);
            assertNotNull(animation, move);
            MoveClip clip =
                    new MoveClip(
                            Arrays.stream(animation.boneAnimations())
                                    .collect(
                                            Collectors.toMap(
                                                    of -> of.boneName(), of -> of)));
            MoveScene scene =
                    MoveScene.read(open("/assets/slop_bosses/move/aveline/" + move + ".json"));
            JsonObject tracks =
                    json("/data/slop_bosses/slop_combat/path/aveline/" + move + ".json")
                            .getAsJsonObject("tracks");
            JsonArray keys = tracks.getAsJsonArray("main");
            // She stands at 0, 0 and faces south, as the engine counts.
            Played one =
                    new Played(
                            SlopBosses.id("aveline/" + move),
                            0,
                            scene,
                            clip,
                            new Played.Stand(Vec3.ZERO, 0));
            double last = keys.get(keys.size() - 1).getAsJsonArray().get(0).getAsDouble();
            for (double tick = 0; tick <= last; tick += 0.25) {
                float[] at = path(keys, tick);
                Quaternionf turn = new Quaternionf(at[4], at[5], at[6], at[7]);
                Vector3f step = one.stepped(tick).div(shape.units());
                BossMoves.Held held = BossMoves.held(shape, carriers, one, tick);
                for (Vector3f point : List.of(new Vector3f(), new Vector3f(0, 24, -5))) {
                    // As the light does it: a turn that isn't of length 1 would shrink it.
                    Vector3f drawn =
                            new Matrix4f()
                                    .translate(held.at().toVector3f())
                                    .rotate(held.turn())
                                    .scale(1 / shape.units())
                                    .transformPosition(new Vector3f(point));
                    Vector3f from = new Vector3f(point).add(middle).div(shape.units());
                    Vector3f hurts =
                            turn.transform(new Vector3f(-from.x, from.y, -from.z))
                                    .add(at[1] - step.x, at[2], at[3] - step.z);
                    assertEquals(
                            0,
                            drawn.distance(hurts),
                            BLOCKS,
                            move + " at " + tick + ": drawn at " + drawn + ", hurts at " + hurts);
                }
            }
        }
    }
}
