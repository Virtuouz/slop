package io.github.virtuouz.slop.poi.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Whoever is in a place counts as one group for loot and mobs only if its structure is in Slop
 * Core's tag. A place that is left out looks right and is wrong, so this finds it.
 */
class SharedPlaceTest {
    private static final String TAG = "slop_core/tags/worldgen/structure/shared_place.json";

    @Test
    void ourPlacesAreShared() throws IOException {
        everyPlaceIsShared("main/resources/data");
    }

    @Test
    void theTestCastlesAreShared() throws IOException {
        everyPlaceIsShared("test/resources/castle/data");
    }

    private static void everyPlaceIsShared(String folder) throws IOException {
        // From src/gametest/resources/data up to src.
        Path data =
                Path.of(System.getProperty("slop.poi.examples"))
                        .resolve("../../..")
                        .resolve(folder);
        Set<String> places = places(data);
        assertFalse(places.isEmpty());
        Set<String> shared = new TreeSet<>();
        read(data.resolve(TAG))
                .getAsJsonArray("values")
                .forEach(id -> shared.add(id.getAsString()));
        assertEquals(places, shared);
    }

    private static Set<String> places(Path data) throws IOException {
        Set<String> places = new TreeSet<>();
        try (Stream<Path> namespaces = Files.list(data)) {
            for (Path namespace : namespaces.toList()) {
                Path structures = namespace.resolve("worldgen/structure");
                if (!Files.isDirectory(structures)) {
                    continue;
                }
                try (Stream<Path> files = Files.walk(structures)) {
                    for (Path file : files.filter(f -> f.toString().endsWith(".json")).toList()) {
                        if (read(file).get("type").getAsString().equals("slop_poi:place")) {
                            String path = structures.relativize(file).toString().replace('\\', '/');
                            places.add(
                                    namespace.getFileName()
                                            + ":"
                                            + path.substring(0, path.length() - ".json".length()));
                        }
                    }
                }
            }
        }
        return places;
    }

    private static JsonObject read(Path file) throws IOException {
        return JsonParser.parseString(Files.readString(file)).getAsJsonObject();
    }
}
