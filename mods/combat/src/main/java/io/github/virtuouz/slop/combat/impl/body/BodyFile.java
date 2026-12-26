package io.github.virtuouz.slop.combat.impl.body;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import io.github.virtuouz.slop.combat.impl.pose.Curve;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import org.jetbrains.annotations.Nullable;

/**
 * How a whole body moves, read from a resource pack: {@code
 * assets/<namespace>/slop_combat/body/<name>.json}.
 *
 * @param still what it does by the clock
 * @param moving what it does by the way it covers, or null for the same as still
 * @param spent what it does by the clock as whatever runs out is at its end, or null
 * @param blend how many ticks it takes to go over into it
 */
public record BodyFile(Round still, @Nullable Round moving, @Nullable Round spent, double blend) {
    private static final Set<String> PARTS =
            Set.of("pose", "blend_seconds", "still", "moving", "spent");
    private static final double BLEND = 0.35;
    private static final int TICKS = 20;

    /** Just standing there: what a body goes back to. */
    static final BodyFile STANDING =
            new BodyFile(
                    new Round(1, true, new Curve[BodyChannel.SIZE], BodyChannel.standing()),
                    null,
                    null,
                    6);

    /**
     * Key poses that follow each other.
     *
     * @param length in ticks, or in blocks for one by the way
     * @param repeats whether it begins again after its end, or else stays there
     * @param curves for each number, or null if no key has it
     * @param rest the numbers that no key has
     */
    public record Round(double length, boolean repeats, Curve[] curves, double[] rest) {
        /** The pose, {@code far} from its beginning. */
        public double[] at(double far) {
            double part = far / length;
            part = repeats ? part - Math.floor(part) : Math.clamp(part, 0.0, 1.0);
            double[] pose = rest.clone();
            for (int i = 0; i < pose.length; i++) {
                if (curves[i] != null) {
                    // Every number of a channel has a curve of its own with only itself in it.
                    pose[i] = curves[i].at(part, 0);
                }
            }
            return pose;
        }
    }

    /** Each file is read once and compared often. */
    @Override
    public boolean equals(Object other) {
        return this == other;
    }

    @Override
    public int hashCode() {
        return System.identityHashCode(this);
    }

    /**
     * @throws JsonParseException if something in it isn't understood, saying what and where
     */
    public static BodyFile read(JsonObject json) {
        only(json, PARTS, "");
        double[] rest = BodyChannel.standing();
        if (json.has("pose")) {
            JsonObject pose = object(json.get("pose"), "\"pose\"");
            known(pose, "\"pose\"");
            for (BodyChannel channel : BodyChannel.values()) {
                double[] numbers = numbers(pose, channel, "\"pose\"");
                if (numbers != null) {
                    System.arraycopy(numbers, 0, rest, channel.at(), numbers.length);
                }
            }
        }
        double blend =
                json.has("blend_seconds")
                        ? number(json.get("blend_seconds"), "\"blend_seconds\"", 0, 5)
                        : BLEND;
        if (!json.has("still")) {
            throw new JsonParseException("it needs a \"still\"");
        }
        return new BodyFile(
                round(json, "still", rest),
                json.has("moving") ? round(json, "moving", rest) : null,
                json.has("spent") ? round(json, "spent", rest) : null,
                blend * TICKS);
    }

    private static Round round(JsonObject json, String name, double[] rest) {
        String where = "\"" + name + "\"";
        JsonObject round = object(json.get(name), where);
        boolean way = name.equals("moving");
        String unit = way ? "blocks" : "seconds";
        only(round, way ? Set.of(unit, "keys") : Set.of(unit, "keys", "repeats"), where + ": ");
        if (!round.has(unit)) {
            throw new JsonParseException(where + " needs \"" + unit + "\"");
        }
        double length = number(round.get(unit), where + ", \"" + unit + "\"", 0.05, 600);
        boolean repeats = true;
        if (round.has("repeats")) {
            JsonElement value = round.get("repeats");
            if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isBoolean()) {
                throw new JsonParseException(where + ", \"repeats\" must be true or false");
            }
            repeats = value.getAsBoolean();
        }
        JsonElement list = round.get("keys");
        if (list == null || !list.isJsonArray() || list.getAsJsonArray().isEmpty()) {
            throw new JsonParseException(where + " needs \"keys\", a list of poses");
        }
        List<JsonObject> keys = new ArrayList<>();
        List<Double> times = new ArrayList<>();
        for (JsonElement element : list.getAsJsonArray()) {
            String which = where + ", key " + (keys.size() + 1);
            JsonObject key = object(element, which).deepCopy();
            if (!key.has("at")) {
                throw new JsonParseException(which + " needs an \"at\"");
            }
            double at = number(key.remove("at"), which + ", \"at\"", 0, 1);
            if (repeats && at == 1) {
                throw new JsonParseException(which + ": 1 is 0 again, as it repeats");
            }
            if (!times.isEmpty() && at <= times.getLast()) {
                throw new JsonParseException(which + " must come after the one before it");
            }
            known(key, which);
            keys.add(key);
            times.add(at);
        }
        Curve[] curves = new Curve[BodyChannel.SIZE];
        for (BodyChannel channel : BodyChannel.values()) {
            List<Double> at = new ArrayList<>();
            List<double[]> numbers = new ArrayList<>();
            for (int i = 0; i < keys.size(); i++) {
                double[] given = numbers(keys.get(i), channel, where + ", key " + (i + 1));
                if (given != null) {
                    at.add(times.get(i));
                    numbers.add(given);
                }
            }
            for (int n = 0; n < channel.size() && !at.isEmpty(); n++) {
                curves[channel.at() + n] = curve(at, numbers, n, repeats);
            }
        }
        return new Round(way ? length : length * TICKS, repeats, curves, rest);
    }

    /** One number's way through the keys that have it. */
    private static Curve curve(List<Double> at, List<double[]> numbers, int n, boolean repeats) {
        int count = at.size();
        // One that repeats goes on on both sides, so that nothing shows where it begins again.
        int around = repeats ? 2 : 0;
        double[] times = new double[count * (2 * around + 1)];
        double[][] points = new double[times.length][];
        for (int i = 0; i < times.length; i++) {
            times[i] = at.get(i % count) + i / count - around;
            points[i] = new double[] {numbers.get(i % count)[n]};
        }
        return new Curve(times, points);
    }

    private static void known(JsonObject json, String where) {
        Set<String> keys = new TreeSet<>();
        Arrays.stream(BodyChannel.values()).forEach(channel -> keys.add(channel.key()));
        only(json, keys, where + ": ");
    }

    private static void only(JsonObject json, Set<String> names, String where) {
        for (String name : json.keySet()) {
            if (!names.contains(name)) {
                throw new JsonParseException(
                        where + "there is no \"" + name + "\", only " + new TreeSet<>(names));
            }
        }
    }

    @Nullable
    private static double[] numbers(JsonObject json, BodyChannel channel, String where) {
        JsonElement value = json.get(channel.key());
        if (value == null) {
            return null;
        }
        String which = where + ", \"" + channel.key() + "\"";
        double most = channel.most();
        if (channel.size() == 1) {
            return new double[] {number(value, which, -most, most)};
        }
        if (!value.isJsonArray() || value.getAsJsonArray().size() != channel.size()) {
            throw new JsonParseException(which + " needs " + channel.size() + " numbers");
        }
        JsonArray array = value.getAsJsonArray();
        double[] numbers = new double[channel.size()];
        for (int i = 0; i < numbers.length; i++) {
            numbers[i] = number(array.get(i), which, -most, most);
        }
        return numbers;
    }

    private static double number(JsonElement json, String which, double least, double most) {
        if (!json.isJsonPrimitive() || !json.getAsJsonPrimitive().isNumber()) {
            throw new JsonParseException(which + " must be a number");
        }
        double number = json.getAsDouble();
        if (!(number >= least && number <= most)) {
            throw new JsonParseException(which + " must be from " + least + " to " + most);
        }
        return number;
    }

    private static JsonObject object(JsonElement json, String which) {
        if (!json.isJsonObject()) {
            throw new JsonParseException(which + " must be an object");
        }
        return json.getAsJsonObject();
    }
}
