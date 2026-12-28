package io.github.virtuouz.slop.poi.planner.data;

import com.google.gson.JsonElement;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.poi.planner.plan.SpotFacts;
import io.github.virtuouz.slop.poi.planner.plan.Zone;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiPredicate;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * The conditions that {@code requires} and {@code prefers} can name. Code adds more with {@link
 * #register}, before the data packs are read.
 */
public final class Conditions {
    private static final Map<String, Function<JsonElement, DataResult<Check>>> ALL =
            new ConcurrentHashMap<>();

    private Conditions() {}

    /** A condition whose value the codec reads and checks. */
    public static <V> void register(String name, Codec<V> codec, Function<V, Check> check) {
        if (ALL.putIfAbsent(name, json -> codec.parse(JsonOps.INSTANCE, json).map(check)) != null) {
            throw new IllegalArgumentException("There already is a condition " + name);
        }
    }

    static DataResult<Rule> read(String name, JsonElement value) {
        Function<JsonElement, DataResult<Check>> reader = ALL.get(name);
        if (reader == null) {
            return DataResult.error(() ->
                    "there is no condition "
                            + name
                            + ", only "
                            + String.join(", ", new TreeMap<>(ALL).keySet()));
        }
        return reader.apply(value)
                .mapError(error -> name + ": " + error)
                .map(check -> new Rule(name, value.deepCopy(), check));
    }

    private static final Codec<String> ROOM =
            Codec.STRING.comapFlatMap(
                    text ->
                            text.startsWith("#")
                                    ? Fields.ID
                                            .parse(JsonOps.INSTANCE, json(text.substring(1)))
                                            .map(id -> "#" + id)
                                    : Fields.ID.parse(JsonOps.INSTANCE, json(text)),
                    text -> text);

    /** Room ids and {@code #} tags. */
    static final Codec<List<String>> ROOMS = ROOM.listOf(1, Integer.MAX_VALUE);

    private static final Codec<Zone> ZONE =
            Codec.STRING
                    .validate(name ->
                            Checks.oneOf(
                                    name, List.of("entrance", "public", "private", "core"), "zone"))
                    .xmap(
                            name -> Zone.valueOf(name.toUpperCase(Locale.ROOT)),
                            zone -> zone.name().toLowerCase(Locale.ROOT));

    private record Near(List<String> rooms, int max) {
        static final Codec<Near> CODEC =
                Fields.strict(
                        RecordCodecBuilder.mapCodec(instance ->
                                instance.group(
                                                Fields.required(ROOMS, "rooms")
                                                        .forGetter(Near::rooms),
                                                Fields.required(Codec.intRange(1, 127), "max")
                                                        .forGetter(Near::max))
                                        .apply(instance, Near::new)));
    }

    private static JsonElement json(String text) {
        return new com.google.gson.JsonPrimitive(text);
    }

    /** A condition that is true or false of a spot, and the value says which is wanted. */
    private static void flag(String name, Predicate<Place> test) {
        register(name, Codec.BOOL, wanted -> place -> test.test(place) == wanted);
    }

    private static void range(String name, Function<Place, Integer> value) {
        register(
                name,
                IntRange.open(),
                range ->
                        place -> {
                            int found = value.apply(place);
                            return found >= range.min() && found <= range.max();
                        });
    }

    private static void rooms(
            String name, Check.Looks looks, BiPredicate<Place, List<String>> test) {
        register(name, ROOMS, rooms -> check(looks, rooms, place -> test.test(place, rooms)));
    }

    private static Check check(Check.Looks looks, List<String> rooms, Predicate<Place> test) {
        return new Check() {
            @Override
            public boolean holds(Place place) {
                return test.test(place);
            }

            @Override
            public Looks looks() {
                return looks;
            }

            @Override
            public List<String> rooms() {
                return rooms;
            }
        };
    }

    private static boolean anywhere(Place place, Predicate<SpotFacts> test) {
        for (SpotFacts other : place.all()) {
            if (other.spot() != place.spot().spot() && test.test(other)) {
                return true;
            }
        }
        return false;
    }

    /** A condition on the laid out room, false while there is none. */
    private static <V> void space(
            String name,
            Codec<V> codec,
            Check.Looks looks,
            Function<V, Predicate<Place.Space>> test) {
        register(
                name,
                codec,
                value -> {
                    Predicate<Place.Space> holds = test.apply(value);
                    return check(
                            looks,
                            List.of(),
                            place -> place.space() != null && holds.test(place.space()));
                });
    }

    /** Both ends included, either may be left out, and below the entrance is less than 0. */
    private static final Codec<IntRange> FLOORS =
            Fields.strict(
                    RecordCodecBuilder.mapCodec(instance ->
                            instance.group(
                                            Fields.optional(Codec.intRange(-16, 16), "min", -16)
                                                    .forGetter(IntRange::min),
                                            Fields.optional(Codec.intRange(-16, 16), "max", 16)
                                                    .forGetter(IntRange::max))
                                    .apply(instance, IntRange::new)));

    private static boolean in(IntRange range, int value) {
        return value >= range.min() && value <= range.max();
    }

    static {
        space("floor", FLOORS, Check.Looks.AT_THE_FLOOR, range -> room -> in(range, room.floor()));
        space(
                "top_floor",
                Codec.BOOL,
                Check.Looks.AT_THE_FLOOR,
                wanted -> room -> room.top() == wanted);
        space(
                "lowest_floor",
                Codec.BOOL,
                Check.Looks.AT_THE_FLOOR,
                wanted -> room -> room.bottom() == wanted);
        space(
                "area",
                IntRange.open(),
                Check.Looks.AT_THE_ROOM,
                range -> room -> in(range, room.width() * room.length()));
        space(
                "height",
                IntRange.open(),
                Check.Looks.AT_THE_ROOM,
                range -> room -> in(range, room.height()));
        space(
                "outer_wall",
                Codec.BOOL,
                Check.Looks.AT_THE_ROOM,
                wanted -> room -> room.outerWall() == wanted);
        space(
                "largest_room",
                Codec.BOOL,
                Check.Looks.AT_THE_ROOM,
                wanted -> room -> room.largest() == wanted);
        register("zone", ZONE.listOf(1, 4), zones -> place -> zones.contains(place.spot().zone()));
        register(
                "depth",
                Fields.strict(
                        RecordCodecBuilder.<double[]>mapCodec(instance ->
                                instance.group(
                                                Fields.optional(Codec.doubleRange(0, 1), "min", 0.0)
                                                        .forGetter((double[] d) -> d[0]),
                                                Fields.optional(Codec.doubleRange(0, 1), "max", 1.0)
                                                        .forGetter((double[] d) -> d[1]))
                                        .apply(instance, (min, max) -> new double[] {min, max}))),
                range ->
                        place ->
                                place.spot().depth() >= range[0]
                                        && place.spot().depth() <= range[1]);
        range("rooms_from_entrance", place -> place.spot().roomsFromEntrance());
        range("doors", place -> place.spot().doors());
        flag("main_route", place -> place.spot().mainRoute());
        flag("end_of_main_route", Place::goal);
        flag("dead_end", place -> place.spot().deadEnd());
        flag("in_loop", place -> place.spot().inLoop());
        flag("behind_lock", place -> place.spot().behindLock());
        flag("hidden", place -> place.spot().hidden());
        flag(
                "passed_through",
                place ->
                        anywhere(
                                place,
                                other -> other.passesThrough().contains(place.spot().spot())));
        flag(
                "way_to_public",
                place ->
                        anywhere(
                                place,
                                other ->
                                        other.zone() == Zone.PUBLIC
                                                && other.passesThrough()
                                                        .contains(place.spot().spot())));
        rooms(
                "next_to",
                Check.Looks.FOR_ROOMS,
                (place, rooms) ->
                        place.spot().neighbors().stream()
                                .anyMatch(other -> place.is(other, rooms)));
        rooms(
                "not_next_to",
                Check.Looks.AGAINST_ROOMS,
                (place, rooms) ->
                        place.spot().neighbors().stream()
                                .noneMatch(other -> place.is(other, rooms)));
        rooms(
                "reached_through",
                Check.Looks.FOR_ROOMS,
                (place, rooms) -> !place.reachableWithout(rooms));
        rooms("not_reached_through", Check.Looks.AGAINST_ROOMS, Place::reachableWithout);
        rooms(
                "after",
                Check.Looks.FOR_ROOMS,
                (place, rooms) ->
                        anywhere(
                                place,
                                other ->
                                        other.roomsFromEntrance() < place.spot().roomsFromEntrance()
                                                && place.is(other.spot(), rooms)));
        register(
                "near",
                Near.CODEC,
                near ->
                        check(
                                Check.Looks.FOR_ROOMS,
                                near.rooms(),
                                place ->
                                        anywhere(
                                                place,
                                                other ->
                                                        place.stepsTo(other.spot()) <= near.max()
                                                                && place.is(
                                                                        other.spot(),
                                                                        near.rooms()))));
    }
}
