package io.github.virtuouz.slop.poi.planner;

import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;

import io.github.virtuouz.slop.poi.planner.data.Purpose;
import io.github.virtuouz.slop.poi.planner.data.RoomType;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Stream;

/** Three very different places: up a tower, wide around a hall and down into a crypt. */
final class Samples {
    static final Map<String, Set<String>> TAGS =
            Map.of(
                    "samples:precious", Set.of("samples:treasury"),
                    "samples:cells", Set.of("samples:prison"),
                    "samples:grand", Set.of("samples:great_hall"),
                    "samples:service", Set.of("samples:kitchen", "samples:pantry"));

    private Samples() {}

    private static <T> Map<String, T> read(String folder, Codec<T> codec) {
        try (Stream<Path> files =
                Files.list(Path.of(Samples.class.getResource("/samples/" + folder).toURI()))) {
            Map<String, T> read = new TreeMap<>();
            for (Path file : files.toList()) {
                String name = file.getFileName().toString().replace(".json", "");
                read.put(
                        "samples:" + name,
                        Examples.read(codec, JsonParser.parseString(Files.readString(file))));
            }
            return read;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (URISyntaxException e) {
            throw new IllegalStateException(e);
        }
    }

    static Map<String, RoomType> rooms() {
        return read("room", RoomType.CODEC);
    }

    static Map<String, Purpose> purposes() {
        return read("purpose", Purpose.CODEC);
    }

    /** A catalog of these purposes and rooms, each purpose with a place of the same name. */
    static Catalog catalog(Map<String, Purpose> purposes, Map<String, RoomType> rooms) {
        Catalog.Files examples = Examples.files();
        var poi = examples.pois().get(Examples.id("watchtower"));
        Map<String, io.github.virtuouz.slop.poi.planner.data.Poi> pois = new TreeMap<>();
        purposes.keySet()
                .forEach(id ->
                        pois.put(
                                id,
                                new io.github.virtuouz.slop.poi.planner.data.Poi(
                                        id,
                                        poi.styles(),
                                        poi.histories(),
                                        poi.site(),
                                        poi.size(),
                                        1,
                                        poi.floors())));
        return Catalog.of(
                new Catalog.Files(
                        pois,
                        purposes,
                        rooms,
                        examples.styles(),
                        examples.histories(),
                        Map.of(
                                "slop_poi:line", Examples.shape("line"),
                                "slop_poi:hub", Examples.shape("hub"),
                                "slop_poi:net", Examples.shape("net")),
                        TAGS,
                        Map.of()),
                Examples.EVERYTHING);
    }

    static Recipe recipe(String name) {
        Catalog catalog = catalog(purposes(), rooms());
        if (!catalog.problems().isEmpty()) {
            throw new AssertionError(
                    catalog.problems().stream().map(Catalog.Problem::describe).toList());
        }
        return catalog.recipe("samples:" + name).orElseThrow();
    }

    static List<String> names() {
        return List.of("keep", "palace", "crypt");
    }
}
