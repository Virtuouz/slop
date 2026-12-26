package io.github.virtuouz.slop.poi.planner;

import static io.github.virtuouz.slop.poi.planner.Examples.id;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.poi.planner.data.Category;
import io.github.virtuouz.slop.poi.planner.data.History;
import io.github.virtuouz.slop.poi.planner.data.IntRange;
import io.github.virtuouz.slop.poi.planner.data.Poi;
import io.github.virtuouz.slop.poi.planner.data.Purpose;
import io.github.virtuouz.slop.poi.planner.data.RoomType;
import io.github.virtuouz.slop.poi.planner.data.SiteRules;
import io.github.virtuouz.slop.poi.planner.data.Style;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;

class DataFilesTest {
    @Test
    void whatIsLeftOutHasADefault() {
        RoomType room = Examples.read(RoomType.CODEC, Examples.json("room", "storeroom"));
        assertEquals(Category.STORAGE, room.category());
        assertEquals(IntRange.ANY, room.count());
        assertEquals(new IntRange(3, 7), room.size().width());
        assertEquals(List.of(), room.requires());
        assertEquals(List.of(), room.joins());
        History history = Examples.read(History.CODEC, new JsonObject());
        assertEquals(new History(0, List.of(), List.of(), 1), history);
    }

    @Test
    void rulesAreKeptAsWritten() {
        RoomType room = Examples.read(RoomType.CODEC, Examples.json("room", "lookout"));
        assertEquals("zone [\"core\"]", room.requires().get(0).toString());
        assertEquals(5, room.prefers().get(0).weight());
        assertEquals("end_of_main_route true", room.prefers().get(0).rules().get(0).toString());
        // And written again they read the same.
        var written = RoomType.CODEC.encodeStart(JsonOps.INSTANCE, room).getOrThrow();
        assertEquals(room, Examples.read(RoomType.CODEC, written));
    }

    @Test
    void mistakesNameTheirField() {
        fails(RoomType.CODEC, "room", "lookout", file -> file.remove("category"), "category");
        fails(
                RoomType.CODEC,
                "room",
                "lookout",
                file -> file.addProperty("category", "lounge"),
                "category: there is no category lounge");
        fails(
                RoomType.CODEC,
                "room",
                "lookout",
                file -> file.addProperty("prefer", true),
                "unknown field: prefer");
        fails(
                RoomType.CODEC,
                "room",
                "lookout",
                file -> file.getAsJsonObject("count").addProperty("max", "one"),
                "count: max: ");
        fails(
                RoomType.CODEC,
                "room",
                "lookout",
                file -> file.getAsJsonArray("prefers").get(0).getAsJsonObject().remove("weight"),
                "prefers: ");
        fails(
                Purpose.CODEC,
                "purpose",
                "watchtower",
                file -> file.getAsJsonObject("room_count").addProperty("min", 9),
                "room_count: min is larger than max");
        fails(
                Poi.CODEC,
                "poi",
                "watchtower",
                file -> file.getAsJsonObject("site").addProperty("biome", "minecraft:plains"),
                "site: unknown field: biome");
        fails(
                Style.CODEC,
                "style",
                "stone",
                file -> file.getAsJsonObject("blocks").remove("trim"),
                "blocks: no blocks for trim");
        fails(
                History.CODEC,
                "history",
                "abandoned",
                file -> file.addProperty("kind", "burnt"),
                "kind: there is no history burnt");
        fails(
                History.CODEC,
                "history",
                "abandoned",
                file -> file.addProperty("light", 2),
                "light: ");
    }

    private static <T> void fails(
            Codec<T> codec,
            String folder,
            String name,
            Consumer<JsonObject> spoil,
            String expected) {
        JsonObject file = Examples.json(folder, name).getAsJsonObject();
        spoil.accept(file);
        var error = codec.parse(JsonOps.INSTANCE, file).error();
        assertTrue(error.isPresent(), "Read without complaint: " + file);
        assertTrue(error.get().message().contains(expected), error.get().message());
    }

    @Test
    void theSitesConditionsAreRead() {
        JsonObject poi = Examples.json("poi", "watchtower").getAsJsonObject();
        poi.add(
                "site",
                JsonParser.parseString(
                        "{\"kind\": \"other:kind\", \"biomes\": [\"#is_forest\", \"plains\"],"
                                + " \"dimensions\": [\"overworld\"], \"min_y\": -20,"
                                + " \"settings\": {\"deep\": true}}"));
        SiteRules rules = Examples.read(Poi.CODEC, poi).site();
        assertEquals(List.of("#minecraft:is_forest", "minecraft:plains"), rules.biomes());
        assertEquals(List.of("minecraft:overworld"), rules.dimensions());
        assertEquals(Optional.of(-20), rules.minY());
        assertEquals(Optional.empty(), rules.maxY());
        assertTrue(rules.settings().get("deep").getAsBoolean());
    }

    @Test
    void anUnknownKindOfSiteLeavesOutThePoi() {
        Catalog.Files files = Examples.files();
        JsonObject poi = Examples.json("poi", "watchtower").getAsJsonObject();
        poi.getAsJsonObject("site").addProperty("kind", "slop_poi:sky");
        Catalog catalog =
                Catalog.of(
                        new Catalog.Files(
                                Map.of(id("watchtower"), Examples.read(Poi.CODEC, poi)),
                                files.purposes(),
                                files.rooms(),
                                files.styles(),
                                files.histories(),
                                files.shapes(),
                                files.roomTags(),
                                files.pieces()),
                        Examples.EVERYTHING);
        assertTrue(catalog.recipes().isEmpty());
        assertEquals(
                "site: there is no kind of site slop_poi:sky", catalog.problems().get(0).message());
    }

    @Test
    void countsThatNoMapCanHaveLeaveOutThePurpose() {
        JsonObject purpose = Examples.json("purpose", "watchtower").getAsJsonObject();
        // Six rooms can't fit on a route of two with one branch of one.
        purpose.add("room_count", JsonParser.parseString("{\"min\": 6, \"max\": 6}"));
        purpose.add("route_length", JsonParser.parseString("{\"min\": 2, \"max\": 2}"));
        Catalog.Files files = Examples.files();
        Catalog catalog =
                Catalog.of(
                        new Catalog.Files(
                                files.pois(),
                                Map.of(id("watchtower"), Examples.read(Purpose.CODEC, purpose)),
                                files.rooms(),
                                files.styles(),
                                files.histories(),
                                files.shapes(),
                                files.roomTags(),
                                files.pieces()),
                        Examples.EVERYTHING);
        assertTrue(catalog.recipes().isEmpty());
        assertTrue(
                catalog.problems().get(0).message().contains("don't fit together"),
                catalog.problems().toString());
    }

    @Test
    void joinedRoomsAndTagsReachTheRecipe() {
        Recipe recipe = Examples.recipe();
        assertEquals(id("kennel"), recipe.purpose().rooms().rare().get(0).id());
        assertEquals(3, recipe.rooms().size());
        assertTrue(recipe.roomTags().get(id("high")).contains(id("lookout")));
        assertEquals(List.of(), Catalog.of(Examples.files(), Examples.EVERYTHING).problems());
    }

    @Test
    void aMissingBlockLeavesOutTheStyleAndWhatNeedsIt() {
        Catalog catalog =
                Catalog.of(
                        Examples.files(),
                        new Catalog.Known(
                                block -> !block.equals("minecraft:cobblestone"),
                                mob -> true,
                                table -> true));
        assertTrue(catalog.recipes().isEmpty());
        List<String> lines = catalog.problems().stream().map(Catalog.Problem::describe).toList();
        assertTrue(
                lines.contains(
                        "data/slop_poi_test/slop_poi/style/stone.json is left out: blocks.base:"
                                + " there is no block minecraft:cobblestone"),
                lines.toString());
        assertTrue(
                lines.contains(
                        "data/slop_poi_test/slop_poi/poi/watchtower.json is left out: styles:"
                                + " none is left"),
                lines.toString());
    }

    @Test
    void aMissingRequiredRoomLeavesOutThePurposeButAnOptionalOneDoesNot() {
        Catalog.Files files = Examples.files();
        JsonObject purpose = Examples.json("purpose", "watchtower").getAsJsonObject();
        purpose.getAsJsonObject("rooms")
                .getAsJsonArray("optional")
                .add(JsonParser.parseString("{\"id\": \"other:room\"}"));
        Catalog more =
                Catalog.of(
                        new Catalog.Files(
                                files.pois(),
                                Map.of(id("watchtower"), Examples.read(Purpose.CODEC, purpose)),
                                files.rooms(),
                                files.styles(),
                                files.histories(),
                                files.shapes(),
                                files.roomTags(),
                                files.pieces()),
                        Examples.EVERYTHING);
        assertEquals(3, more.recipe(id("watchtower")).orElseThrow().rooms().size());
        var rooms = new java.util.HashMap<>(files.rooms());
        rooms.remove(id("lookout"));
        assertTrue(Catalog.of(withRooms(files, rooms), Examples.EVERYTHING).recipes().isEmpty());
    }

    private static Catalog.Files withRooms(
            Catalog.Files files, java.util.Map<String, RoomType> rooms) {
        return new Catalog.Files(
                files.pois(),
                files.purposes(),
                rooms,
                files.styles(),
                files.histories(),
                files.shapes(),
                files.roomTags(),
                files.pieces());
    }
}
