package io.github.virtuouz.slop.combat.impl.pose;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonPrimitive;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.combat.api.StepWay;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * How one kind of weapon moves, read from a resource pack: {@code
 * assets/<namespace>/slop_combat/animation/<moveset>.json}.
 *
 * @param ready how it is held in peace
 * @param fight how it is held in a fight
 * @param sprint how it is carried while sprinting
 * @param lights the light combo: the attacks of the main hand
 * @param others the light attacks of the other hand, of a pair
 * @param boths the light attacks of both hands at once, of a pair
 * @param heavies the heavy attack
 * @param block how it is held to block
 * @param perfect the jolt of a perfect block
 * @param weight how heavy it is in the hand, 0 to 1: how far the body goes ahead of it, and how far
 *     it lags behind in one's own view
 * @param pair how two of them move, or null
 */
public record AnimationSet(
        double[] ready,
        double[] fight,
        double[] sprint,
        List<Drawn> lights,
        List<Drawn> others,
        List<Drawn> boths,
        Drawn heavies,
        double[] block,
        double[] perfect,
        double weight,
        Map<String, Map<String, ResourceLocation>> guard,
        @Nullable Locomotion locomotion,
        @Nullable AnimationSet pair) {
    private static final Codec<Map<String, Map<String, ResourceLocation>>> GUARD =
            Codec.unboundedMap(
                    choice(Set.of("empty", "shield")),
                    Codec.unboundedMap(
                            choice(
                                    Set.of(
                                            "raise",
                                            "hold",
                                            "walk",
                                            "release",
                                            "recoil_light",
                                            "recoil_heavy",
                                            "perfect",
                                            "broken")),
                            ResourceLocation.CODEC));

    private static Codec<String> choice(Set<String> choices) {
        return Codec.STRING.validate(name ->
                choices.contains(name)
                        ? com.mojang.serialization.DataResult.success(name)
                        : com.mojang.serialization.DataResult.error(
                                () -> "Unknown guard key " + name));
    }

    /**
     * One attack, in each way that is drawn for it.
     *
     * @param ways by the choice it belongs to, or under none if it is the same for all
     */
    public record Drawn(Map<StepWay, Track> ways) {
        /** The one of this choice. If it isn't drawn, the first that is stands in for it. */
        Track toward(StepWay way) {
            Track own = ways.get(way);
            return own != null ? own : ways.values().iterator().next();
        }
    }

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
        Forearm.hold(PAIR);
    }

    private static final Set<String> PARTS =
            Set.of(
                    "ready",
                    "fight",
                    "sprint",
                    "light",
                    "heavy",
                    "block",
                    "perfect",
                    "weight",
                    "guard",
                    "locomotion",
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
                    "locomotion",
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
        put(pose, Channel.WALK, 1);
        put(pose, Channel.EMPTY_SWING, 0, 4, 9);
        Forearm.hold(pose);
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
        return light(hands, step, StepWay.NONE);
    }

    /**
     * @param way which of the attack's choices it is
     */
    public Track light(Hands hands, int step, StepWay way) {
        List<Drawn> attacks =
                switch (hands) {
                    case MAIN -> lights;
                    case OTHER -> others;
                    case BOTH -> boths;
                };
        return attacks.get(Math.floorMod(step, attacks.size())).toward(way);
    }

    /** The main hand's light attacks, one way each. */
    public List<Track> light() {
        return oneWay(lights);
    }

    public List<Track> other() {
        return oneWay(others);
    }

    public List<Track> both() {
        return oneWay(boths);
    }

    private static List<Track> oneWay(List<Drawn> attacks) {
        return attacks.stream().map(attack -> attack.toward(StepWay.NONE)).toList();
    }

    public Track heavy() {
        return heavy(StepWay.NONE);
    }

    public Track heavy(StepWay way) {
        return heavies.toward(way);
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
        double[] ready = pose(json, "ready", in.isEmpty() ? PLAIN : PAIR);
        double[] fight = pose(json, "fight", ready);
        List<Drawn> light = tracks(json, "light", in, fight);
        List<Drawn> other =
                json.has("other_light") ? tracks(json, "other_light", in, fight) : light;
        List<Drawn> both = json.has("both_light") ? tracks(json, "both_light", in, fight) : light;
        Drawn heavy =
                json.has("heavy") ? drawn(json.get("heavy"), in + "heavy", fight) : both.getLast();
        double[] block = pose(json, "block", fight);
        double weight = json.has("weight") ? number(json.get("weight"), in + "\"weight\"") : usual;
        if (!(weight >= 0 && weight <= 1)) {
            throw new JsonParseException(in + "\"weight\" must be from 0 to 1");
        }
        double[] perfect = pose(json, "perfect", block);
        return new AnimationSet(
                ready,
                fight,
                pose(json, "sprint", ready),
                light,
                other,
                both,
                heavy,
                block,
                perfect,
                weight,
                json.has("guard")
                        ? GUARD.parse(JsonOps.INSTANCE, json.get("guard"))
                                .getOrThrow(JsonParseException::new)
                        : Map.of(),
                json.has("locomotion")
                        ? Locomotion.read(json, !in.isEmpty(), ready, fight, block, perfect)
                        : null,
                json.has("pair")
                        ? read(object(json.get("pair"), "\"pair\""), "pair: ", PAIR_PARTS, weight)
                        : null);
    }

    private static List<Drawn> tracks(JsonObject json, String name, String in, double[] rest) {
        JsonElement attacks = json.get(name);
        if (attacks == null || !attacks.isJsonArray() || attacks.getAsJsonArray().isEmpty()) {
            throw new JsonParseException(in + "\"" + name + "\" must be a list of attacks");
        }
        List<Drawn> tracks = new ArrayList<>();
        for (JsonElement attack : attacks.getAsJsonArray()) {
            String which = in + name.replace('_', ' ') + " attack " + (tracks.size() + 1);
            tracks.add(drawn(attack, which, rest));
        }
        return List.copyOf(tracks);
    }

    // A list of keys, or one for each choice.
    private static Drawn drawn(JsonElement json, String where, double[] rest) {
        if (!json.isJsonObject()) {
            return new Drawn(Map.of(StepWay.NONE, track(json, where, rest)));
        }
        Map<StepWay, Track> ways = new EnumMap<>(StepWay.class);
        JsonObject given = json.getAsJsonObject();
        for (String name : given.keySet()) {
            StepWay way =
                    StepWay.CODEC
                            .parse(JsonOps.INSTANCE, new JsonPrimitive(name))
                            .getOrThrow(e -> new JsonParseException(where + ": " + e));
            ways.put(way, track(given.get(name), where + ", " + name, rest));
        }
        if (ways.isEmpty()) {
            throw new JsonParseException(where + " must be a list of keys, or one for each way");
        }
        return new Drawn(ways);
    }

    static double[] pose(JsonObject json, String name, double[] rest) {
        double[] pose = rest.clone();
        if (json.has(name)) {
            Map<Channel, double[]> given = channels(object(json.get(name), name), name);
            given.forEach((channel, numbers) -> put(pose, channel, numbers));
            Forearm.keepHold(pose, rest);
            Edge.keep(pose, rest, given);
            Forearm.hold(pose);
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

    static double number(JsonElement json, String which) {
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
