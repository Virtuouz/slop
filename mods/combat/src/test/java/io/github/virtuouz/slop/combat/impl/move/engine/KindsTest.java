package io.github.virtuouz.slop.combat.impl.move.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.move.Ask;
import io.github.virtuouz.slop.combat.impl.move.Beat;
import io.github.virtuouz.slop.combat.impl.move.BladePath;
import io.github.virtuouz.slop.combat.impl.move.Contact;
import io.github.virtuouz.slop.combat.impl.move.End;
import io.github.virtuouz.slop.combat.impl.move.Field;
import io.github.virtuouz.slop.combat.impl.move.Footing;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Plan;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Stand;
import io.github.virtuouz.slop.combat.impl.move.Target;
import io.github.virtuouz.slop.combat.impl.move.travel.Travel;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.junit.jupiter.api.Test;

/**
 * Real phrases from docs/combat-moves/data, turned into moves with all numbers from there: whether
 * the engine carries them, from the presses to each blow.
 */
class KindsTest {
    private static final ResourceLocation ID = ResourceLocation.parse("test:kind");

    /** The path is written down so often in a tick. A key's own curve lies between. */
    private static final double FINE = 0.5;

    /** The drawn edge reaches from here to the tip, on a blade one block long. */
    private static final double HANDLE = 0.15;

    /** A blade counts as cutting this long before and after its hit. */
    private static final double BEFORE = 1.5;

    private static final double AFTER = 1;

    /** One blow of the file. */
    private record Hit(String id, double at, String hand) {}

    private static final class Kind {
        final JsonObject file;
        final List<Hit> hits = new ArrayList<>();
        final Plan plan;

        Kind(String name) throws IOException {
            file = read(name);
            JsonObject tracks = new JsonObject();
            for (var path : file.getAsJsonObject("path").entrySet()) {
                tracks.add(
                        path.getKey(),
                        track(
                                rows(path.getValue().getAsJsonArray()),
                                path.getKey(),
                                file.get("ticks").getAsDouble()));
            }
            plan = plan(tracks, graph());
        }

        private JsonObject graph() {
            JsonArray phrase = file.getAsJsonArray("phrase");
            JsonObject nodes = new JsonObject();
            int taps = phrase.get(phrase.size() - 1).getAsJsonObject().get("tap").getAsInt();
            for (int tap = 1; tap <= taps; tap++) {
                List<JsonObject> parts = new ArrayList<>();
                for (JsonElement part : phrase) {
                    if (part.getAsJsonObject().get("tap").getAsInt() == tap) {
                        parts.add(part.getAsJsonObject());
                    }
                }
                double start = parts.getFirst().get("start").getAsDouble();
                double end = parts.getLast().get("end").getAsDouble();
                JsonObject node = node(start, end - start);
                JsonArray blows = new JsonArray();
                for (JsonObject part : parts) {
                    String id = "b" + (hits.size() + 1);
                    double hit = part.get("hit").getAsDouble();
                    String hand = part.get("hand").getAsString();
                    hits.add(new Hit(id, hit, hand));
                    double first = Math.max(hit - BEFORE, part.get("start").getAsDouble());
                    double last = Math.min(hit + AFTER, part.get("end").getAsDouble());
                    blows.add(
                            blow(
                                    id,
                                    first - start,
                                    last - start,
                                    hand,
                                    part.get("damage").getAsDouble()));
                }
                node.add("blows", blows);
                JsonObject step = parts.getFirst().getAsJsonObject("step");
                double from = step.get("from").getAsDouble() - start;
                double to = step.get("to").getAsDouble() - start;
                node.add("step", step(from, to, 0, step.get("distance").getAsDouble()));
                if (tap == taps) {
                    JsonObject steer = file.getAsJsonObject("steer");
                    JsonObject ways = new JsonObject();
                    ways.add("forward", step(from, to, 0, steer.get("forward").getAsDouble()));
                    ways.add("back", step(from, to, 0, -steer.get("back").getAsDouble()));
                    ways.add("left", step(from, to, steer.get("left").getAsDouble(), 0));
                    ways.add("right", step(from, to, -steer.get("right").getAsDouble(), 0));
                    node.add("steer", ways);
                } else {
                    node.add("links", json("[{\"on\":\"light\",\"to\":\"tap" + (tap + 1) + "\"}]"));
                }
                nodes.add("tap" + tap, node);
            }
            double swing = file.get("ticks").getAsDouble() / file.get("swings").getAsDouble();
            return file("{\"swing\":" + swing + "}", "tap1", nodes);
        }
    }

    private static JsonObject read(String name) throws IOException {
        // Tests run somewhere below the repository.
        Path root = Path.of("").toAbsolutePath();
        while (!Files.isDirectory(root.resolve("docs/combat-moves/data"))) {
            root = root.getParent();
        }
        return json(Files.readString(root.resolve("docs/combat-moves/data/" + name + ".json")))
                .getAsJsonObject();
    }

    private static JsonElement json(String text) {
        return JsonParser.parseString(text);
    }

    private static JsonObject file(String clock, String first, JsonObject nodes) {
        JsonObject graph = new JsonObject();
        graph.add("clock", json(clock));
        graph.add("ways", json("[{\"to\":\"" + first + "\"}]"));
        graph.add("edges", json("{\"blade\":[[0,0," + HANDLE + "],[0,0,1]]}"));
        graph.add("nodes", nodes);
        return graph;
    }

    private static JsonObject node(double from, double ticks) {
        JsonObject node = new JsonObject();
        node.addProperty("ticks", ticks);
        node.addProperty("clip", ID.toString());
        node.addProperty("from", from);
        return node;
    }

    private static JsonObject blow(
            String id, double first, double last, String hand, double damage) {
        JsonObject blow = new JsonObject();
        blow.addProperty("id", id);
        blow.add("at", json("[" + first + "," + last + "]"));
        blow.addProperty("track", hand);
        blow.addProperty("edge", "blade");
        blow.addProperty("radius", 0.05);
        blow.addProperty("damage", damage);
        return blow;
    }

    private static JsonArray step(double from, double to, double left, double ahead) {
        String end = "," + left + ",0," + ahead + "]";
        String start = from > 0 ? "[0,0,0,0],[" + from + ",0,0,0]" : "[0,0,0,0]";
        return json("[" + start + ",[" + to + end + "]").getAsJsonArray();
    }

    private static Plan plan(JsonObject tracks, JsonObject graph) {
        JsonObject path = new JsonObject();
        path.add("tracks", tracks);
        BladePath blades = BladePath.CODEC.parse(JsonOps.INSTANCE, path).getOrThrow();
        return Plan.of(ID, Graph.CODEC.parse(JsonOps.INSTANCE, graph).getOrThrow(), clip -> blades)
                .getOrThrow();
    }

    private static double[][] rows(JsonArray keys) {
        double[][] rows = new double[keys.size()][4];
        for (int i = 0; i < rows.length; i++) {
            for (int k = 0; k < 4; k++) {
                rows[i][k] = keys.get(i).getAsJsonArray().get(k).getAsDouble();
            }
        }
        return rows;
    }

    /** The end of a weapon that swings around the shoulders, as a grip and a turn. */
    private static JsonArray track(double[][] keys, String hand, double ticks) {
        JsonArray track = new JsonArray();
        for (double tick = 0; tick <= ticks + 1.0E-9; tick += FINE) {
            // To the weapon's own side counts as more, and x goes to the left.
            double side = Math.toRadians(at(keys, 1, tick)) * (hand.equals("off") ? 1 : -1);
            double up = Math.toRadians(at(keys, 2, tick));
            double grip = at(keys, 3, tick) - 1;
            Quaterniond turn = new Quaterniond().rotateY(side).rotateX(-up);
            JsonArray row = new JsonArray();
            row.add(tick);
            row.add(grip * Math.cos(up) * Math.sin(side));
            row.add(Graph.SHOULDERS + grip * Math.sin(up));
            row.add(grip * Math.cos(up) * Math.cos(side));
            row.add(turn.x);
            row.add(turn.y);
            row.add(turn.z);
            row.add(turn.w);
            track.add(row);
        }
        return track;
    }

    /** A smooth way through the keys that never goes past one. */
    private static double at(double[][] keys, int column, double tick) {
        if (tick <= keys[0][0]) {
            return keys[0][column];
        }
        int i = 0;
        while (i < keys.length && keys[i][0] < tick) {
            i++;
        }
        if (i == keys.length) {
            return keys[i - 1][column];
        }
        double[] a = keys[i - 1];
        double[] b = keys[i];
        double length = b[0] - a[0];
        double u = (tick - a[0]) / length;
        double out = slope(keys, i - 1, column) * length;
        double in = slope(keys, i, column) * length;
        double change = b[column] - a[column];
        return a[column]
                + u * (out + u * (3 * change - 2 * out - in + u * (out + in - 2 * change)));
    }

    private static double slope(double[][] keys, int i, int column) {
        double before = i == 0 ? Double.NaN : steep(keys, i, column);
        double after = i == keys.length - 1 ? Double.NaN : steep(keys, i + 1, column);
        if (Double.isNaN(before) || Double.isNaN(after)) {
            return Double.isNaN(before) ? after : before;
        }
        if (before * after <= 0) {
            return 0;
        }
        double h0 = keys[i][0] - keys[i - 1][0];
        double h1 = keys[i + 1][0] - keys[i][0];
        return 3 * (h0 + h1) / ((2 * h1 + h0) / before + (h1 + 2 * h0) / after);
    }

    private static double steep(double[][] keys, int to, int column) {
        return (keys[to][column] - keys[to - 1][column]) / (keys[to][0] - keys[to - 1][0]);
    }

    private record Played(
            List<Contact> contacts, List<String> nodes, Run last, Vec3 feet, End end) {}

    /**
     * Presses as soon as each node takes one, with somebody always right ahead.
     *
     * @param steer the keys at the last press
     */
    private static Played play(Plan plan, double speed, int taps, Steering steer) {
        Ask ask = new Ask(ID, speed, 1, 1, false, Set.of(Graph.From.GROUND), Steering.NONE);
        Course course = new Course(0, Run.begin(1, plan, ask, 0, run -> true).orElseThrow());
        List<Contact> contacts = new ArrayList<>();
        List<String> nodes = new ArrayList<>(List.of(course.run().node()));
        Stand stand = new Stand(Vec3.ZERO, 0, 0);
        Stand last = stand;
        int pressed = 1;
        for (long tick = 1; course.end() == null; tick++) {
            if (pressed < taps
                    && course.press(
                            Graph.Input.LIGHT, pressed == taps - 1 ? steer : Steering.NONE, tick)) {
                pressed++;
            }
            Run run = course.run();
            Vec3 feet = stand.feet().add(Travel.wanted(run, stand, tick));
            boolean ground = feet.y <= 1.0E-9;
            last = stand;
            stand = new Stand(new Vec3(feet.x, Math.max(0, feet.y), feet.z), 0, 0);
            contacts.addAll(
                    course.tick(
                            new Footing(tick, last, stand, ground),
                            ahead(last, stand),
                            new Course.Striker() {
                                @Override
                                public boolean able(Run asked) {
                                    return true;
                                }

                                @Override
                                public boolean strike(Run asked, Graph.Blow blow, Contact met) {
                                    return true;
                                }

                                @Override
                                public void beat(Run asked, Beat beat, String name) {
                                    if (beat == Beat.NODE) {
                                        nodes.add(name);
                                    }
                                }
                            }));
            assertTrue(tick < 2000, "It never ends");
        }
        return new Played(contacts, nodes, course.run(), stand.feet(), course.end());
    }

    /** Somebody who keeps a block and a half ahead, on the ground. */
    private static Field ahead(Stand from, Stand to) {
        return new Field() {
            private AABB box(Stand stand) {
                return AABB.ofSize(
                        new Vec3(stand.feet().x, 0.95, stand.feet().z + 1.5), 0.6, 1.9, 0.6);
            }

            @Override
            public List<Target> near(AABB box) {
                return List.of(new Target(1, box(from), box(to)));
            }

            @Override
            public boolean clear(Vec3 a, Vec3 b) {
                return true;
            }

            @Override
            public double eyes() {
                return 1.62;
            }
        };
    }

    @Test
    void aSwordsPhrase() throws IOException {
        everyBlowLandsWithItsHand("sword");
    }

    @Test
    void aPairsPhrase() throws IOException {
        everyBlowLandsWithItsHand("pair_blades");
    }

    @Test
    void anUltraGreatswordsPhrase() throws IOException {
        everyBlowLandsWithItsHand("ultra_greatsword");
    }

    /** At its own attack speed the file's ticks are the game's. Slower, all takes longer. */
    private static void everyBlowLandsWithItsHand(String name) throws IOException {
        Kind kind = new Kind(name);
        double own = kind.file.get("speed").getAsDouble();
        int taps = kind.plan.graph().nodes().size();
        for (double speed : new double[] {own, own * 0.7, own * 1.5}) {
            Played played = play(kind.plan, speed, taps, Steering.NONE);
            assertEquals(End.DONE, played.end);
            assertEquals(taps, played.nodes.size(), name + ": " + played.nodes);
            assertEquals(
                    kind.hits.stream().map(hit -> hit.id + " " + hit.hand).toList(),
                    played.contacts.stream()
                            .map(met -> met.blow() + " " + met.side().track())
                            .toList(),
                    name + " at " + speed);
            double ticks = kind.file.get("ticks").getAsDouble() * own / speed;
            assertEquals(ticks, played.last.end(), taps, name + " at " + speed);
            if (speed == own) {
                for (int i = 0; i < kind.hits.size(); i++) {
                    // A press between two ticks may begin a node up to a tick late, each time.
                    assertEquals(
                            kind.hits.get(i).at, played.contacts.get(i).time(), 3, name + " " + i);
                }
            }
        }
    }

    @Test
    void thePlayerChoosesWhereTheUltraGreatswordsLastBlowGoes() throws IOException {
        Kind kind = new Kind("ultra_greatsword");
        double speed = kind.file.get("speed").getAsDouble();
        int taps = kind.plan.graph().nodes().size();
        Vec3 before = play(kind.plan, speed, taps - 1, Steering.NONE).feet;
        JsonObject steer = kind.file.getAsJsonObject("steer");
        record Way(String key, Steering held, double left, double ahead) {}
        for (Way way :
                List.of(
                        new Way("forward", Steering.of(1.0, 0), 0, 1),
                        new Way("back", Steering.of(-1.0, 0), 0, -1),
                        new Way("left", Steering.of(0.0, 1), 1, 0),
                        new Way("right", Steering.of(0.0, -1), -1, 0))) {
            Played played = play(kind.plan, speed, taps, way.held);
            double far = steer.get(way.key).getAsDouble();
            Vec3 went = played.feet.subtract(before);
            assertEquals(way.left * far, went.x, 1.0E-6, way.key);
            assertEquals(way.ahead * far, went.z, 1.0E-6, way.key);
            assertEquals(kind.hits.size(), played.contacts.size(), way.key);
        }
    }

    /** A leap, a landing in one action, a wheel in the air and the slam. */
    @Test
    void theUltraGreatswordsFlipLeapsAndSlams() throws IOException {
        JsonObject file = read("ultra_greatsword");
        JsonObject heavy = file.getAsJsonObject("heavy");
        JsonObject flight = heavy.getAsJsonObject("flight");
        double ticks = heavy.get("ticks").getAsDouble();
        double land = flight.get("land").getAsDouble();
        JsonArray wheel =
                heavy.getAsJsonArray("blows").get(0).getAsJsonObject().getAsJsonArray("at");
        JsonArray slam =
                heavy.getAsJsonArray("blows").get(1).getAsJsonObject().getAsJsonArray("at");

        double longest = flight.getAsJsonArray("land_window").get(1).getAsDouble();
        JsonObject leap = node(0, longest);
        JsonArray step = new JsonArray();
        double lowest = 0;
        for (JsonElement row : flight.getAsJsonArray("way")) {
            JsonArray way = row.getAsJsonArray();
            if (way.get(0).getAsDouble() <= land) {
                step.add(json("[" + way.get(0) + ",0," + way.get(2) + "," + way.get(1) + "]"));
                lowest = way.get(1).getAsDouble();
            }
        }
        // On down, should the ground lie lower.
        step.add(json("[" + longest + ",0,-1," + lowest + "]"));
        leap.add("step", step);
        leap.add("roll_until", flight.get("roll_until"));
        leap.add(
                "flight",
                json(
                        "{\"launch\":"
                                + flight.get("launch")
                                + ",\"land\":"
                                + flight.get("land_window")
                                + ",\"to\":\"slam\"}"));
        JsonArray first = new JsonArray();
        first.add(
                blow("wheel", wheel.get(0).getAsDouble(), wheel.get(1).getAsDouble(), "main", 0.3));
        leap.add("blows", first);
        JsonObject down = node(land, ticks - land);
        JsonArray second = new JsonArray();
        second.add(
                blow(
                        "slam",
                        slam.get(0).getAsDouble() - land,
                        slam.get(1).getAsDouble() - land,
                        "main",
                        1.7));
        down.add("blows", second);
        JsonObject nodes = new JsonObject();
        nodes.add("leap", leap);
        nodes.add("slam", down);
        JsonObject tracks = new JsonObject();
        tracks.add("main", track(rows(heavy.getAsJsonArray("path")), "main", ticks));
        Plan plan = plan(tracks, file("{\"least\":" + heavy.get("swings") + "}", "leap", nodes));

        double speed = file.get("speed").getAsDouble();
        Played played = play(plan, speed, 1, Steering.NONE);
        assertEquals(End.DONE, played.end);
        assertEquals(List.of("leap", "slam"), played.nodes);
        assertEquals(
                List.of("wheel", "slam"), played.contacts.stream().map(Contact::blow).toList());
        assertTrue(played.contacts.stream().allMatch(met -> met.action() == 1));
        assertEquals(lowest, played.feet.z, 0.1);
        assertEquals(heavy.get("swings").getAsDouble() * 20 / speed, played.last.end(), 1.0E-6);
    }
}
