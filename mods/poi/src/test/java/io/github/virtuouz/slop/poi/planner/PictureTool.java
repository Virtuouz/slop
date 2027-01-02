package io.github.virtuouz.slop.poi.planner;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import io.github.virtuouz.slop.poi.planner.data.History;
import io.github.virtuouz.slop.poi.planner.data.LootTheme;
import io.github.virtuouz.slop.poi.planner.data.Parts;
import io.github.virtuouz.slop.poi.planner.data.Piece;
import io.github.virtuouz.slop.poi.planner.data.Poi;
import io.github.virtuouz.slop.poi.planner.data.Purpose;
import io.github.virtuouz.slop.poi.planner.data.RoomType;
import io.github.virtuouz.slop.poi.planner.data.Shape;
import io.github.virtuouz.slop.poi.planner.data.Style;
import io.github.virtuouz.slop.poi.planner.data.Trial;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.BiConsumer;
import java.util.stream.Stream;

/**
 * Draws room maps and floor plans without starting the game: {@code gradlew :mods:poi:poiPictures}.
 * See the mod's README for what it takes.
 */
public final class PictureTool {
    private PictureTool() {}

    /**
     * @param args the folder to write to, a data pack's folder or empty for the sample places, a
     *     poi's id or empty for all, and how many seeds of each
     */
    public static void main(String[] args) {
        Path out = Path.of(args[0]);
        Catalog catalog =
                args[1].isEmpty()
                        ? Samples.catalog(Samples.purposes(), Samples.rooms())
                        : read(Path.of(args[1]));
        catalog.problems().forEach(problem -> System.out.println(problem.describe()));
        int seeds = Integer.parseInt(args[3]);
        List<Recipe> recipes =
                catalog.recipes().values().stream()
                        .filter(recipe -> args[2].isEmpty() || recipe.id().equals(args[2]))
                        .toList();
        if (recipes.isEmpty()) {
            throw new IllegalArgumentException(
                    "No such place; there are " + catalog.recipes().keySet());
        }
        for (Recipe recipe : recipes) {
            write(out, recipe, seeds);
        }
    }

    /** The pictures of a recipe's first seeds that give a plan. */
    static void write(Path out, Recipe recipe, int seeds) {
        int drawn = 0;
        for (long seed = 0; seed < seeds * 10L && drawn < seeds; seed++) {
            Planner.Result result =
                    Planner.standard()
                            .plan(recipe, Review.site(recipe, seed, Integer.MAX_VALUE), seed);
            if (result.plan().isEmpty()) {
                System.out.println(recipe.id() + " seed " + seed + ": " + result.reason());
                continue;
            }
            String name = recipe.id().replace(':', '-').replace('/', '-') + "-" + seed;
            String title = recipe.id() + ", seed " + seed;
            PlanPictures.map(out.resolve(name + "-map.png"), title, result.plan().get());
            PlanPictures.floors(out.resolve(name + "-floors.png"), title, result.plan().get());
            System.out.println(out.resolve(name + "-{map,floors}.png"));
            drawn++;
        }
    }

    /**
     * A data pack as the game would read it, with the mod's shapes. The game isn't there, so every
     * block, mob and loot table is taken to exist, and only the mod's own conditions and kinds of
     * site are known.
     */
    static Catalog read(Path pack) {
        return read(pack, Map.of());
    }

    static Catalog read(Path pack, Map<String, Piece> pieces) {
        return read(
                pack,
                pieces,
                Examples.EVERYTHING,
                (file, why) -> System.out.println(file + " is left out: " + why));
    }

    /**
     * @param broken told of each file that can't be read, which is then left out, as in the game
     */
    static Catalog read(
            Path pack,
            Map<String, Piece> pieces,
            Catalog.Known known,
            BiConsumer<Path, String> broken) {
        Map<String, Shape> shapes = new TreeMap<>();
        for (String name : List.of("line", "hub", "net")) {
            shapes.put("slop_poi:" + name, Examples.shape(name));
        }
        shapes.putAll(folder(pack, Catalog.SHAPE, Shape.CODEC, broken));
        Map<String, Poi> pois = folder(pack, Catalog.POI, Poi.CODEC, broken);
        Map<String, Purpose> purposes = folder(pack, Catalog.PURPOSE, Purpose.CODEC, broken);
        Map<String, RoomType> rooms = folder(pack, Catalog.ROOM, RoomType.CODEC, broken);
        Map<String, Style> styles = folder(pack, Catalog.STYLE, Style.CODEC, broken);
        Map<String, History> histories = folder(pack, Catalog.HISTORY, History.CODEC, broken);
        Map<String, Parts> parts = folder(pack, Catalog.PARTS, Parts.CODEC, broken);
        return Catalog.of(
                new Catalog.Files(
                        pois,
                        purposes,
                        rooms,
                        styles,
                        histories,
                        shapes,
                        tags(pack),
                        pieces,
                        parts,
                        folder(pack, Catalog.LOOT_THEME, LootTheme.CODEC, broken),
                        folder(pack, Catalog.TRIAL, Trial.CODEC, broken)),
                known);
    }

    private static <T> Map<String, T> folder(
            Path pack, String folder, Codec<T> codec, BiConsumer<Path, String> broken) {
        Map<String, T> read = new TreeMap<>();
        files(pack, "slop_poi/" + folder)
                .forEach((id, file) -> {
                    try {
                        read.put(id, Examples.read(codec, json(file)));
                    } catch (RuntimeException | AssertionError e) {
                        broken.accept(file, e.getMessage());
                    }
                });
        return read;
    }

    private static Map<String, Set<String>> tags(Path pack) {
        Map<String, Set<String>> tags = new TreeMap<>();
        Map<String, Path> files = files(pack, "tags/slop_poi/room");
        files.keySet().forEach(tag -> tags.put(tag, members(tag, files, new TreeSet<>())));
        return tags;
    }

    private static Set<String> members(String tag, Map<String, Path> files, Set<String> seen) {
        Set<String> members = new TreeSet<>();
        if (!files.containsKey(tag) || !seen.add(tag)) {
            return members;
        }
        for (JsonElement value : json(files.get(tag)).getAsJsonObject().getAsJsonArray("values")) {
            String name =
                    value.isJsonObject()
                            ? value.getAsJsonObject().get("id").getAsString()
                            : value.getAsString();
            if (name.startsWith("#")) {
                members.addAll(members(name.substring(1), files, seen));
            } else {
                members.add(name);
            }
        }
        return members;
    }

    /** The files of one folder of every namespace, by id. */
    static Map<String, Path> files(Path pack, String folder) {
        Map<String, Path> found = new TreeMap<>();
        Path data = pack.resolve("data");
        if (!Files.isDirectory(data)) {
            throw new IllegalArgumentException(pack + " has no data folder");
        }
        try (Stream<Path> namespaces = Files.list(data)) {
            for (Path namespace : namespaces.toList()) {
                Path base = namespace.resolve(folder);
                if (!Files.isDirectory(base)) {
                    continue;
                }
                try (Stream<Path> files = Files.walk(base)) {
                    files.filter(file -> file.toString().endsWith(".json"))
                            .forEach(file -> {
                                String path = base.relativize(file).toString().replace('\\', '/');
                                found.put(
                                        namespace.getFileName()
                                                + ":"
                                                + path.substring(0, path.length() - 5),
                                        file);
                            });
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return found;
    }

    static JsonElement json(Path file) {
        try {
            return JsonParser.parseString(Files.readString(file));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
