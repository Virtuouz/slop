package io.github.virtuouz.slop.poi.planner;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.poi.impl.PieceLoader;
import io.github.virtuouz.slop.poi.planner.data.Piece;
import io.github.virtuouz.slop.poi.planner.data.RoomType;
import io.github.virtuouz.slop.poi.planner.plan.Marker;
import io.github.virtuouz.slop.poi.planner.plan.Plan;
import io.github.virtuouz.slop.poi.planner.plan.Pos;
import io.github.virtuouz.slop.poi.planner.plan.Room;
import io.github.virtuouz.slop.poi.planner.plan.RoomMap;
import io.github.virtuouz.slop.poi.site.SiteKinds;
import io.github.virtuouz.slop.poi.world.BlockPictures;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Predicate;
import java.util.stream.Stream;
import net.minecraft.SharedConstants;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;

/**
 * Checks the places of a data pack with the real planner, without starting the game: {@code gradlew
 * :mods:poi:poiCheck}. The pack is read as the game reads it, over the files that the mod ships,
 * with furniture and with the blocks, mobs and loot tables that exist. See the mod's README.
 */
public final class PoiCheck {
    /** Nothing to report, something is wrong with the pack. Whatever else ends it is the tool's. */
    private static final int CLEAN = 0;

    private static final int FOUND = 1;
    private static final int BROKEN = 2;

    /** The share of seeds that may have no plan, as in {@code /slop_poi check}. */
    private static final double OFTEN = 0.1;

    private static final String TOO_LOW = "may not be on the floor the map puts it on";

    /**
     * @param pack a data pack's folder
     * @param poi a place's id, or empty for all of the pack
     * @param seeds how many, from {@code first} on
     * @param pictures how many seeds are drawn
     * @param attempts whether every attempt of a seed is told
     */
    record Options(
            Path pack,
            String poi,
            long first,
            int seeds,
            int pictures,
            boolean attempts,
            Path out) {}

    /** One thing to fix, or to know. */
    record Finding(
            String code,
            String severity,
            String family,
            String step,
            List<Long> seeds,
            double share,
            String file,
            String message,
            String hint) {
        JsonObject json() {
            JsonObject json = new JsonObject();
            json.addProperty("code", code);
            json.addProperty("severity", severity);
            json.addProperty("family", family);
            json.addProperty("step", step);
            JsonArray numbers = new JsonArray();
            seeds.stream().limit(10).forEach(numbers::add);
            json.add("seeds", numbers);
            json.addProperty("share", share);
            json.addProperty("file", file);
            json.addProperty("message", message);
            json.addProperty("hint", hint);
            return json;
        }
    }

    record Report(List<Finding> findings, JsonObject numbers) {
        boolean clean() {
            return findings.stream().noneMatch(f -> f.severity().equals("error"));
        }

        List<String> codes() {
            return findings.stream().map(Finding::code).distinct().toList();
        }
    }

    private PoiCheck() {}

    /**
     * @param args the pack's folder, a poi's id or empty, how many seeds, how many pictures, the
     *     only seed or empty, and the folder to write to
     */
    public static void main(String[] args) {
        PrintStream out = System.out;
        int code = BROKEN;
        try {
            boolean one = !args[4].isEmpty();
            Options options =
                    new Options(
                            Path.of(args[0]),
                            args[1],
                            one ? Long.parseLong(args[4]) : 0,
                            one ? 1 : Integer.parseInt(args[2]),
                            Integer.parseInt(args[3]),
                            one,
                            Path.of(args[5]));
            Report report = run(options, out);
            code = report.clean() ? CLEAN : FOUND;
        } catch (RuntimeException | IOException e) {
            e.printStackTrace(out);
        }
        out.flush();
        System.exit(code);
    }

    static Report run(Options options, PrintStream out) throws IOException {
        List<Finding> findings = new ArrayList<>();
        JsonObject numbers = new JsonObject();
        Path merged = Files.createTempDirectory("poi-check");
        try {
            Catalog catalog = catalog(options.pack(), merged, findings);
            Set<String> own = PictureTool.files(options.pack(), "slop_poi/poi").keySet();
            for (String id : own) {
                if (!options.poi().isEmpty() && !options.poi().equals(id)) {
                    continue;
                }
                Optional<Recipe> recipe = catalog.recipe(id);
                if (recipe.isEmpty()) {
                    findings.add(
                            new Finding(
                                    "R-102",
                                    "error",
                                    id,
                                    "read",
                                    List.of(),
                                    1,
                                    "poi/" + id,
                                    "can't be built at all",
                                    "An R-101 or a broken file above says why."));
                    continue;
                }
                numbers.add(id, check(recipe.get(), options, findings, out));
            }
            if (numbers.isEmpty() && findings.isEmpty()) {
                throw new IllegalArgumentException(
                        "No place " + options.poi() + " in the pack; there are " + own);
            }
        } finally {
            delete(merged);
        }
        Files.createDirectories(options.out());
        List<String> lines = findings.stream().map(f -> f.json().toString()).toList();
        Files.write(options.out().resolve("findings.jsonl"), lines);
        Files.writeString(
                options.out().resolve("numbers.json"),
                new GsonBuilder().setPrettyPrinting().create().toJson(numbers) + "\n");
        lines.forEach(out::println);
        return new Report(List.copyOf(findings), numbers);
    }

    /**
     * The pack over the mod's own files.
     *
     * @param merged an empty folder for both
     */
    static Catalog catalog(Path pack, Path merged, List<Finding> findings) throws IOException {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        copy(Path.of(System.getProperty("slop.poi.shipped")), merged);
        copy(pack.resolve("data"), merged.resolve("data"));
        Catalog catalog =
                PictureTool.read(
                        merged,
                        pieces(merged, findings),
                        known(merged),
                        (file, why) -> {
                            String name = merged.relativize(file).toString().replace('\\', '/');
                            findings.add(
                                    new Finding(
                                            "R-104", "error", name, "read", List.of(), 1, name, why,
                                            ""));
                        });
        for (Catalog.Problem problem : catalog.problems()) {
            findings.add(
                    new Finding(
                            "R-101",
                            "error",
                            problem.id(),
                            "read",
                            List.of(),
                            1,
                            problem.folder() + "/" + problem.id(),
                            problem.message(),
                            ""));
        }
        return catalog;
    }

    /** What the seeds of one place add up to. */
    private static JsonObject check(
            Recipe recipe, Options options, List<Finding> findings, PrintStream out)
            throws IOException {
        Survival survival = new Survival(recipe);
        Planner planner =
                Planner.standard()
                        .after("furnish", new Watch("furnish", survival))
                        .after("walk", new Watch("walk", survival));
        List<Brief.Clue> clues = Brief.clues(options.pack(), recipe.id());
        Map<String, List<Long>> noPlan = new TreeMap<>();
        Map<String, Integer> attempts = new TreeMap<>();
        Map<String, List<Long>> marked = new TreeMap<>();
        Map<String, List<Long>> without = new TreeMap<>();
        Map<String, Integer> rooms = new TreeMap<>();
        Map<String, Integer> markers = new TreeMap<>();
        List<Long> hollow = new ArrayList<>();
        int emptiest = 0;
        int plans = 0;
        int drawn = 0;
        long most = 0;
        long started = System.nanoTime();
        for (long seed = options.first(); seed < options.first() + options.seeds(); seed++) {
            survival.start();
            List<String> reasons = new ArrayList<>();
            RoomMap[] last = {RoomMap.EMPTY};
            long before = System.nanoTime();
            Planner.Result result =
                    planner.plan(
                            recipe,
                            Review.site(recipe, seed, Integer.MAX_VALUE),
                            seed,
                            (why, map) -> {
                                reasons.add(why);
                                last[0] = map;
                            });
            most = Math.max(most, System.nanoTime() - before);
            reasons.forEach(why -> attempts.merge(plain(why), 1, Integer::sum));
            if (options.attempts()) {
                Explain.failure(recipe, reasons, last[0]).forEach(out::println);
            }
            if (result.plan().isEmpty()) {
                noPlan.computeIfAbsent(often(reasons), why -> new ArrayList<>()).add(seed);
                continue;
            }
            Plan plan = result.plan().get();
            plans++;
            survival.finish(plan);
            plan.markers()
                    .forEach(m ->
                            markers.merge(
                                    Keys.vault(m)
                                            ? "vault"
                                            : m.container().isPresent()
                                                    ? "filled"
                                                    : m.kind().name().toLowerCase(Locale.ROOT),
                                    1,
                                    Integer::sum));
            int empty = Hollow.largest(plan);
            emptiest = Math.max(emptiest, empty);
            if (empty >= Hollow.SEEN) {
                hollow.add(seed);
            }
            plan.map()
                    .spots()
                    .forEach(s -> s.room().ifPresent(r -> rooms.merge(r, 1, Integer::sum)));
            for (RoomMap.Connection way : plan.map().connections()) {
                if (way.mark() != RoomMap.Mark.OPEN) {
                    markers.merge(
                            "door_" + way.mark().name().toLowerCase(Locale.ROOT), 1, Integer::sum);
                }
                boolean built = recipe.styles().get(plan.theme().style()).doors().isPresent();
                if (way.mark() != RoomMap.Mark.OPEN && !built) {
                    List<Long> seeds =
                            marked.computeIfAbsent(way.mark().name(), m -> new ArrayList<>());
                    if (seeds.isEmpty() || seeds.get(seeds.size() - 1) != seed) {
                        seeds.add(seed);
                    }
                }
            }
            for (Brief.Clue clue : clues) {
                if (!clue.in(plan)) {
                    without.computeIfAbsent(clue.name(), c -> new ArrayList<>()).add(seed);
                }
            }
            if (options.attempts()) {
                Explain.plan(recipe, plan).forEach(out::println);
            }
            if (drawn < options.pictures()) {
                draw(recipe, plan, seed, options.out());
                drawn++;
            }
        }
        long took = System.nanoTime() - started;
        int failed = options.seeds() - plans;
        noPlan.forEach((why, seeds) ->
                findings.add(
                        new Finding(
                                "P-101",
                                failed > options.seeds() * OFTEN ? "error" : "warning",
                                recipe.id(),
                                why.substring(0, Math.max(0, why.indexOf(':'))),
                                seeds,
                                share(seeds.size(), options.seeds()),
                                "poi/" + recipe.id(),
                                why,
                                hint(recipe, why))));
        int planned = plans;
        without.forEach((name, seeds) ->
                findings.add(
                        new Finding(
                                "D-101",
                                "error",
                                recipe.id(),
                                survival.lost(clues, name),
                                seeds,
                                share(seeds.size(), planned),
                                "piece/" + name,
                                "the clue " + name + " is missing",
                                "A chest in the piece keeps it through the history; a narrow second"
                                        + " version fits a room with many doors.")));
        if (!hollow.isEmpty()) {
            findings.add(
                    new Finding(
                            "L-101",
                            hollow.size() > planned * OFTEN ? "error" : "warning",
                            recipe.id(),
                            "layout",
                            hollow,
                            share(hollow.size(), planned),
                            "poi/" + recipe.id(),
                            "up to " + emptiest + " blocks of floor are walled off and empty",
                            recipe.poi().snug()
                                    ? "Rooms that may be wider, or one room more or less."
                                    : "Set snug to true in the poi file."));
        }
        marked.forEach((mark, seeds) ->
                findings.add(
                        new Finding(
                                "D-201",
                                "warning",
                                recipe.id(),
                                "build",
                                seeds,
                                share(seeds.size(), planned),
                                "",
                                "the plan has " + mark + " ways, which are built as open doorways",
                                "Give the style doors, or don't promise a hidden or locked way in the brief.")));
        JsonObject json = new JsonObject();
        json.addProperty("seeds", options.seeds());
        json.addProperty("plans", plans);
        json.addProperty("milliseconds", took / 1_000_000);
        json.addProperty("slowest", most / 1_000_000);
        json.add("rooms", counts(rooms));
        json.add("markers", counts(markers));
        json.addProperty("walled_off", hollow.size());
        json.add("attempts", counts(attempts));
        json.add("pieces", survival.json());
        out.printf(
                "%s: %d of %d seeds have a plan, %d ms, slowest %d ms%n",
                recipe.id(), plans, options.seeds(), took / 1_000_000, most / 1_000_000);
        survival.lines().forEach(out::println);
        return json;
    }

    private static void draw(Recipe recipe, Plan plan, long seed, Path out) throws IOException {
        String name = recipe.id().replace(':', '-').replace('/', '-') + "-" + seed;
        String title = recipe.id() + ", seed " + seed;
        PlanPictures.map(out.resolve(name + "-map.png"), title, plan);
        PlanPictures.floors(out.resolve(name + "-floors.png"), title, plan);
        // For the camera: where the rooms and the door are, and how large the site is.
        Site site = Review.site(recipe, seed, Integer.MAX_VALUE);
        JsonObject size = new JsonObject();
        size.addProperty("width", site.width());
        size.addProperty("length", site.length());
        Files.writeString(out.resolve(name + "-site.json"), size + "\n");
        Files.writeString(
                out.resolve(name + "-plan.json"),
                Plan.CODEC
                                .encodeStart(JsonOps.INSTANCE, plan)
                                .getOrThrow(IllegalStateException::new)
                        + "\n");
        BlockPictures.write(out.resolve(name + "-blocks.png"), title, recipe, plan, site);
    }

    /** What ran into it most often, not what came last. */
    private static String often(List<String> reasons) {
        Map<String, Integer> counted = new TreeMap<>();
        reasons.forEach(why -> counted.merge(plain(why), 1, Integer::sum));
        return counted.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey)
                .orElse("unknown");
    }

    private static String plain(String why) {
        return why.replaceAll("-?\\d+", "#");
    }

    private static String hint(Recipe recipe, String why) {
        var floors = recipe.poi().floors();
        boolean both = floors.up().max() > 0 && floors.down().max() > 0;
        if (both && why.contains(TOO_LOW)) {
            return "A place that may go up and down only digs side branches, so the main route and"
                    + " its goal never lie in the cellar. Set floors.up to 0.";
        }
        if (why.contains("no room for all of its spots")) {
            return "Smaller rooms, a larger size, or another floor.";
        }
        return "";
    }

    private static double share(int part, int all) {
        return all == 0 ? 1 : Math.round(part * 10000.0 / all) / 10000.0;
    }

    private static JsonObject counts(Map<String, Integer> counts) {
        JsonObject json = new JsonObject();
        counts.forEach(json::addProperty);
        return json;
    }

    private static Catalog.Known known(Path merged) {
        Set<String> loot = PictureTool.files(merged, "loot_table").keySet();
        return new Catalog.Known(
                in(BuiltInRegistries.BLOCK),
                in(BuiltInRegistries.ENTITY_TYPE),
                id -> loot.contains(id) || ofTheGame(id),
                SiteKinds::check);
    }

    /** Only ids of the game and this mod can be looked up; other mods aren't there. */
    private static Predicate<String> in(Registry<?> registry) {
        return id -> {
            ResourceLocation name = ResourceLocation.parse(id);
            return registry.containsKey(name)
                    || !name.getNamespace().equals("minecraft")
                            && !name.getNamespace().equals("slop_poi");
        };
    }

    private static boolean ofTheGame(String id) {
        ResourceLocation name = ResourceLocation.parse(id);
        return !name.getNamespace().equals("minecraft")
                || Bootstrap.class.getResource(
                                "/data/minecraft/loot_table/" + name.getPath() + ".json")
                        != null;
    }

    private static Map<String, Piece> pieces(Path pack, List<Finding> findings) {
        Map<String, Piece> pieces = new TreeMap<>();
        PictureTool.files(pack, "slop_poi/piece")
                .forEach((id, path) -> {
                    try {
                        Piece.File file = Examples.read(Piece.File.CODEC, PictureTool.json(path));
                        List<Piece.Variant> variants = new ArrayList<>();
                        for (String structure : file.structures()) {
                            variants.add(
                                    structure(pack, ResourceLocation.parse(structure), file.at()));
                        }
                        pieces.put(id, Piece.of(file, variants));
                    } catch (RuntimeException | IOException | AssertionError e) {
                        findings.add(
                                new Finding(
                                        "R-103",
                                        "error",
                                        id,
                                        "read",
                                        List.of(),
                                        1,
                                        "piece/" + id,
                                        String.valueOf(e.getMessage()),
                                        ""));
                    }
                });
        return pieces;
    }

    private static Piece.Variant structure(Path pack, ResourceLocation id, Piece.At at)
            throws IOException {
        Path file =
                pack.resolve("data")
                        .resolve(id.getNamespace())
                        .resolve("structure")
                        .resolve(id.getPath() + ".nbt");
        if (!Files.exists(file)) {
            throw new IOException("there is no structure " + id);
        }
        try (InputStream in = Files.newInputStream(file)) {
            return PieceLoader.read(NbtIo.readCompressed(in, NbtAccounter.unlimitedHeap()), at);
        }
    }

    static void copy(Path from, Path to) throws IOException {
        try (Stream<Path> files = Files.walk(from)) {
            for (Path file : files.toList()) {
                Path there = to.resolve(from.relativize(file).toString());
                if (Files.isDirectory(file)) {
                    Files.createDirectories(there);
                } else {
                    Files.copy(file, there, StandardCopyOption.REPLACE_EXISTING);
                }
            }
        }
    }

    static void delete(Path folder) throws IOException {
        Files.walkFileTree(
                folder,
                new SimpleFileVisitor<>() {
                    @Override
                    public FileVisitResult visitFile(Path file, BasicFileAttributes a)
                            throws IOException {
                        Files.delete(file);
                        return FileVisitResult.CONTINUE;
                    }

                    @Override
                    public FileVisitResult postVisitDirectory(Path dir, IOException e)
                            throws IOException {
                        Files.delete(dir);
                        return FileVisitResult.CONTINUE;
                    }
                });
    }

    /** Whether an id is that name, in whatever namespace and family's folder. */
    private static boolean named(String id, String name) {
        return id.endsWith(":" + name) || id.endsWith("/" + name);
    }

    /** The parts of a family's {@code brief.json} that a plan can be held against. */
    static final class Brief {
        /**
         * @param name what the brief calls it
         * @param block a block that nothing else in the place is made of
         * @param where the room it belongs in, without its namespace, or empty for any
         */
        record Clue(String name, String block, String where) {
            boolean in(Plan plan) {
                return plan.markers().stream()
                        .filter(marker -> blockOf(marker).equals(block))
                        .anyMatch(marker ->
                                where.isEmpty()
                                        || plan.map()
                                                .spots()
                                                .get(marker.spot())
                                                .room()
                                                .filter(room -> named(room, where))
                                                .isPresent());
            }
        }

        private Brief() {}

        /** None without a brief, which lies beside the pack's folder. */
        static List<Clue> clues(Path pack, String poi) {
            Path file = pack.toAbsolutePath().normalize().resolveSibling("brief.json");
            if (!Files.exists(file)) {
                return List.of();
            }
            JsonObject brief = PictureTool.json(file).getAsJsonObject();
            if (!poi.endsWith(":" + brief.get("id").getAsString()) || !brief.has("must_have")) {
                return List.of();
            }
            List<Clue> clues = new ArrayList<>();
            for (JsonElement each : brief.getAsJsonArray("must_have")) {
                JsonObject wanted = each.getAsJsonObject();
                if (wanted.has("clue")) {
                    clues.add(
                            new Clue(
                                    wanted.get("clue").getAsString(),
                                    wanted.get("block").getAsString(),
                                    wanted.has("where") ? wanted.get("where").getAsString() : ""));
                }
            }
            return clues;
        }
    }

    private static String blockOf(Marker marker) {
        int state = marker.id().indexOf('[');
        return state < 0 ? marker.id() : marker.id().substring(0, state);
    }

    /** Lets {@link Survival} see what a step has left. */
    private record Watch(String after, Survival survival) implements Step {
        @Override
        public String name() {
            return "watch_" + after;
        }

        @Override
        public Set<Key<?>> inputs() {
            return Set.of(Key.MARKERS, Key.ROOM_MAP);
        }

        @Override
        public Set<Key<?>> outputs() {
            return Set.of();
        }

        @Override
        public Optional<String> run(StepContext context) {
            survival.saw(after, context);
            return Optional.empty();
        }
    }

    /** In how many rooms of its kind each piece was wanted, placed, and still there at the end. */
    private static final class Survival {
        private static final int WANTED = 0;
        private static final int PLACED = 1;
        private static final int WALKED = 2;
        private static final int KEPT = 3;

        private record Group(String key, List<Marker> blocks) {}

        private final Recipe recipe;
        private final Map<String, int[]> counted = new TreeMap<>();
        private final List<Group> placed = new ArrayList<>();
        private Set<Marker> walked = Set.of();

        Survival(Recipe recipe) {
            this.recipe = recipe;
        }

        void start() {
            placed.clear();
            walked = Set.of();
        }

        void saw(String after, StepContext context) {
            if (after.equals("walk")) {
                walked = Set.copyOf(context.get(Key.MARKERS));
                return;
            }
            placed.clear();
            RoomMap map = context.get(Key.ROOM_MAP);
            Map<Integer, Map<Pos, Marker>> spots = new TreeMap<>();
            for (Marker marker : context.get(Key.MARKERS)) {
                if (marker.kind() != Marker.Kind.MOB) {
                    spots.computeIfAbsent(marker.spot(), s -> new HashMap<>())
                            .put(marker.pos(), marker);
                }
            }
            spots.forEach((spot, markers) ->
                    map.spots()
                            .get(spot)
                            .room()
                            .ifPresent(room -> {
                                for (String piece : listed(room)) {
                                    if (recipe.pieces().containsKey(piece)) {
                                        find(recipe.pieces().get(piece), markers)
                                                .forEach(blocks ->
                                                        placed.add(
                                                                new Group(
                                                                        key(room, piece), blocks)));
                                    }
                                }
                            }));
        }

        /** Everywhere that all blocks of one version of the piece stand as they should. */
        private static List<List<Marker>> find(Piece piece, Map<Pos, Marker> markers) {
            List<List<Marker>> found = new ArrayList<>();
            for (Piece.Variant variant : piece.variants()) {
                for (List<Piece.Cell> cells : variant.turns()) {
                    Piece.Cell first = cells.get(0);
                    for (Marker marker : markers.values()) {
                        if (is(first, marker)) {
                            List<Marker> blocks = at(cells, marker.pos(), markers);
                            if (!blocks.isEmpty()) {
                                found.add(blocks);
                            }
                        }
                    }
                }
            }
            return found;
        }

        private static List<Marker> at(
                List<Piece.Cell> cells, Pos first, Map<Pos, Marker> markers) {
            List<Marker> blocks = new ArrayList<>();
            for (Piece.Cell cell : cells) {
                Marker marker =
                        markers.get(
                                new Pos(
                                        first.x() + cell.x() - cells.get(0).x(),
                                        first.y() + cell.y() - cells.get(0).y(),
                                        first.z() + cell.z() - cells.get(0).z()));
                if (marker == null || !is(cell, marker)) {
                    return List.of();
                }
                blocks.add(marker);
            }
            return blocks;
        }

        /** What is in a chest and whether a lamp burns is up to the room. */
        private static boolean is(Piece.Cell cell, Marker marker) {
            if (cell.kind() != Marker.Kind.LOOT && marker.container().isPresent()) {
                return cell.id().equals(marker.container().get());
            }
            return cell.kind() == marker.kind()
                    && cell.facing() == marker.facing()
                    && (cell.kind() == Marker.Kind.LOOT
                            || cell.id()
                                    .replace("lit=true", "lit=false")
                                    .equals(marker.id().replace("lit=true", "lit=false")));
        }

        private List<String> listed(String room) {
            RoomType type = recipe.rooms().get(room);
            return type == null
                    ? List.of()
                    : type.pieces().values().stream().flatMap(List::stream).distinct().toList();
        }

        private static String key(String room, String piece) {
            return room + " " + piece;
        }

        void finish(Plan plan) {
            for (Room room : plan.rooms()) {
                plan.map()
                        .spots()
                        .get(room.spot())
                        .room()
                        .ifPresent(
                                id -> listed(id).forEach(piece -> count(key(id, piece))[WANTED]++));
            }
            Set<Marker> end = Set.copyOf(plan.markers());
            Map<String, Integer> best = new HashMap<>();
            for (Group group : placed) {
                int stage =
                        !walked.containsAll(group.blocks())
                                ? PLACED
                                : end.containsAll(group.blocks()) ? KEPT : WALKED;
                best.merge(group.key() + "@" + group.blocks().get(0).spot(), stage, Math::max);
            }
            best.forEach((key, stage) -> {
                int[] numbers = count(key.substring(0, key.indexOf('@')));
                for (int i = PLACED; i <= stage; i++) {
                    numbers[i]++;
                }
            });
        }

        private int[] count(String key) {
            return counted.computeIfAbsent(key, k -> new int[4]);
        }

        /** The step that lost most of what a clue's piece lost. */
        String lost(List<Brief.Clue> clues, String clue) {
            int[] all = new int[4];
            counted.forEach((key, numbers) -> {
                if (named(key, clue)) {
                    for (int i = 0; i < all.length; i++) {
                        all[i] += numbers[i];
                    }
                }
            });
            int furnish = all[WANTED] - all[PLACED];
            int walk = all[PLACED] - all[WALKED];
            int history = all[WALKED] - all[KEPT];
            return furnish >= walk && furnish >= history
                    ? "furnish"
                    : walk >= history ? "walk" : "history";
        }

        List<String> lines() {
            return counted.entrySet().stream()
                    .filter(e -> e.getValue()[WANTED] > 0)
                    .map(e ->
                            String.format(
                                    "  %-70s in %4d rooms, placed %3d%%, left at the end %3d%%",
                                    e.getKey(),
                                    e.getValue()[WANTED],
                                    100 * e.getValue()[PLACED] / e.getValue()[WANTED],
                                    100 * e.getValue()[KEPT] / e.getValue()[WANTED]))
                    .toList();
        }

        JsonObject json() {
            JsonObject json = new JsonObject();
            counted.forEach((key, numbers) -> {
                JsonArray array = new JsonArray();
                for (int number : numbers) {
                    array.add(number);
                }
                json.add(key, array);
            });
            return json;
        }
    }
}
