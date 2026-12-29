package io.github.virtuouz.slop.bosses.beast;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import org.joml.Matrix4d;
import org.joml.Vector3d;

/** Where the bones of a model are drawn at a time of a clip, by its files, as GeckoLib does it. */
public final class Drawn {
    private final Map<String, JsonObject> bones = new HashMap<>();
    private final JsonObject clips;

    public Drawn(String model) {
        JsonObject geometry =
                read("geo/entity/" + model + ".geo.json")
                        .getAsJsonArray("minecraft:geometry")
                        .get(0)
                        .getAsJsonObject();
        for (JsonElement bone : geometry.getAsJsonArray("bones")) {
            bones.put(bone.getAsJsonObject().get("name").getAsString(), bone.getAsJsonObject());
        }
        clips =
                read("animations/entity/" + model + ".animation.json")
                        .getAsJsonObject("animations");
    }

    private static JsonObject read(String file) {
        try (Reader reader =
                new InputStreamReader(
                        Drawn.class.getResourceAsStream("/assets/slop_bosses/" + file),
                        StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public double seconds(String clip) {
        return clips.getAsJsonObject(clip).get("animation_length").getAsDouble();
    }

    /** The names of its clips. */
    public Set<String> clips() {
        return clips.keySet();
    }

    /**
     * From the least to the most right, up and ahead of her feet, in blocks, that the boxes of some
     * bones reach.
     */
    public double[] bounds(Predicate<String> which, String clip, double seconds, double scale) {
        double none = Double.POSITIVE_INFINITY;
        double[] all = {none, none, none, -none, -none, -none};
        for (Map.Entry<String, JsonObject> bone : bones.entrySet()) {
            if (!which.test(bone.getKey()) || !bone.getValue().has("cubes")) {
                continue;
            }
            Matrix4d matrix = matrix(bone.getKey(), clip, seconds);
            for (JsonElement element : bone.getValue().getAsJsonArray("cubes")) {
                JsonObject cube = element.getAsJsonObject();
                double[] from = numbers(cube.getAsJsonArray("origin"));
                double[] size = numbers(cube.getAsJsonArray("size"));
                for (int corner = 0; corner < 8; corner++) {
                    Vector3d at =
                            new Vector3d(
                                    -(from[0] + size[0] * (corner & 1)),
                                    from[1] + size[1] * (corner >> 1 & 1),
                                    from[2] + size[2] * (corner >> 2));
                    matrix.transformPosition(own(cube).transformPosition(at));
                    double[] place = {at.x, at.y, -at.z};
                    for (int i = 0; i < 3; i++) {
                        all[i] = Math.min(all[i], place[i] / 16 * scale);
                        all[i + 3] = Math.max(all[i + 3], place[i] / 16 * scale);
                    }
                }
            }
        }
        return all;
    }

    /** How a box is turned within its bone. */
    private static Matrix4d own(JsonObject cube) {
        if (!cube.has("rotation")) {
            return new Matrix4d();
        }
        double[] pivot = numbers(cube.getAsJsonArray("pivot"));
        return turn(new Matrix4d(), pivot, numbers(cube.getAsJsonArray("rotation")))
                .translate(pivot[0], -pivot[1], -pivot[2]);
    }

    /**
     * The middle of a bone's boxes: right, up and ahead of her feet, in blocks. Those that only
     * make the burning rim have negative sizes.
     */
    Vector3d middle(String bone, String clip, double seconds) {
        Vector3d sum = new Vector3d();
        double all = 0;
        for (JsonElement element : bones.get(bone).getAsJsonArray("cubes")) {
            JsonObject cube = element.getAsJsonObject();
            double[] from = numbers(cube.getAsJsonArray("origin"));
            double[] size = numbers(cube.getAsJsonArray("size"));
            double weight = Math.abs(size[0] * size[1] * size[2]);
            Vector3d at =
                    new Vector3d(
                            -(from[0] + size[0] / 2), from[1] + size[1] / 2, from[2] + size[2] / 2);
            own(cube).transformPosition(at);
            sum.add(at.mul(weight));
            all += weight;
        }
        Vector3d at = matrix(bone, clip, seconds).transformPosition(sum.div(all));
        return new Vector3d(at.x / 16, at.y / 16, -at.z / 16);
    }

    /** Center of the widest palm cube. As in a clip preview, no target steers the elbow. */
    public Vector3d palm(String hand, String body, String overlay, double seconds) {
        JsonObject skin = bones.get(hand + "_skin");
        Vector3d at = new Vector3d();
        double width = 0;
        for (JsonElement element : skin.getAsJsonArray("cubes")) {
            JsonObject cube = element.getAsJsonObject();
            double[] from = numbers(cube.getAsJsonArray("origin"));
            double[] size = numbers(cube.getAsJsonArray("size"));
            if (size[0] > width) {
                width = size[0];
                at.set(-(from[0] + size[0] / 2), from[1] + size[1] / 2, from[2] + size[2] / 2);
                own(cube).transformPosition(at);
            }
        }
        matrix(hand + "_skin", body, seconds, overlay).transformPosition(at);
        return at.mul(1.0 / 16, 1.0 / 16, -1.0 / 16);
    }

    /**
     * Rotate the palm about the elbow directly in model space, independently of the local joint
     * angles.
     */
    public Vector3d aimedPalm(String side, String clip, double seconds, Vector3d target) {
        String aim = "aim_" + side;
        Vector3d palm = palm("hand_" + side, clip, clip, seconds).mul(16, 16, -16);
        Vector3d elbow = pivot(aim);
        Vector3d made = pivot(aim + "_at").sub(elbow);
        matrix(aim, clip, seconds, clip).transformPosition(elbow);
        Vector3d wanted = new Vector3d(target).sub(elbow);
        JsonObject moves =
                clips.getAsJsonObject(clip).getAsJsonObject("bones").getAsJsonObject(aim);
        double share = channel(moves, "position", seconds, 0)[1];
        double angle = Math.min(Math.toRadians(55), made.angle(wanted)) * Math.clamp(share, 0, 1);
        Vector3d axis = made.cross(wanted).normalize();
        return palm.sub(elbow)
                .rotateAxis(angle, axis.x, axis.y, axis.z)
                .add(elbow)
                .mul(1.0 / 16, 1.0 / 16, -1.0 / 16);
    }

    private Vector3d pivot(String name) {
        double[] at = numbers(bones.get(name).getAsJsonArray("pivot"));
        return new Vector3d(-at[0], at[1], at[2]);
    }

    private Matrix4d matrix(String name, String clip, double seconds) {
        return matrix(name, clip, seconds, null);
    }

    private Matrix4d matrix(String name, String clip, double seconds, String overlay) {
        JsonObject bone = bones.get(name);
        Matrix4d matrix =
                bone.has("parent")
                        ? matrix(bone.get("parent").getAsString(), clip, seconds, overlay)
                        : new Matrix4d();
        double[] pivot = numbers(bone.getAsJsonArray("pivot"));
        double[] rest =
                bone.has("rotation") ? numbers(bone.getAsJsonArray("rotation")) : new double[3];
        JsonObject moves =
                clips.getAsJsonObject(clip).getAsJsonObject("bones").getAsJsonObject(name);
        if (overlay != null) {
            JsonObject extra =
                    clips.getAsJsonObject(overlay).getAsJsonObject("bones").getAsJsonObject(name);
            if (extra != null && !overlay.equals(clip)) {
                JsonObject layers = new JsonObject();
                if (moves != null) {
                    moves.entrySet().forEach(entry -> layers.add(entry.getKey(), entry.getValue()));
                }
                extra.entrySet().forEach(entry -> layers.add(entry.getKey(), entry.getValue()));
                moves = layers;
            }
            if (name.startsWith("aim_")) {
                moves = null;
            }
        }
        double[] move = channel(moves, "position", seconds, 0);
        double[] turn = channel(moves, "rotation", seconds, 0);
        double[] size = channel(moves, "scale", seconds, 1);
        for (int i = 0; i < 3; i++) {
            turn[i] += rest[i];
        }
        return turn(matrix.translate(-move[0], move[1], move[2]), pivot, turn)
                .scale(size[0], size[1], size[2])
                .translate(pivot[0], -pivot[1], -pivot[2]);
    }

    private static Matrix4d turn(Matrix4d matrix, double[] pivot, double[] angles) {
        return matrix.translate(-pivot[0], pivot[1], pivot[2])
                .rotateZ(Math.toRadians(angles[2]))
                .rotateY(Math.toRadians(-angles[1]))
                .rotateX(Math.toRadians(-angles[0]));
    }

    private static double[] channel(JsonObject moves, String name, double seconds, double none) {
        if (moves == null || !moves.has(name)) {
            return new double[] {none, none, none};
        }
        double before = 0;
        double[] last = null;
        for (Map.Entry<String, JsonElement> key : moves.getAsJsonObject(name).entrySet()) {
            double at = Double.parseDouble(key.getKey());
            double[] value = numbers(key.getValue().getAsJsonObject().getAsJsonArray("vector"));
            if (at >= seconds) {
                if (last == null) {
                    return value;
                }
                double share = (seconds - before) / (at - before);
                for (int i = 0; i < 3; i++) {
                    value[i] = last[i] + (value[i] - last[i]) * share;
                }
                return value;
            }
            before = at;
            last = value;
        }
        return last;
    }

    private static double[] numbers(JsonArray array) {
        double[] all = new double[3];
        for (int i = 0; i < 3; i++) {
            all[i] = array.get(i).getAsDouble();
        }
        return all;
    }
}
