package io.github.virtuouz.slop.poi.world;

import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.poi.planner.Catalog;
import io.github.virtuouz.slop.poi.planner.Planner;
import io.github.virtuouz.slop.poi.planner.Recipe;
import io.github.virtuouz.slop.poi.planner.Site;
import io.github.virtuouz.slop.poi.planner.data.History;
import io.github.virtuouz.slop.poi.planner.data.Poi;
import io.github.virtuouz.slop.poi.planner.data.Purpose;
import io.github.virtuouz.slop.poi.planner.data.RoomType;
import io.github.virtuouz.slop.poi.planner.data.Shape;
import io.github.virtuouz.slop.poi.planner.data.Style;
import io.github.virtuouz.slop.poi.planner.plan.Facing;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.IntBinaryOperator;
import java.util.stream.Stream;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Styled example places for the tests of the outside, in {@code outside/} of the test resources.
 * They are not in a data pack, so no world gets them.
 */
public final class OutsideSamples {
    private static final Catalog CATALOG = load();

    private OutsideSamples() {}

    public static Catalog catalog() {
        return CATALOG;
    }

    static Recipe recipe(String poi) {
        return CATALOG.recipe("samples:" + poi)
                .orElseThrow(() -> new AssertionError(CATALOG.problems()));
    }

    /**
     * @param ground the first free y of a column, counted from the floor's block, or null for flat
     */
    static Site site(Recipe recipe, int side, long seed, IntBinaryOperator ground) {
        List<Integer> heights = new ArrayList<>();
        for (int z = 0; ground != null && z < side; z++) {
            for (int x = 0; x < side; x++) {
                heights.add(ground.applyAsInt(x, z) - 1);
            }
        }
        return new Site(
                recipe.poi().site().kind(),
                side,
                side,
                recipe.poi().size().height().max(),
                Facing.values()[(int) Math.floorMod(seed, 4L)],
                heights);
    }

    static Planner.Result plan(Recipe recipe, Site site, long seed) {
        return Planner.standard().plan(recipe, site, seed);
    }

    /** A saved place as the mod wrote it before it built an outside. */
    static String older() {
        try {
            return Files.readString(find("slop_poi_test", "outside/saved149.json"));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static Path find(String mod, String path) {
        return FabricLoader.getInstance()
                .getModContainer(mod)
                .orElseThrow()
                .findPath(path)
                .orElseThrow();
    }

    private static <T> Map<String, T> read(Path folder, String namespace, Codec<T> codec) {
        try (Stream<Path> files = Files.list(folder)) {
            Map<String, T> read = new TreeMap<>();
            for (Path file : files.toList()) {
                String name = file.getFileName().toString().replace(".json", "");
                read.put(
                        namespace + ":" + name,
                        codec.parse(
                                        JsonOps.INSTANCE,
                                        JsonParser.parseString(Files.readString(file)))
                                .getOrThrow(error -> new AssertionError(file + ": " + error)));
            }
            return read;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static Catalog load() {
        Path data = find("slop_poi_test", "outside/slop_poi");
        return Catalog.of(
                new Catalog.Files(
                        read(data.resolve("poi"), "samples", Poi.CODEC),
                        read(data.resolve("purpose"), "samples", Purpose.CODEC),
                        read(data.resolve("room"), "samples", RoomType.CODEC),
                        read(data.resolve("style"), "samples", Style.CODEC),
                        read(data.resolve("history"), "samples", History.CODEC),
                        read(
                                find("slop_poi", "data/slop_poi/slop_poi/shape"),
                                "slop_poi",
                                Shape.CODEC),
                        Map.of(
                                "samples:precious", Set.of("samples:treasury"),
                                "samples:cells", Set.of("samples:prison"),
                                "samples:grand", Set.of("samples:great_hall"),
                                "samples:service", Set.of("samples:kitchen", "samples:pantry")),
                        Map.of()),
                new Catalog.Known(id -> true, id -> true, id -> true));
    }
}
