package io.github.virtuouz.slop.vigils.client.fire;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.virtuouz.slop.vigils.fire.Stance;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The hooded figure: its faces, where its limbs are in each stance and between them, and how the
 * fire shines on it. {@code art/scripts/export.mjs} works all of it out beforehand.
 */
public final class Keeper {
    private static final Keeper ONE = read();

    /** Where the foot of the fire is, in blocks from the middle of the floor. */
    public final Vector3f fire;

    /** All faces. */
    final List<Face> faces;

    private final Map<Stance, Map<Stance, Matrix4f[][]>> moves;
    private final Map<Stance, float[]> coals = new EnumMap<>(Stance.class);

    /**
     * A face in the place it has on its limb.
     *
     * @param corners four times x, y, z, as they are before the limb moves
     * @param uv four times u, v, in pixels of the picture
     * @param embers the same for the picture of the coals, or null if it isn't ash
     * @param colors the light on the four corners in each stance, 0xRRGGBB
     */
    record Face(int limb, float[] corners, float[] uv, float[] embers, int[][] colors) {
        /** Where a corner is once the limb has moved. */
        void corner(Matrix4f moved, int i, Vector3f at) {
            at.set(corners[i * 3], corners[i * 3 + 1], corners[i * 3 + 2]);
            moved.transformPosition(at);
        }
    }

    private Keeper(Vector3f fire, List<Face> faces, Map<Stance, Map<Stance, Matrix4f[][]>> moves) {
        this.fire = fire;
        this.faces = faces;
        this.moves = moves;
        for (Stance stance : Stance.values()) {
            coals.put(stance, coals(limbs(stance, stance, 1)));
        }
    }

    public static Keeper get() {
        return ONE;
    }

    /** Where the limbs are, in blocks from the middle of the floor. */
    Matrix4f[] limbs(Stance from, Stance to, float done) {
        if (from == to) {
            Stance other = to == Stance.OPEN ? Stance.CLOSED : Stance.OPEN;
            return moves.get(other).get(to)[steps()];
        }
        Matrix4f[][] move = moves.get(from).get(to);
        float at = Math.clamp(done, 0, 1) * steps();
        int step = Math.min((int) at, steps() - 1);
        Matrix4f[] limbs = new Matrix4f[move[step].length];
        for (int i = 0; i < limbs.length; i++) {
            limbs[i] = new Matrix4f(move[step][i]).lerp(move[step + 1][i], at - step);
        }
        return limbs;
    }

    /** The corners of all coals at rest: x, y, z, u and v of each. */
    float[] coals(Stance stance) {
        return coals.get(stance);
    }

    /** The same with the limbs anywhere. They lie a hair over the ash, a part of the land. */
    float[] coals(Matrix4f[] limbs) {
        List<Face> hot = faces.stream().filter(face -> face.embers != null).toList();
        float[] all = new float[hot.size() * 20];
        Vector3f a = new Vector3f();
        Vector3f b = new Vector3f();
        Vector3f c = new Vector3f();
        Vector3f at = new Vector3f();
        int next = 0;
        for (Face face : hot) {
            Matrix4f limb = limbs[face.limb];
            face.corner(limb, 0, a);
            face.corner(limb, 1, b);
            face.corner(limb, 2, c);
            Vector3f over = b.sub(a).cross(c.sub(a)).normalize(0.004F);
            for (int i = 0; i < 4; i++) {
                face.corner(limb, i, at);
                all[next++] = at.x + over.x;
                all[next++] = at.y + over.y;
                all[next++] = at.z + over.z;
                all[next++] = (FlamePicture.COALS_X + face.embers[i * 2]) / FlamePicture.WIDTH;
                all[next++] = face.embers[i * 2 + 1] / FlamePicture.HEIGHT;
            }
        }
        return all;
    }

    private int steps() {
        return moves.get(Stance.OPEN).get(Stance.OUT).length - 1;
    }

    private static Keeper read() {
        String file = "/assets/slop_vigils/vigil/keeper.json";
        try (InputStream in = Keeper.class.getResourceAsStream(file)) {
            if (in == null) {
                throw new IllegalStateException("The mod is broken: " + file + " is missing");
            }
            return parse(
                    JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8))
                            .getAsJsonObject());
        } catch (IOException e) {
            throw new IllegalStateException("Could not read " + file, e);
        }
    }

    private static Keeper parse(JsonObject all) {
        float scale = all.get("scale").getAsFloat() / 16;
        float[] fire = numbers(all.getAsJsonArray("fire"));
        List<Face> faces = new ArrayList<>();
        for (var entry : all.getAsJsonArray("quads")) {
            JsonObject face = entry.getAsJsonObject();
            float[] uv = numbers(face.getAsJsonArray("t"));
            float[] embers = null;
            if (face.has("e")) {
                float[] off = numbers(face.getAsJsonArray("e"));
                embers = new float[8];
                for (int i = 0; i < 8; i++) {
                    embers[i] = uv[i] + off[i % 2];
                }
            }
            int[][] colors = {
                colors(face.get("open").getAsString()),
                colors(face.get("closed").getAsString()),
                colors(face.get("out").getAsString())
            };
            faces.add(
                    new Face(
                            face.get("b").getAsInt(),
                            numbers(face.getAsJsonArray("p")),
                            uv,
                            embers,
                            colors));
        }
        Map<Stance, Map<Stance, Matrix4f[][]>> moves = new EnumMap<>(Stance.class);
        JsonObject drawn = all.getAsJsonObject("moves");
        both(moves, Stance.OPEN, Stance.CLOSED, drawn.getAsJsonArray("open_closed"), scale);
        both(moves, Stance.OPEN, Stance.OUT, drawn.getAsJsonArray("open_out"), scale);
        both(moves, Stance.CLOSED, Stance.OUT, drawn.getAsJsonArray("closed_out"), scale);
        return new Keeper(new Vector3f(fire).mul(scale), List.copyOf(faces), moves);
    }

    private static void both(
            Map<Stance, Map<Stance, Matrix4f[][]>> moves,
            Stance from,
            Stance to,
            JsonArray drawn,
            float scale) {
        int last = drawn.size() - 1;
        Matrix4f[][] there = new Matrix4f[last + 1][];
        Matrix4f[][] back = new Matrix4f[last + 1][];
        for (int step = 0; step <= last; step++) {
            JsonArray limbs = drawn.get(step).getAsJsonArray();
            Matrix4f[] pose = new Matrix4f[limbs.size()];
            for (int i = 0; i < pose.length; i++) {
                float[] m = numbers(limbs.get(i).getAsJsonArray());
                // Row by row in the file, column by column here.
                pose[i] =
                        new Matrix4f()
                                .scaling(scale)
                                .mul(
                                        new Matrix4f(
                                                m[0], m[4], m[8], 0, m[1], m[5], m[9], 0, m[2],
                                                m[6], m[10], 0, m[3], m[7], m[11], 1));
            }
            there[step] = pose;
            back[last - step] = pose;
        }
        moves.computeIfAbsent(from, stance -> new EnumMap<>(Stance.class)).put(to, there);
        moves.computeIfAbsent(to, stance -> new EnumMap<>(Stance.class)).put(from, back);
    }

    private static int[] colors(String hex) {
        int[] colors = new int[4];
        for (int i = 0; i < 4; i++) {
            colors[i] = HexFormat.fromHexDigits(hex, i * 6, i * 6 + 6);
        }
        return colors;
    }

    private static float[] numbers(JsonArray list) {
        float[] numbers = new float[list.size()];
        for (int i = 0; i < numbers.length; i++) {
            numbers[i] = list.get(i).getAsFloat();
        }
        return numbers;
    }
}
