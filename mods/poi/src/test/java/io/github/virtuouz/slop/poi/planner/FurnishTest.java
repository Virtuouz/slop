package io.github.virtuouz.slop.poi.planner;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.poi.impl.PieceLoader;
import io.github.virtuouz.slop.poi.planner.data.History;
import io.github.virtuouz.slop.poi.planner.data.IntRange;
import io.github.virtuouz.slop.poi.planner.data.Piece;
import io.github.virtuouz.slop.poi.planner.data.RoomType;
import io.github.virtuouz.slop.poi.planner.plan.Marker;
import io.github.virtuouz.slop.poi.planner.plan.Plan;
import io.github.virtuouz.slop.poi.planner.plan.Room;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import java.util.stream.LongStream;
import java.util.stream.Stream;
import net.minecraft.SharedConstants;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The shipped rooms and furniture in many sample places. */
class FurnishTest {
    private static final int PLANS = Integer.getInteger("slop.poi.walk.plans", 100);

    private static Map<String, Piece> pieces;
    private static Map<String, RoomType> rooms;

    @BeforeAll
    static void load() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        pieces = shippedPieces();
        rooms = shippedRooms();
    }

    private static <T> Map<String, T> files(String folder, String end, Function<Path, T> read) {
        try (Stream<Path> paths =
                Files.list(
                        Path.of(
                                FurnishTest.class
                                        .getResource("/data/slop_poi/" + folder)
                                        .toURI()))) {
            Map<String, T> found = new TreeMap<>();
            for (Path path : paths.toList()) {
                String name = path.getFileName().toString().replace(end, "");
                found.put(name, read.apply(path));
            }
            return found;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (URISyntaxException e) {
            throw new IllegalStateException(e);
        }
    }

    private static JsonObject json(Path path) {
        try {
            return JsonParser.parseString(Files.readString(path)).getAsJsonObject();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static <T> T read(Codec<T> codec, JsonObject json) {
        return codec.parse(JsonOps.INSTANCE, json).getOrThrow(AssertionError::new);
    }

    private static Map<String, Piece> shippedPieces() {
        Map<String, Piece> found = new TreeMap<>();
        files("slop_poi/piece", ".json", path -> read(Piece.File.CODEC, json(path)))
                .forEach((name, file) -> {
                    List<Piece.Variant> variants = new ArrayList<>();
                    for (String structure : file.structures()) {
                        variants.add(structure(structure.substring("slop_poi:".length())));
                    }
                    found.put(
                            "slop_poi:" + name,
                            new Piece(file.at(), file.count(), file.light(), variants));
                });
        return found;
    }

    private static Piece.Variant structure(String path) {
        try (var in =
                FurnishTest.class.getResourceAsStream(
                        "/data/slop_poi/structure/" + path + ".nbt")) {
            return PieceLoader.read(NbtIo.readCompressed(in, NbtAccounter.unlimitedHeap()));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** The sample rooms with their rules, furnished like the shipped room of the same name. */
    private static Map<String, RoomType> shippedRooms() {
        Map<String, JsonObject> shipped = files("slop_poi/room", ".json", FurnishTest::json);
        Map<String, RoomType> found = new TreeMap<>(Samples.rooms());
        found.replaceAll((id, sample) -> {
            JsonObject own = shipped.get(id.substring("samples:".length()));
            JsonObject merged =
                    RoomType.CODEC
                            .encodeStart(JsonOps.INSTANCE, sample)
                            .result()
                            .map(j -> j.getAsJsonObject())
                            .orElse(null);
            if (merged == null) {
                merged = json(sampleFile(id));
            }
            for (String field : List.of("size", "pieces", "inside")) {
                if (own.has(field)) {
                    merged.add(field, own.get(field));
                }
            }
            return read(RoomType.CODEC, merged);
        });
        return found;
    }

    private static Path sampleFile(String id) {
        try {
            return Path.of(
                    FurnishTest.class
                            .getResource(
                                    "/samples/room/" + id.substring("samples:".length()) + ".json")
                            .toURI());
        } catch (URISyntaxException e) {
            throw new IllegalStateException(e);
        }
    }

    private record Sample(String name, LayoutTest.Place place) {}

    private static List<Sample> samples() {
        IntRange none = new IntRange(0, 0);
        return List.of(
                sample("keep", "slop_poi:surface", 33, 40, new IntRange(1, 4), new IntRange(0, 1)),
                sample("crypt", "slop_poi:underground", 48, 32, none, new IntRange(1, 3)),
                sample("palace", "slop_poi:surface", 48, 24, none, none));
    }

    private static Sample sample(
            String name, String kind, int side, int height, IntRange up, IntRange down) {
        LayoutTest.Place place = LayoutTest.place(name, kind, side, height, up, down);
        Recipe recipe = place.recipe();
        Map<String, RoomType> furnished = new TreeMap<>();
        recipe.rooms().keySet().forEach(id -> furnished.put(id, rooms.get(id)));
        // Every light burns or not as the history says; here half of them.
        Map<String, History> histories = new TreeMap<>();
        recipe.histories()
                .forEach((id, history) ->
                        histories.put(
                                id,
                                new History(
                                        history.damage(), history.mobs(), history.loot(), 0.5)));
        return new Sample(
                name,
                new LayoutTest.Place(
                        new Recipe(
                                recipe.id(),
                                recipe.poi(),
                                recipe.purpose(),
                                recipe.shape(),
                                furnished,
                                recipe.roomTags(),
                                recipe.styles(),
                                histories,
                                pieces),
                        place.kind(),
                        place.width(),
                        place.length(),
                        place.height()));
    }

    /**
     * Notes how many markers there are and what a walk finds wrong at this point, for the last
     * attempt on this thread.
     */
    private static final class Count implements Step {
        private final String name;
        final ThreadLocal<Integer> markers = new ThreadLocal<>();
        final ThreadLocal<List<Walkthrough.Problem>> problems = new ThreadLocal<>();

        Count(String name) {
            this.name = name;
        }

        @Override
        public String name() {
            return name;
        }

        @Override
        public Set<Key<?>> inputs() {
            return Set.of(
                    Key.ROOM_MAP, Key.ROOMS, Key.DOORS, Key.STAIRS, Key.OPENINGS, Key.MARKERS);
        }

        @Override
        public Set<Key<?>> outputs() {
            return Set.of();
        }

        @Override
        public Optional<String> run(StepContext context) {
            markers.set(context.get(Key.MARKERS).size());
            problems.set(
                    Walkthrough.walk(
                                    context.get(Key.ROOM_MAP),
                                    context.get(Key.ROOMS),
                                    context.get(Key.DOORS),
                                    context.get(Key.STAIRS),
                                    context.get(Key.OPENINGS),
                                    context.get(Key.MARKERS))
                            .problems());
            return Optional.empty();
        }
    }

    @Test
    void noDoorOrChestIsBlocked() {
        Count before = new Count("before");
        Count count = new Count("after");
        Planner planner =
                Planner.standard().after(LayoutStep.NAME, before).after(FurnishStep.NAME, count);
        Planner unfurnished =
                new Planner(
                        Planner.standard().steps().stream()
                                .filter(step -> !step.name().equals(FurnishStep.NAME))
                                .toList());
        for (Sample sample : samples()) {
            AtomicInteger impossible = new AtomicInteger();
            Map<String, AtomicInteger> seen = new ConcurrentHashMap<>();
            Map<String, AtomicInteger> without = new ConcurrentHashMap<>();
            AtomicInteger largest = new AtomicInteger();
            AtomicInteger most = new AtomicInteger();
            AtomicInteger mostMobs = new AtomicInteger();
            Map<String, AtomicInteger> chests = new ConcurrentHashMap<>();
            AtomicInteger mostHoards = new AtomicInteger();
            LongStream.range(0, PLANS)
                    .parallel()
                    .forEach(seed -> {
                        LayoutTest.Place place = sample.place();
                        Planner.Result result =
                                planner.plan(place.recipe(), place.site(seed), seed);
                        if (result.plan().isEmpty()) {
                            // A layout can be impossible; then it is without the furnishing too.
                            assertTrue(
                                    unfurnished
                                            .plan(place.recipe(), place.site(seed), seed)
                                            .plan()
                                            .isEmpty(),
                                    sample.name() + " seed " + seed + ": " + result.reason());
                            impossible.incrementAndGet();
                            return;
                        }
                        Plan plan = result.plan().get();
                        String at = sample.name() + " seed " + seed;
                        assertEquals(List.of(), Walkthrough.walk(plan).problems(), at);
                        // Nothing the furnishing did may have needed the walk to repair it.
                        // The layout may leave something for the walk step to repair; the
                        // furnishing may add nothing to it.
                        assertEquals(
                                before.problems.get(), count.problems.get(), at + " as furnished");
                        assertEquals(
                                count.markers.get(), plan.markers().size(), at + " lost pieces");
                        int mobs =
                                (int)
                                        plan.markers().stream()
                                                .filter(m -> m.kind() == Marker.Kind.MOB)
                                                .count();
                        assertTrue(mobs <= place.recipe().poi().maxMobs(), at);
                        mostMobs.accumulateAndGet(mobs, Math::max);
                        List<Marker> loot =
                                plan.markers().stream()
                                        .filter(m -> m.kind() == Marker.Kind.LOOT)
                                        .toList();
                        loot.forEach(m ->
                                chests.computeIfAbsent(m.id(), t -> new AtomicInteger())
                                        .incrementAndGet());
                        // One best chest to a room, at the goal or behind a hidden door.
                        List<Integer> hoards =
                                loot.stream()
                                        .filter(m -> m.id().equals("slop_poi:chests/hoard"))
                                        .map(Marker::spot)
                                        .toList();
                        assertEquals(hoards.stream().distinct().count(), hoards.size(), at);
                        mostHoards.accumulateAndGet(hoards.size(), Math::max);
                        for (Room room : plan.rooms()) {
                            String type = plan.map().spots().get(room.spot()).room().orElseThrow();
                            seen.computeIfAbsent(type, t -> new AtomicInteger()).incrementAndGet();
                            if (!recognized(place.recipe(), type, plan, room.spot())) {
                                without.computeIfAbsent(type, t -> new AtomicInteger())
                                        .incrementAndGet();
                            }
                        }
                        most.accumulateAndGet(plan.markers().size(), Math::max);
                        if (seed % 10 == 0 || plan.markers().size() >= most.get()) {
                            largest.accumulateAndGet(size(plan), Math::max);
                        }
                    });
            System.out.printf(
                    "furnish %s: %d plans; most markers %d, largest saved plan %d KB, most mobs %d;"
                            + " rooms without their first piece:",
                    sample.name(),
                    PLANS - impossible.get(),
                    most.get(),
                    largest.get() / 1024,
                    mostMobs.get());
            seen.keySet().stream()
                    .sorted()
                    .forEach(type -> {
                        int missing = without.getOrDefault(type, new AtomicInteger()).get();
                        int all = seen.get(type).get();
                        System.out.printf(
                                " %s %d/%d", type.substring("samples:".length()), missing, all);
                        assertTrue(missing * 20 <= all, type + " is often not recognizable");
                    });
            System.out.println();
            System.out.printf(
                    "chests %s: most hoards in a place %d; per place:",
                    sample.name(), mostHoards.get());
            new TreeMap<>(chests)
                    .forEach((table, n) ->
                            System.out.printf(" %s %.2f", table, n.get() / (double) PLANS));
            System.out.println();
        }
    }

    /** The sample with a boss asked for by whatever room is at the goal. */
    private static Sample withBoss(Sample sample, int width, int length, int height) {
        LayoutTest.Place place = sample.place();
        Recipe recipe = place.recipe();
        Map<String, RoomType> asking = new TreeMap<>();
        recipe.rooms()
                .forEach((id, room) -> {
                    JsonObject json =
                            RoomType.CODEC
                                    .encodeStart(JsonOps.INSTANCE, room)
                                    .getOrThrow(AssertionError::new)
                                    .getAsJsonObject();
                    JsonObject boss = new JsonObject();
                    boss.addProperty("id", "slop_poi_test:boss");
                    boss.addProperty("width", width);
                    boss.addProperty("length", length);
                    boss.addProperty("height", height);
                    if (!json.has("inside")) {
                        json.add("inside", new JsonObject());
                    }
                    json.getAsJsonObject("inside").add("boss", boss);
                    asking.put(id, read(RoomType.CODEC, json));
                });
        return new Sample(
                sample.name(),
                new LayoutTest.Place(
                        new Recipe(
                                recipe.id(),
                                recipe.poi(),
                                recipe.purpose(),
                                recipe.shape(),
                                asking,
                                recipe.roomTags(),
                                recipe.styles(),
                                recipe.histories(),
                                recipe.pieces()),
                        place.kind(),
                        place.width(),
                        place.length(),
                        place.height()));
    }

    @Test
    void aBossGetsItsSpaceAtTheGoalOrGuardsDo() {
        int kept = 0;
        for (Sample sample : samples()) {
            for (long seed = 0; seed < 60; seed++) {
                LayoutTest.Place small = withBoss(sample, 2, 2, 3).place();
                Plan plan =
                        Planner.standard()
                                .plan(small.recipe(), small.site(seed), seed)
                                .plan()
                                .orElseThrow();
                List<Marker> slots =
                        plan.markers().stream().filter(m -> m.kind() == Marker.Kind.BOSS).toList();
                for (Marker slot : slots) {
                    assertEquals(plan.map().goal(), slot.spot());
                    // The middle of 2 by 2 free blocks: nothing stands there.
                    assertTrue(
                            plan.markers().stream()
                                    .filter(m -> m != slot && m.kind() != Marker.Kind.DECOR)
                                    .noneMatch(m ->
                                            m.pos().y() < slot.pos().y() + 3
                                                    && m.pos().y() >= slot.pos().y()
                                                    && slot.pos().x() - m.pos().x() >= 0
                                                    && slot.pos().x() - m.pos().x() <= 1
                                                    && slot.pos().z() - m.pos().z() >= 0
                                                    && slot.pos().z() - m.pos().z() <= 1),
                            sample.name() + " seed " + seed);
                    assertTrue(
                            plan.markers().stream()
                                    .noneMatch(m ->
                                            m.kind() == Marker.Kind.MOB
                                                    && m.spot() == slot.spot()));
                }
                assertTrue(slots.size() <= 1);
                kept += slots.size();

                LayoutTest.Place tall = withBoss(sample, 7, 7, 7).place();
                Plan without =
                        Planner.standard()
                                .plan(tall.recipe(), tall.site(seed), seed)
                                .plan()
                                .orElseThrow();
                assertTrue(without.markers().stream().noneMatch(m -> m.kind() == Marker.Kind.BOSS));
                assertTrue(
                        without.markers().stream()
                                .anyMatch(m ->
                                        m.kind() == Marker.Kind.MOB
                                                && m.spot() == without.map().goal()),
                        "No guards at " + sample.name() + " seed " + seed);
            }
        }
        // A goal full of stairs may have no room even for this.
        assertTrue(kept > 150, "Only " + kept + " of 180 goals had the space");
    }

    private static int size(Plan plan) {
        try {
            var bytes = new java.io.ByteArrayOutputStream();
            NbtIo.writeAnyTag(
                    Plan.CODEC.encodeStart(NbtOps.INSTANCE, plan).getOrThrow(AssertionError::new),
                    new java.io.DataOutputStream(bytes));
            return bytes.size();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String block(String id) {
        int properties = id.indexOf('[');
        return properties < 0 ? id : id.substring(0, properties);
    }

    /** Whether all blocks of one variant of the room's first piece are in it. */
    private static boolean recognized(Recipe recipe, String type, Plan plan, int spot) {
        List<String> names = recipe.rooms().get(type).pieces().get(RoomType.ANY_STYLE);
        List<String> here =
                plan.markers().stream()
                        .filter(marker -> marker.spot() == spot)
                        .map(marker ->
                                marker.kind() == Marker.Kind.LOOT
                                        ? "minecraft:chest"
                                        : block(marker.id()))
                        .toList();
        return recipe.pieces().get(names.get(0)).variants().stream()
                .anyMatch(variant ->
                        variant.turns().get(0).stream()
                                .allMatch(cell -> here.contains(block(cell.id()))));
    }
}
