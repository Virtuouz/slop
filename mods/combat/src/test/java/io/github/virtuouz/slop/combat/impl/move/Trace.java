package io.github.virtuouz.slop.combat.impl.move;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.move.engine.Course;
import io.github.virtuouz.slop.combat.impl.move.travel.Leap;
import io.github.virtuouz.slop.combat.impl.move.travel.Travel;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.OptionalDouble;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Plays a file from src/test/resources/trace without a world: a move, what the player does, who
 * stands where. docs/combat-engine.md describes the fields.
 */
final class Trace {
    private static final double EYES = 1.62;

    private final JsonObject file;

    Trace(JsonObject file) {
        this.file = file;
    }

    static Trace read(String name) throws IOException {
        return new Trace(json("/trace/" + name).getAsJsonObject());
    }

    static JsonElement json(String resource) throws IOException {
        try (var input = Trace.class.getResourceAsStream(resource)) {
            if (input == null) {
                throw new IOException("There is no " + resource);
            }
            return JsonParser.parseString(new String(input.readAllBytes(), StandardCharsets.UTF_8));
        }
    }

    static <T> T parse(Codec<T> codec, String resource) throws IOException {
        return codec.parse(JsonOps.INSTANCE, json(resource))
                .getOrThrow(why -> new AssertionError(resource + ": " + why));
    }

    static Plan plan(String name) {
        return plan("trace", "/trace/", name);
    }

    private static Plan plan(String namespace, String root, String name) {
        try {
            return Plan.of(
                            ResourceLocation.fromNamespaceAndPath(namespace, name),
                            parse(Graph.CODEC, root + "graph/" + name + ".json"),
                            path -> {
                                try {
                                    return parse(
                                            BladePath.CODEC,
                                            root + "path/" + path.getPath() + ".json");
                                } catch (IOException e) {
                                    return null;
                                }
                            })
                    .getOrThrow(AssertionError::new);
        } catch (IOException e) {
            throw new AssertionError(e);
        }
    }

    JsonObject expected() {
        return file.getAsJsonObject("expect");
    }

    private double number(String name, double other) {
        return file.has(name) ? file.get(name).getAsDouble() : other;
    }

    private JsonArray list(String name) {
        return file.has(name) ? file.getAsJsonArray(name) : new JsonArray();
    }

    private static Vec3 place(JsonElement row) {
        JsonArray p = row.getAsJsonArray();
        return new Vec3(p.get(0).getAsDouble(), p.get(1).getAsDouble(), p.get(2).getAsDouble());
    }

    /** Forward and left, as the keys are: [1, 0], [-1, 1]. */
    private static Steering held(JsonArray keys) {
        return keys.isEmpty()
                ? Steering.NONE
                : Steering.of(keys.get(0).getAsDouble(), keys.get(1).getAsDouble());
    }

    private AABB box(JsonObject target, double ticks) {
        JsonArray size = target.getAsJsonArray("size");
        Vec3 moves = target.has("moves") ? place(target.get("moves")) : Vec3.ZERO;
        return AABB.ofSize(Vec3.ZERO, size.get(0).getAsDouble(), 0, size.get(0).getAsDouble())
                .expandTowards(0, size.get(1).getAsDouble(), 0)
                .move(place(target.get("at")).add(moves.scale(ticks)));
    }

    /** What came of it, in the form of the file's {@code expect}. */
    JsonObject play() {
        Set<Graph.From> from = EnumSet.noneOf(Graph.From.class);
        list("from")
                .forEach(f ->
                        from.add(Graph.From.valueOf(f.getAsString().toUpperCase(Locale.ROOT))));
        double length = number("length", 1);
        String move = file.get("move").getAsString();
        boolean fixed = file.has("fixedFeet") && file.get("fixedFeet").getAsBoolean();
        Plan plan =
                move.startsWith("slop_combat:")
                        ? plan(
                                "slop_combat",
                                "/data/slop_combat/slop_combat/",
                                ResourceLocation.parse(move).getPath())
                        : plan(move);
        Ask ask =
                new Ask(
                        plan.id(),
                        number("speed", 2),
                        length,
                        length,
                        file.has("mirrored") && file.get("mirrored").getAsBoolean(),
                        from,
                        held(list("held")));
        double start = number("start", 0);
        Run begun =
                Run.begin(1, plan, ask, start, run -> Leap.room(run, stand(), room())).orElse(null);
        JsonObject result = new JsonObject();
        JsonArray nodes = new JsonArray();
        JsonArray presses = new JsonArray();
        JsonArray contacts = new JsonArray();
        JsonArray beats = new JsonArray();
        if (begun == null) {
            result.addProperty("end", "refused");
            return result;
        }
        Course course = new Course(0, begun);
        nodes.add(row(start, begun.node()));
        Set<Integer> guards = new HashSet<>();
        List<JsonObject> targets = new ArrayList<>();
        for (JsonElement target : list("targets")) {
            targets.add(target.getAsJsonObject());
            if (target.getAsJsonObject().has("guards")) {
                guards.add(targets.size());
            }
        }
        double look = number("yaw", 0);
        Stand stand = stand();
        double floor = 0;
        for (long tick = (long) Math.floor(start) + 1; course.end() == null; tick++) {
            for (JsonElement press : list("press")) {
                JsonArray row = press.getAsJsonArray();
                if (row.get(0).getAsLong() == tick) {
                    presses.add(
                            course.press(
                                    Graph.Input.valueOf(
                                            row.get(1).getAsString().toUpperCase(Locale.ROOT)),
                                    row.size() > 2
                                            ? held(row.get(2).getAsJsonArray())
                                            : Steering.NONE,
                                    tick));
                }
            }
            if (number("roll", -1) == tick) {
                course.roll(tick);
            }
            course.look(stand, room(), tick);
            Run run = course.run();
            Vec3 feet = fixed ? stand.feet() : stand.feet().add(Travel.wanted(run, stand, tick));
            if (run.part().flight().isPresent()
                    && tick > run.time(run.part().flight().get().launch())) {
                floor = number("drop", 0);
            }
            // What it comes down on: a block below, or the floor.
            double under = Math.max(floor, top(feet, stand.feet().y));
            boolean ground = feet.y <= under + 1.0E-9;
            Stand to =
                    Travel.turned(
                            run,
                            stand,
                            new Stand(
                                    new Vec3(feet.x, Math.max(under, feet.y), feet.z),
                                    look,
                                    number("pitch", 0)),
                            tick);
            Footing footing = new Footing(tick, stand, to, ground);
            stand = to;
            long now = tick;
            Field field = field(targets, now);
            Course.Striker striker =
                    new Course.Striker() {
                        @Override
                        public boolean able(Run asked) {
                            return number("stopped", Double.POSITIVE_INFINITY) > now;
                        }

                        @Override
                        public boolean strike(Run asked, Graph.Blow blow, Contact contact) {
                            return !guards.contains(contact.victim());
                        }

                        @Override
                        public void beat(Run asked, Beat beat, String name) {
                            beats.add(row(now, beat.name().toLowerCase(Locale.ROOT) + " " + name));
                        }
                    };
            for (Contact contact : course.tick(footing, field, striker)) {
                JsonArray row = row(tick, contact.blow());
                row.add(contact.side().name().toLowerCase(Locale.ROOT));
                row.add(contact.victim());
                row.add(round(contact.time()));
                contacts.add(row);
            }
            if (course.run().start() != run.start()) {
                nodes.add(row(course.run().start(), course.run().node()));
            }
            if (course.end() != null) {
                result.add("end", row(tick, course.end().name().toLowerCase(Locale.ROOT)));
            }
        }
        result.add("nodes", nodes);
        result.add("contacts", contacts);
        if (!presses.isEmpty()) {
            result.add("presses", presses);
        }
        if (file.has("beats")) {
            result.add("beats", beats);
        }
        if (file.has("stands")) {
            JsonArray feet = new JsonArray();
            feet.add(round(stand.feet().x));
            feet.add(round(stand.feet().z));
            result.add("stands", feet);
        }
        if (file.has("facing")) {
            result.addProperty("facing", round(stand.yaw()));
        }
        return result;
    }

    private Stand stand() {
        return new Stand(Vec3.ZERO, number("facing", number("yaw", 0)), number("pitch", 0));
    }

    private static AABB body(Vec3 feet) {
        return AABB.ofSize(feet.add(0, 0.9, 0), 0.6, 1.8, 0.6).deflate(1.0E-6);
    }

    /** The top of the highest block under a body, seen from so high, or nothing. */
    private double top(Vec3 feet, double from) {
        double top = Double.NEGATIVE_INFINITY;
        for (JsonElement wall : list("walls")) {
            JsonArray w = wall.getAsJsonArray();
            AABB block = new AABB(place(w.get(0)), place(w.get(1)));
            AABB body = body(new Vec3(feet.x, block.minY, feet.z));
            if (block.maxY <= from + 1.0E-9 && body.intersects(block)) {
                top = Math.max(top, block.maxY);
            }
        }
        return top;
    }

    /** Before the leap. That the floor drops later is what the body can't see coming. */
    private Room room() {
        return new Room() {
            @Override
            public boolean fits(Vec3 feet) {
                for (JsonElement wall : list("walls")) {
                    JsonArray w = wall.getAsJsonArray();
                    if (body(feet).intersects(new AABB(place(w.get(0)), place(w.get(1))))) {
                        return false;
                    }
                }
                return true;
            }

            @Override
            public OptionalDouble ground(Vec3 feet, double deep) {
                // From "ends" on there is no floor any more.
                double floor = feet.z - 0.3 < number("ends", 1000) ? 0 : Double.NEGATIVE_INFINITY;
                double top = Math.max(floor, top(feet, feet.y));
                return top >= feet.y - deep - 1.0E-9
                        ? OptionalDouble.of(top)
                        : OptionalDouble.empty();
            }
        };
    }

    private Field field(List<JsonObject> targets, long tick) {
        return new Field() {
            @Override
            public List<Target> near(AABB box) {
                List<Target> near = new ArrayList<>();
                for (int i = 0; i < targets.size(); i++) {
                    Target target =
                            new Target(
                                    i + 1,
                                    box(targets.get(i), tick - 1),
                                    box(targets.get(i), tick));
                    if (target.from().minmax(target.to()).intersects(box)) {
                        near.add(target);
                    }
                }
                return near;
            }

            @Override
            public boolean clear(Vec3 from, Vec3 to) {
                for (JsonElement wall : list("walls")) {
                    JsonArray w = wall.getAsJsonArray();
                    AABB box = new AABB(place(w.get(0)), place(w.get(1)));
                    if (box.contains(from) || box.clip(from, to).isPresent()) {
                        return false;
                    }
                }
                return true;
            }

            @Override
            public double eyes() {
                return EYES;
            }
        };
    }

    private static JsonArray row(double time, String what) {
        JsonArray row = new JsonArray();
        row.add(new JsonPrimitive(round(time)));
        row.add(what);
        return row;
    }

    private static Number round(double value) {
        double rounded = Math.round(value * 100) / 100.0;
        return rounded == Math.rint(rounded) ? (Number) (long) rounded : (Number) rounded;
    }
}
