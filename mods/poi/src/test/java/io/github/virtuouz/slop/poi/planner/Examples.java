package io.github.virtuouz.slop.poi.planner;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.poi.planner.data.History;
import io.github.virtuouz.slop.poi.planner.data.Poi;
import io.github.virtuouz.slop.poi.planner.data.Purpose;
import io.github.virtuouz.slop.poi.planner.data.RoomType;
import io.github.virtuouz.slop.poi.planner.data.Shape;
import io.github.virtuouz.slop.poi.planner.data.Style;
import io.github.virtuouz.slop.poi.planner.plan.Facing;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** The example files that the in-game tests load, read without the game. */
final class Examples {
    static final Catalog.Known EVERYTHING = new Catalog.Known(id -> true, id -> true, id -> true);
    static final Site SITE = new Site("slop_poi:surface", 20, 20, 40, Facing.SOUTH, List.of());

    /** Up to the rooms, for places that are not made to fit the example site. */
    static final Planner ROOMS =
            new Planner(List.of(new ThemeStep(), new MapStep(), new RoomStep()));

    private Examples() {}

    static String id(String name) {
        return "slop_poi_test:" + name;
    }

    static JsonElement json(String folder, String name) {
        Path file =
                Path.of(
                        System.getProperty("slop.poi.examples"),
                        "slop_poi_test",
                        "slop_poi",
                        folder,
                        name + ".json");
        try {
            return JsonParser.parseString(java.nio.file.Files.readString(file));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static <T> T read(Codec<T> codec, JsonElement json) {
        return codec.parse(JsonOps.INSTANCE, json).getOrThrow(AssertionError::new);
    }

    private static <T> T read(Codec<T> codec, String folder, String name) {
        return read(codec, json(folder, name));
    }

    /** A shape that the mod ships. */
    static Shape shape(String name) {
        String path = "/data/slop_poi/slop_poi/shape/" + name + ".json";
        try (var in = Examples.class.getResourceAsStream(path)) {
            return read(
                    Shape.CODEC,
                    JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static Catalog.Files files() {
        return new Catalog.Files(
                Map.of(id("watchtower"), read(Poi.CODEC, "poi", "watchtower")),
                Map.of(id("watchtower"), read(Purpose.CODEC, "purpose", "watchtower")),
                Map.of(
                        id("lookout"), read(RoomType.CODEC, "room", "lookout"),
                        id("storeroom"), read(RoomType.CODEC, "room", "storeroom"),
                        id("kennel"), read(RoomType.CODEC, "room", "kennel")),
                Map.of(id("stone"), read(Style.CODEC, "style", "stone")),
                Map.of(
                        id("abandoned"), read(History.CODEC, "history", "abandoned"),
                        id("watched"), read(History.CODEC, "history", "watched")),
                Map.of("slop_poi:line", shape("line")),
                Map.of(id("high"), Set.of(id("lookout"))),
                // The lookout's piece; what it is built of only matters in the game.
                Map.of(
                        id("spyglass_table"),
                        new io.github.virtuouz.slop.poi.planner.data.Piece(
                                io.github.virtuouz.slop.poi.planner.data.Piece.At.WALL,
                                new io.github.virtuouz.slop.poi.planner.data.IntRange(1, 1),
                                false,
                                List.of())));
    }

    static Recipe recipe() {
        return recipe("watchtower");
    }

    /** Any of the example places. */
    static Recipe recipe(String place) {
        Catalog.Files files = files();
        Catalog catalog =
                Catalog.of(
                        new Catalog.Files(
                                Map.of(id(place), read(Poi.CODEC, "poi", place)),
                                files.purposes(),
                                files.rooms(),
                                files.styles(),
                                files.histories(),
                                files.shapes(),
                                files.roomTags(),
                                files.pieces()),
                        EVERYTHING);
        return catalog.recipe(id(place)).orElseThrow();
    }
}
