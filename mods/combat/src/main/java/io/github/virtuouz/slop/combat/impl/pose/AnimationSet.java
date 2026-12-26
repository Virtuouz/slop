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
import java.util.TreeSet;
import org.jetbrains.annotations.Nullable;

/**
 * How one kind of weapon moves, read from a resource pack: {@code
 * assets/<namespace>/slop_combat/animation/<moveset>.json}.
 *
 * @param ready how it is held in peace
 * @param fight how it is held in a fight
 * @param sprint how it is carried while sprinting
 * @param light the light combo: the attacks of the main hand
 * @param other the light attacks of the other hand, of a pair
 * @param both the light attacks of both hands at once, of a pair
 * @param heavy the heavy attack
 * @param block how it is held to block
 * @param perfect the jolt of a perfect block
 * @param weight how heavy it is in the hand, 0 to 1: how far the body goes ahead of it, and how far
 *     it lags behind in one's own view
 * @param shaft whether it says where two hands hold it
 * @param pair how two of them move, or null
 */
public record AnimationSet(
        double[] ready,
        double[] fight,
        double[] sprint,
        List<Track> light,
        List<Track> other,
        List<Track> both,
        Track heavy,
        double[] block,
        double[] perfect,
        double weight,
        boolean shaft,
        @Nullable AnimationSet pair) {
    /** Which hands strike a light attack. */
    public enum Hands {
        MAIN,
        OTHER,
        BOTH
    }

    /** Standing as the game does, with a weapon in the hand. A file's ready pose changes this. */
    private static final double[] PLAIN = plain();

    /** The same with one in each hand: the other hand isn't on the main one's. */
    private static final double[] PAIR = plain();

    static {
        PAIR[Channel.HOLD.at() + 2] = 0;
        Forearm.hold(PAIR, false);
    }

    private static final Set<String> PARTS =
            Set.of(
                    "ready", "fight", "sprint", "light", "heavy", "block", "perfect", "weight",
                    "pair");
    private static final Set<String> PAIR_PARTS =
            Set.of(
                    "ready",
                    "fight",
                    "sprint",
                    "light",
                    "other_light",
                    "both_light",
                    "heavy",
                    "block",
                    "perfect",
                    "weight");

    private static double[] plain() {
        double[] pose = new double[Channel.SIZE];
        put(pose, Channel.HAND, 6.5, 12.5, 2.5);
        put(pose, Channel.BLADE, Channel.BLADE.numbers(0, 40));
        put(pose, Channel.FLAT, 1, 0, 0);
        put(pose, Channel.OTHER_HAND, -6.5, 12.2, 1);
        put(pose, Channel.OTHER_BLADE, Channel.OTHER_BLADE.numbers(0, 40));
        put(pose, Channel.OTHER_FLAT, -1, 0, 0);
        put(pose, Channel.HOLD, 0.3, -0.12, 1);
        put(pose, Channel.FRONT_FOOT, -2, 0, 0.5);
        put(pose, Channel.REAR_FOOT, 2, 0, -0.5);
        // Upright, as the game shows a sword, whose blade points 0 aside and 110 up. A little
        // higher than there, so that the hand is seen.
        put(pose, Channel.VIEW_HAND, 0.61, -0.48, 0.77);
        put(pose, Channel.VIEW_BLADE, Channel.VIEW_BLADE.numbers(-3, 109));
        put(pose, Channel.VIEW_FLAT, 1, 0, 0);
        put(pose, Channel.VIEW_OTHER, -0.61, -0.48, 0.77);
        put(pose, Channel.VIEW_OTHER_BLADE, Channel.VIEW_OTHER_BLADE.numbers(3, 109));
        put(pose, Channel.VIEW_OTHER_FLAT, -1, 0, 0);
        put(pose, Channel.AIM, 0.3);
        Forearm.hold(pose, false);
        return pose;
    }

    private static void put(double[] pose, Channel channel, double... numbers) {
        System.arraycopy(numbers, 0, pose, channel.at(), numbers.length);
    }

    /** Each file is read once, and what is kept for it is looked up often. */
    @Override
    public boolean equals(Object other) {
        return this == other;
    }

    @Override
    public int hashCode() {
        return System.identityHashCode(this);
    }

    /**
     * The light attack at this place of the combo.
     *
     * @param step its place among the attacks of the same hands
     */
    public Track light(Hands hands, int step) {
        List<Track> attacks =
                switch (hands) {
                    case MAIN -> light;
                    case OTHER -> other;
                    case BOTH -> both;
                };
        return attacks.get(Math.floorMod(step, attacks.size()));
    }

    /**
     * @throws JsonParseException if something in it isn't understood, saying what and where
     */
    public static AnimationSet read(JsonObject json) {
        return read(json, "", PARTS, 0.35);
    }

    private static AnimationSet read(JsonObject json, String in, Set<String> parts, double usual) {
        for (String name : json.keySet()) {
            if (!parts.contains(name)) {
                throw new JsonParseException(
                        in + "there is no \"" + name + "\", only " + new TreeSet<>(parts));
            }
        }
        boolean shaft =
                json.has("ready") && object(json.get("ready"), "ready").has(Channel.HOLD.key());
        double[] ready = pose(json, "ready", in.isEmpty() ? PLAIN : PAIR, shaft);
        double[] fight = pose(json, "fight", ready, shaft);
        List<Track> light = tracks(json, "light", in, fight);
        List<Track> other =
                json.has("other_light") ? tracks(json, "other_light", in, fight) : light;
        List<Track> both = json.has("both_light") ? tracks(json, "both_light", in, fight) : light;
        Track heavy =
                json.has("heavy") ? track(json.get("heavy"), in + "heavy", fight) : both.getLast();
        double[] block = pose(json, "block", fight, shaft);
        double weight = json.has("weight") ? number(json.get("weight"), in + "\"weight\"") : usual;
        if (!(weight >= 0 && weight <= 1)) {
            throw new JsonParseException(in + "\"weight\" must be from 0 to 1");
        }
        return new AnimationSet(
                ready,
                fight,
                pose(json, "sprint", ready, shaft),
                light,
                other,
                both,
                heavy,
                block,
                pose(json, "perfect", block, shaft),
                weight,
                shaft,
                json.has("pair")
                        ? read(object(json.get("pair"), "\"pair\""), "pair: ", PAIR_PARTS, weight)
                        : null);
    }

    private static List<Track> tracks(JsonObject json, String name, String in, double[] rest) {
        JsonElement attacks = json.get(name);
        if (attacks == null || !attacks.isJsonArray() || attacks.getAsJsonArray().isEmpty()) {
            throw new JsonParseException(in + "\"" + name + "\" must be a list of attacks");
        }
        List<Track> tracks = new ArrayList<>();
        for (JsonElement attack : attacks.getAsJsonArray()) {
            String which = in + name.replace('_', ' ') + " attack " + (tracks.size() + 1);
            tracks.add(track(attack, which, rest));
        }
        return List.copyOf(tracks);
    }

    private static double[] pose(
            JsonObject json, String name, double[] rest, boolean shaft) {
        double[] pose = rest.clone();
        if (json.has(name)) {
            Map<Channel, double[]> given = channels(object(json.get(name), name), name);
            given.forEach((channel, numbers) -> put(pose, channel, numbers));
            Edge.keep(pose, rest, given);
            Forearm.hold(pose, shaft);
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
        return new Track(List.copyOf(keys), rest);
    }

    private static Map<Channel, double[]> channels(JsonObject json, String where) {
        Map<Channel, double[]> channels = new EnumMap<>(Channel.class);
        for (Channel channel : Channel.values()) {
            JsonElement value = json.get(channel.key());
            if (value != null) {
                channels.put(channel, channel.numbers(numbers(value, channel, where)));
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
        if (!json.isJsonArray() || json.getAsJsonArray().size() != channel.given()) {
            throw new JsonParseException(which + " needs " + channel.given() + " numbers");
        }
        JsonArray array = json.getAsJsonArray();
        double[] numbers = new double[channel.given()];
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
