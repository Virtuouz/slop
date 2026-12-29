package io.github.virtuouz.slop.bosses.client.move;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.core.api.combat.MoveView;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import net.minecraft.resources.ResourceLocation;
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
                    "long_leap",
                    "leash",
                    "split",
                    "anchor",
                    "phrase",
                    "wrong",
                    "dragged",
                    "quarrel",
                    "raked",
                    "minds_cut",
                    "minds_claw",
                    "harvest",
                    "own_first",
                    "own_answer",
                    "own_measure",
                    "row",
                    "throw",
                    "ring",
                    "shears",
                    "fall",
                    "hang",
                    "hook",
                    "plunge",
                    "pass",
                    "cross",
                    "pendulum",
                    "bows",
                    "halo",
                    "halo_again");

    private static final double BLOCKS = 0.06;

    private static Reader open(String path) {
        return new InputStreamReader(stream(path), StandardCharsets.UTF_8);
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
                                    .collect(Collectors.toMap(of -> of.boneName(), of -> of)));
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

    /** The floor opens at the front of what hurts there. */
    @Test
    void theFurrowsHurtWhereTheyBreakOpen() {
        MoveScene scene = MoveScene.read(open("/assets/slop_bosses/move/aveline/raked.json"));
        JsonObject tracks =
                json("/data/slop_bosses/slop_combat/path/aveline/raked.json")
                        .getAsJsonObject("tracks");
        float units = BossMoves.SHAPES.get("aveline").units();
        for (int i = 0; i < 5; i++) {
            JsonArray keys = tracks.getAsJsonArray("furrow_" + (i + 1));
            for (float[] row : scene.furrows()[i]) {
                double tick = Math.round(row[2] * 4) / 4.0;
                float[] front = path(keys, tick);
                double x = -front[1] + MoveScene.at(scene.step(), 1, tick) / units;
                double z = -front[3] + MoveScene.at(scene.step(), 2, tick) / units;
                double off = Math.hypot(row[0] / units - x, row[1] / units - z);
                // The front starts a little way out, where all of what hurts is already open.
                boolean starts = row[2] - scene.furrows()[i][0][2] < 1.4;
                assertTrue(off < (starts ? 1.6 : 0.4), "furrow " + i + " at " + tick + ": " + off);
            }
        }
    }

    /** What the engine shows: a move, the drawn moment in its ticks, and how far she is in it. */
    private record Shown(int action, double at, double passed) implements MoveView.Shown {
        @Override
        public ResourceLocation move() {
            return SlopBosses.id("aveline/first");
        }

        @Override
        public String node() {
            return "stroke";
        }

        @Override
        public double now(float partialTick) {
            return at;
        }

        @Override
        public double tick(double time) {
            return time;
        }

        @Override
        public double passage(double time) {
            return passed;
        }

        @Override
        public List<MoveView.Blow> blows() {
            return List.of();
        }

        @Override
        public Optional<MoveView.Throw> thrown() {
            return Optional.empty();
        }

        @Override
        public Vec3 at(String track, Vec3 fixed, double time) {
            return fixed;
        }
    }

    /** The engine names the next move a little early, as it begins in the middle of a tick. */
    @Test
    void aMoveThatHasNotBegunIsNotDrawn() {
        BossMoves moves = new BossMoves(BossMoves.SHAPES.get("aveline"));
        MoveScene scene = MoveScene.read(open("/assets/slop_bosses/move/aveline/first.json"));
        moves.model =
                new BossMoves.Model(name -> null, name -> new MoveClip(Map.of()), move -> scene);
        moves.look(new Shown(1, 19, 1), "aveline/", 119, 0);
        moves.look(new Shown(2, -0.4, 1), "aveline/", 119.3, 0.3F);
        assertEquals(1, moves.played().size());
        assertEquals(Double.MAX_VALUE, moves.played().getFirst().end);
        double share = 0.2 / 12;
        moves.look(new Shown(2, 0.2, share * share * (3 - 2 * share)), "aveline/", 119.9, 0.9F);
        assertEquals(2, moves.played().size());
        assertEquals(119.7, moves.played().getFirst().end, 1.0E-6);
        assertEquals(12, moves.played().getLast().takes, 0.01);
    }
}
