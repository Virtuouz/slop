package io.github.virtuouz.slop.combat.impl.pose;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * How one kind of weapon moves, read from a resource pack: {@code
 * assets/<namespace>/slop_combat/animation/<moveset>.json}.
 *
 * @param ready how it is held in peace
 * @param fight how it is held in a fight
 * @param sprint how it is carried while sprinting
 * @param light the light combo
 * @param heavy the heavy attack
 * @param block how it is held to block
 * @param perfect the jolt of a perfect block
 */
public record AnimationSet(
        double[] ready,
        double[] fight,
        double[] sprint,
        List<Track> light,
        Track heavy,
        double[] block,
        double[] perfect) {
    /** Standing as the game does, with a weapon in the hand. A file's ready pose changes this. */
    private static final double[] PLAIN = plain();

    private static final Set<String> PARTS =
            Set.of("ready", "fight", "sprint", "light", "heavy", "block", "perfect");

    private static double[] plain() {
        double[] pose = new double[Channel.SIZE];
        put(pose, Channel.HAND, 6.5, 12.5, 2.5);
        put(pose, Channel.BLADE, 0, 40);
        put(pose, Channel.FLAT, 1, 0, 0);
        put(pose, Channel.OTHER_HAND, -6.5, 12.2, 1);
        put(pose, Channel.FRONT_FOOT, -2, 0, 0.5);
        put(pose, Channel.REAR_FOOT, 2, 0, -0.5);
        put(pose, Channel.VIEW_HAND, 0.5, -0.42, 0.72);
        put(pose, Channel.VIEW_BLADE, -14, 62);
        put(pose, Channel.VIEW_FLAT, 0.8, 0.2, -0.5);
        put(pose, Channel.AIM, 0.3);
        return pose;
    }

    private static void put(double[] pose, Channel channel, double... numbers) {
        System.arraycopy(numbers, 0, pose, channel.at(), numbers.length);
    }

    /** The light attack at this place of the combo. */
    public Track light(int step) {
        return light.get(Math.floorMod(step, light.size()));
    }

    /**
     * @throws JsonParseException if something in it isn't understood, saying what and where
     */
    public static AnimationSet read(JsonObject json) {
        for (String name : json.keySet()) {
            if (!PARTS.contains(name)) {
                throw new JsonParseException("there is no \"" + name + "\", only " + PARTS);
            }
        }
        double[] ready = pose(json, "ready", PLAIN);
        double[] fight = pose(json, "fight", ready);
        List<Track> light = new ArrayList<>();
        JsonElement attacks = json.get("light");
        if (attacks == null || !attacks.isJsonArray() || attacks.getAsJsonArray().isEmpty()) {
            throw new JsonParseException("\"light\" must be a list of attacks");
        }
        for (JsonElement attack : attacks.getAsJsonArray()) {
            light.add(track(attack, "light attack " + (light.size() + 1), fight));
        }
        Track heavy =
                json.has("heavy") ? track(json.get("heavy"), "heavy", fight) : light.getLast();
        double[] block = pose(json, "block", fight);
        return new AnimationSet(
                ready,
                fight,
                pose(json, "sprint", ready),
                List.copyOf(light),
                heavy,
                block,
                pose(json, "perfect", block));
    }

    private static double[] pose(JsonObject json, String name, double[] rest) {
        double[] pose = rest.clone();
        if (json.has(name)) {
            channels(object(json.get(name), name), name)
                    .forEach((channel, numbers) -> put(pose, channel, numbers));
        }
        return pose;
    }

    private static Track track(JsonElement json, String where, double[] rest) {
        if (!json.isJsonArray() || json.getAsJsonArray().isEmpty()) {
            throw new JsonParseException(where + " must be a list of keys");
        }
        List<Track.Key> keys = new ArrayList<>();
        for (JsonElement element : json.getAsJsonArray()) {
            String which = where + ", key " + (keys.size() + 1);
            JsonObject key = object(element, which).deepCopy();
            if (!key.has("at")) {
                throw new JsonParseException(which + " needs an \"at\"");
            }
            double at = number(key.remove("at"), which + ", \"at\"");
            if (at < Track.PRESSED || at > Track.END) {
                throw new JsonParseException(which + ": \"at\" must be from -1 to 2");
            }
            if (!keys.isEmpty() && at <= keys.getLast().at()) {
                throw new JsonParseException(which + " must come after the one before it");
            }
            keys.add(new Track.Key(at, channels(key, which)));
        }
        return new Track(keys, rest);
    }

    private static Map<Channel, double[]> channels(JsonObject json, String where) {
        Map<Channel, double[]> channels = new EnumMap<>(Channel.class);
        for (Channel channel : Channel.values()) {
            JsonElement value = json.get(channel.key());
            if (value != null) {
                channels.put(channel, numbers(value, channel, where));
            }
        }
        if (channels.size() < json.size()) {
            for (String name : json.keySet()) {
                if (channels.keySet().stream().noneMatch(channel -> channel.key().equals(name))) {
                    throw new JsonParseException(where + ": there is no \"" + name + "\"");
                }
            }
        }
        return channels;
    }

    private static double[] numbers(JsonElement json, Channel channel, String where) {
        String which = where + ", \"" + channel.key() + "\"";
        if (channel.size() == 1) {
            return new double[] {within(number(json, which), channel, 0, which)};
        }
        if (!json.isJsonArray() || json.getAsJsonArray().size() != channel.size()) {
            throw new JsonParseException(which + " needs " + channel.size() + " numbers");
        }
        JsonArray array = json.getAsJsonArray();
        double[] numbers = new double[channel.size()];
        for (int i = 0; i < numbers.length; i++) {
            numbers[i] = within(number(array.get(i), which), channel, i, which);
        }
        return numbers;
    }

    private static double within(double number, Channel channel, int i, String which) {
        double most = channel.most(i);
        if (!(Math.abs(number) <= most)) {
            throw new JsonParseException(which + ": " + number + " is more than " + most);
        }
        return number;
    }

    private static double number(JsonElement json, String which) {
        if (!json.isJsonPrimitive() || !json.getAsJsonPrimitive().isNumber()) {
            throw new JsonParseException(which + " must be a number");
        }
        return json.getAsDouble();
    }

    private static JsonObject object(JsonElement json, String which) {
        if (!json.isJsonObject()) {
            throw new JsonParseException(which + " must be an object");
        }
        return json.getAsJsonObject();
    }
}
