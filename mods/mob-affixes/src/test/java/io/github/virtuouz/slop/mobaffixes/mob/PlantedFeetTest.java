package io.github.virtuouz.slop.mobaffixes.mob;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/**
 * Plays the walks of the bosses over ground that passes at the speed they were made for. A foot on
 * it stays where it is put down, and never goes under it.
 */
class PlantedFeetTest {
    /** Blocks a foot may slide in one step, and sink. */
    private static final double SLIDE = 0.15, SINK = 0.06;

    /** Pixels above its lowest height at which a foot counts as down. */
    private static final double DOWN = 0.3;

    private static final int PER_SECOND = 120;

    /**
     * What a look walks on, the clips it does it in, and how many pixels the ground is above the
     * model's zero.
     */
    private record Walker(String look, String feet, List<String> clips, double ground) {}

    private static final List<Walker> BOSSES =
            List.of(
                    new Walker("creeper_netherite", "leg_\\w+_foot", List.of("walk", "crawl"), 0),
                    new Walker("creeper_nether_star", "leg_\\w+_foot", List.of("walk", "crawl"), 0),
                    new Walker(
                            "zombie_netherite", "palm_\\w+", List.of("walk", "unburdened_walk"), 0),
                    new Walker(
                            "zombie_nether_star",
                            "seg_\\d+_leg_\\w+_lower",
                            List.of("walk", "unburdened_walk"),
                            0),
                    new Walker("skeleton_netherite", "leg_\\w+_foot", List.of("walk"), 0),
                    // It swims in the ground up to here and pulls itself along on its hands.
                    new Walker("skeleton_nether_star", "forearm_\\w+", List.of("walk"), 24),
                    new Walker("skeleton_iron", "shin_\\w+", List.of("walk"), 0),
                    new Walker(
                            "enderman_netherite",
                            "foot_\\w+",
                            List.of("walk", "run", "sightless_walk"),
                            0),
                    new Walker(
                            "enderman_nether_star",
                            "foot_\\w+",
                            List.of("walk", "run", "sightless_walk"),
                            0),
                    new Walker("witch_netherite", "leg_\\w+_foot", List.of("walk"), 0));

    @Test
    void theFeetOfTheBossesStayWhereTheyArePut() throws IOException {
        List<String> wrong = new ArrayList<>();
        for (Walker walker : BOSSES) {
            for (String clip : walker.clips) {
                steps(walker, clip)
                        .forEach((foot, step) -> {
                            if (step.slide > SLIDE || step.low < -SINK) {
                                wrong.add(walker.look + " " + clip + " " + foot + step);
                            }
                        });
            }
        }
        assertEquals(List.of(), wrong);
    }

    @Test
    void theDeadLegOfTheIronSkeletonIsSwungRound() throws IOException {
        Walker skeleton = new Walker("skeleton_iron", "shin_right", List.of("walk"), 0);
        Step dead = steps(skeleton, "walk").get("shin_right");
        assertTrue(dead.high > 0.1, "it leaves the ground:" + dead);
    }

    /** How one foot goes through a clip, in blocks. */
    private record Step(double low, double high, double slide) {
        @Override
        public String toString() {
            return " from %.3f to %.3f up, slides %.3f".formatted(low, high, slide);
        }
    }

    private static Map<String, Step> steps(Walker walker, String name) throws IOException {
        String mob = walker.look.substring(0, walker.look.indexOf('_'));
        String at = "look/" + mob + "/" + walker.look;
        double speed =
                read("looks/" + mob + "/" + walker.look)
                        .getAsJsonObject("speeds")
                        .get(name)
                        .getAsDouble();
        JsonObject clip =
                read("animations/" + at + ".animation")
                        .getAsJsonObject("animations")
                        .getAsJsonObject(name);
        double length = clip.get("animation_length").getAsDouble();
        Model model = new Model(read("geo/" + at + ".geo"), clip.getAsJsonObject("bones"));
        Map<String, Step> steps = new TreeMap<>();
        for (Bone foot : model.bones.values()) {
            if (!foot.name.matches(walker.feet)) {
                continue;
            }
            // Twice through, so that a step over the end of the loop is seen whole.
            int frames = (int) Math.round(length * PER_SECOND);
            List<double[][]> path = new ArrayList<>();
            double low = Double.MAX_VALUE;
            double high = -Double.MAX_VALUE;
            for (int i = 0; i <= 2 * frames; i++) {
                double[][] corners = model.corners(foot, i % frames * length / frames);
                double bottom = corners[lowest(corners)][1];
                low = Math.min(low, bottom);
                high = Math.max(high, bottom);
                path.add(corners);
            }
            double slide = 0;
            double x = 0, z = 0, minX = 0, maxX = 0, minZ = 0, maxZ = 0;
            for (int i = 1; i < path.size(); i++) {
                int touching = lowest(path.get(i));
                if (path.get(i)[touching][1] > low + DOWN) {
                    x = z = minX = maxX = minZ = maxZ = 0;
                    continue;
                }
                // The corner it stands on now, against the ground, which passes towards the back.
                double[] now = path.get(i)[touching];
                double[] before = path.get(i - 1)[touching];
                x += now[0] - before[0];
                z += now[2] - before[2] - speed * 16 * length / frames;
                minX = Math.min(minX, x);
                maxX = Math.max(maxX, x);
                minZ = Math.min(minZ, z);
                maxZ = Math.max(maxZ, z);
                slide = Math.max(slide, Math.hypot(maxX - minX, maxZ - minZ));
            }
            steps.put(
                    foot.name,
                    new Step((low - walker.ground) / 16, (high - walker.ground) / 16, slide / 16));
        }
        assertTrue(steps.size() > 0, walker.look + " has no " + walker.feet);
        return steps;
    }

    private static int lowest(double[][] corners) {
        int lowest = 0;
        for (int i = 1; i < corners.length; i++) {
            if (corners[i][1] < corners[lowest][1]) {
                lowest = i;
            }
        }
        return lowest;
    }

    private static JsonObject read(String file) throws IOException {
        String path = "/assets/slop_mob_affixes/" + file + ".json";
        try (InputStream in = PlantedFeetTest.class.getResourceAsStream(path)) {
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8))
                    .getAsJsonObject();
        }
    }

    private record Bone(
            String name, String parent, double[] pivot, double[] turn, List<double[]> corners) {}

    /** A turn, and the shift after it. */
    private record Place(double[][] turn, double[] shift) {
        double[] of(double[] p) {
            double[] out = shift.clone();
            for (int i = 0; i < 3; i++) {
                for (int j = 0; j < 3; j++) {
                    out[i] += turn[i][j] * p[j];
                }
            }
            return out;
        }

        /** This place, with a turn and a move of something in it about its pivot. */
        Place with(double[] pivot, double[] degrees, double[] move) {
            double[][] own = about(degrees);
            double[][] both = new double[3][3];
            for (int i = 0; i < 3; i++) {
                for (int j = 0; j < 3; j++) {
                    for (int k = 0; k < 3; k++) {
                        both[i][j] += turn[i][k] * own[k][j];
                    }
                }
            }
            double[] at =
                    of(new double[] {pivot[0] + move[0], pivot[1] + move[1], pivot[2] + move[2]});
            double[] back = new Place(both, new double[3]).of(pivot);
            return new Place(
                    both, new double[] {at[0] - back[0], at[1] - back[1], at[2] - back[2]});
        }
    }

    /** About x, then y, then z, the first two the other way round, as GeckoLib does it. */
    private static double[][] about(double[] degrees) {
        double a = Math.toRadians(-degrees[0]);
        double b = Math.toRadians(-degrees[1]);
        double c = Math.toRadians(degrees[2]);
        double ca = Math.cos(a), sa = Math.sin(a);
        double cb = Math.cos(b), sb = Math.sin(b);
        double cc = Math.cos(c), sc = Math.sin(c);
        return new double[][] {
            {cc * cb, cc * sb * sa - sc * ca, cc * sb * ca + sc * sa},
            {sc * cb, sc * sb * sa + cc * ca, sc * sb * ca - cc * sa},
            {-sb, cb * sa, cb * ca}
        };
    }

    private static final Place NOWHERE =
            new Place(new double[][] {{1, 0, 0}, {0, 1, 0}, {0, 0, 1}}, new double[3]);

    private static class Model {
        // The game lays these along the path the grave has taken; here it goes straight.
        private static final Pattern TRAIL = Pattern.compile("seg_([4-9]|1[01])");

        final Map<String, Bone> bones = new HashMap<>();
        private final JsonObject clip;

        Model(JsonObject geo, JsonObject clip) {
            this.clip = clip;
            for (JsonElement element :
                    geo.getAsJsonArray("minecraft:geometry")
                            .get(0)
                            .getAsJsonObject()
                            .getAsJsonArray("bones")) {
                JsonObject bone = element.getAsJsonObject();
                String name = bone.get("name").getAsString();
                String parent = bone.has("parent") ? bone.get("parent").getAsString() : null;
                List<double[]> corners = new ArrayList<>();
                if (bone.has("cubes")) {
                    for (JsonElement cube : bone.getAsJsonArray("cubes")) {
                        addCorners(cube.getAsJsonObject(), corners);
                    }
                }
                double[] turn =
                        TRAIL.matcher(name).matches()
                                ? new double[3]
                                : vector(bone.get("rotation"));
                bones.put(name, new Bone(name, parent, mirrored(bone.get("pivot")), turn, corners));
            }
        }

        private static void addCorners(JsonObject cube, List<double[]> corners) {
            double[] from = vector(cube.get("origin"));
            double[] size = vector(cube.get("size"));
            double inflate = cube.has("inflate") ? cube.get("inflate").getAsDouble() : 0;
            Place place =
                    NOWHERE.with(
                            mirrored(cube.get("pivot")),
                            vector(cube.get("rotation")),
                            new double[3]);
            for (int i = 0; i < 8; i++) {
                double[] p = new double[3];
                for (int k = 0; k < 3; k++) {
                    p[k] = from[k] + ((i >> k & 1) == 1 ? size[k] + inflate : -inflate);
                }
                p[0] = -p[0];
                corners.add(place.of(p));
            }
        }

        double[][] corners(Bone bone, double time) {
            Place place = place(bone, time);
            return bone.corners.stream().map(place::of).toArray(double[][]::new);
        }

        private Place place(Bone bone, double time) {
            Place parent = bone.parent == null ? NOWHERE : place(bones.get(bone.parent), time);
            double[] turn = moved(bone.name, "rotation", time);
            for (int i = 0; i < 3; i++) {
                turn[i] += bone.turn[i];
            }
            double[] move = moved(bone.name, "position", time);
            move[0] = -move[0];
            return parent.with(bone.pivot, turn, move);
        }

        /** The value of a channel, straight between its keys. */
        private double[] moved(String bone, String channel, double time) {
            if (!clip.has(bone) || !clip.getAsJsonObject(bone).has(channel)) {
                return new double[3];
            }
            JsonElement keys = clip.getAsJsonObject(bone).get(channel);
            if (!keys.isJsonObject() || keys.getAsJsonObject().has("vector")) {
                return value(keys);
            }
            double before = 0;
            double[] from = null;
            for (Map.Entry<String, JsonElement> key : keys.getAsJsonObject().entrySet()) {
                double at = Double.parseDouble(key.getKey());
                double[] to = value(key.getValue());
                if (at >= time) {
                    if (from == null) {
                        return to;
                    }
                    double share = (time - before) / (at - before);
                    for (int i = 0; i < 3; i++) {
                        to[i] = from[i] + (to[i] - from[i]) * share;
                    }
                    return to;
                }
                before = at;
                from = to;
            }
            return from;
        }

        private static double[] value(JsonElement key) {
            return vector(key.isJsonObject() ? key.getAsJsonObject().get("vector") : key);
        }

        private static double[] mirrored(JsonElement element) {
            double[] v = vector(element);
            v[0] = -v[0];
            return v;
        }

        private static double[] vector(JsonElement element) {
            double[] v = new double[3];
            if (element != null) {
                JsonArray array = element.getAsJsonArray();
                for (int i = 0; i < 3; i++) {
                    v[i] = array.get(i).getAsDouble();
                }
            }
            return v;
        }
    }
}
