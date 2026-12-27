package io.github.virtuouz.slop.poi.planner;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.poi.planner.data.History;
import io.github.virtuouz.slop.poi.planner.data.IntRange;
import io.github.virtuouz.slop.poi.planner.data.Poi;
import io.github.virtuouz.slop.poi.planner.data.Purpose;
import io.github.virtuouz.slop.poi.planner.data.RoomType;
import io.github.virtuouz.slop.poi.planner.data.Style;
import io.github.virtuouz.slop.poi.planner.plan.Box;
import io.github.virtuouz.slop.poi.planner.plan.Damage;
import io.github.virtuouz.slop.poi.planner.plan.Marker;
import io.github.virtuouz.slop.poi.planner.plan.Opening;
import io.github.virtuouz.slop.poi.planner.plan.Plan;
import io.github.virtuouz.slop.poi.planner.plan.Pos;
import io.github.virtuouz.slop.poi.planner.plan.Room;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The house used for the four pictures, including the shipped furniture. */
public class HistoryTest {
    private static final String SAMPLE = "/history/data/review/slop_poi/";
    private static final String MOD = "/data/slop_poi/slop_poi/";
    private static final Planner PLANNER = Planner.standard();
    private static final Set<String> DEBRIS =
            Set.of(
                    "minecraft:blackstone",
                    "minecraft:cobbled_deepslate",
                    "minecraft:moss_block",
                    "minecraft:snow_block",
                    "minecraft:basalt",
                    "minecraft:sand");
    private static Recipe house;

    private static <T> T read(Codec<T> codec, String name) throws IOException {
        try (var input =
                new InputStreamReader(
                        HistoryTest.class.getResourceAsStream(name + ".json"),
                        StandardCharsets.UTF_8)) {
            return Examples.read(codec, JsonParser.parseReader(input));
        }
    }

    @BeforeAll
    public static void load() throws IOException {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        Map<String, RoomType> rooms = new TreeMap<>();
        for (String name : List.of("gate", "kitchen", "guard_room", "storeroom")) {
            rooms.put("slop_poi:" + name, read(RoomType.CODEC, MOD + "room/" + name));
        }
        Map<String, History> histories = new TreeMap<>();
        for (String name : List.of("abandoned", "burned", "occupied")) {
            histories.put("slop_poi:" + name, read(History.CODEC, MOD + "history/" + name));
        }
        histories.put("review:whole", read(History.CODEC, SAMPLE + "history/whole"));
        Path timber =
                Path.of(System.getProperty("slop.poi.examples"))
                        .resolveSibling("outside/slop_poi/style/timber.json");
        Catalog catalog =
                Catalog.of(
                        new Catalog.Files(
                                Map.of("review:house", read(Poi.CODEC, SAMPLE + "poi/house")),
                                Map.of(
                                        "review:house",
                                        read(Purpose.CODEC, SAMPLE + "purpose/house")),
                                rooms,
                                Map.of(
                                        "review:timber",
                                        Examples.read(
                                                Style.CODEC,
                                                JsonParser.parseString(Files.readString(timber)))),
                                histories,
                                Map.of("slop_poi:line", Examples.shape("line")),
                                Map.of(),
                                FurnishTest.shippedPieces()),
                        Examples.EVERYTHING);
        assertEquals(List.of(), catalog.problems());
        house = catalog.recipe("review:house").orElseThrow();
    }

    public static Recipe house(String history) {
        return Review.only(house, "review:timber", history);
    }

    public static Plan plan(Recipe recipe, int seed, Damage.Climate climate) {
        Site flat = Review.site(recipe, seed, 200);
        Site site =
                new Site(
                        flat.kind(),
                        flat.width(),
                        flat.length(),
                        flat.height(),
                        flat.entrance(),
                        List.of(),
                        climate == Damage.Climate.NETHER
                                ? "minecraft:the_nether"
                                : "minecraft:overworld",
                        climate);
        Planner.Result result = PLANNER.plan(recipe, site, seed);
        return result.plan().orElseThrow(() -> new AssertionError(seed + " " + result.reason()));
    }

    @Test
    void theSameHouseHasFourHistories() {
        Plan whole = plan(house("review:whole"), 16, Damage.Climate.MILD);
        Plan occupied = plan(house("slop_poi:occupied"), 16, Damage.Climate.MILD);
        assertTrue(whole.damage().isEmpty());
        assertTrue(occupied.damage().isEmpty());
        assertEquals(whole.openings(), occupied.openings());
        assertEquals(3, house("slop_poi:occupied").poi().maxMobs());
        assertFalse(house("slop_poi:occupied").pieces().isEmpty());
        assertTrue(occupied.markers().stream().anyMatch(m -> m.kind() == Marker.Kind.LOOT));
        long guards = occupied.markers().stream().filter(m -> m.kind() == Marker.Kind.MOB).count();
        assertTrue(guards > 0 && guards <= 3);
        for (String name : List.of("slop_poi:abandoned", "slop_poi:burned")) {
            Recipe recipe = house(name);
            Plan plan = plan(recipe, 16, Damage.Climate.MILD);
            assertEquals(whole.rooms(), plan.rooms());
            assertEquals(whole.volumes(), plan.volumes());
            assertEquals(whole.rooms(), occupied.rooms());
            assertEquals(plan, plan(recipe, 16, Damage.Climate.MILD));
            assertEquals(
                    plan,
                    Examples.read(
                            Plan.CODEC,
                            Plan.CODEC.encodeStart(JsonOps.INSTANCE, plan).getOrThrow()));
            Damage damage = plan.damage().orElseThrow();
            History history = recipe.histories().get(name);
            assertEquals(history.kind() == History.Kind.BURNED, damage.fire());
            for (Marker marker : plan.markers()) {
                if (marker.kind() == Marker.Kind.LOOT) {
                    assertEquals(history.loot().getFirst().id(), marker.id());
                } else if (marker.kind() == Marker.Kind.MOB) {
                    assertEquals(history.mobs().getFirst().id(), marker.id());
                }
            }
            if (damage.fire()) {
                assertTrue(
                        plan.markers().stream()
                                .anyMatch(m ->
                                        m.id().equals(Marker.FIREPLACE)
                                                && m.pos().equals(damage.source())));
            }
        }
    }

    @Test
    void aFireWidensUpwardsAndALeakNarrowsDownwards() {
        Pos origin = new Pos(5, 10, 5);
        Damage fire = new Damage(origin, Damage.Climate.MILD, true, 12, List.of());
        assertTrue(fire.reach(9, 10, 5) < 0);
        assertTrue(fire.reach(9, 16, 5) > 0);
        assertTrue(fire.reach(5, 8, 5) < 0);
        Damage leak = new Damage(origin, Damage.Climate.MILD, false, 4, List.of());
        assertTrue(leak.reach(8, 10, 5) > 0);
        assertTrue(leak.reach(8, 3, 5) < 0);
    }

    @Test
    void theStairsStayClearAndNothingCutsThroughTheCrypt() {
        IntRange none = new IntRange(0, 0);
        for (LayoutTest.Place place :
                List.of(
                        LayoutTest.place(
                                "keep",
                                "slop_poi:surface",
                                33,
                                40,
                                new IntRange(1, 4),
                                new IntRange(1, 1)),
                        LayoutTest.place(
                                "crypt",
                                "slop_poi:underground",
                                48,
                                32,
                                none,
                                new IntRange(1, 3)))) {
            Recipe sample = place.recipe();
            for (String name : List.of("slop_poi:abandoned", "slop_poi:burned")) {
                History history = house.histories().get(name);
                Map<String, History> histories = new TreeMap<>();
                sample.histories().keySet().forEach(id -> histories.put(id, history));
                Recipe recipe =
                        new Recipe(
                                sample.id(),
                                sample.poi(),
                                sample.purpose(),
                                sample.shape(),
                                sample.rooms(),
                                sample.roomTags(),
                                sample.styles(),
                                histories,
                                sample.pieces());
                for (int seed = 0; seed < 16; seed++) {
                    Plan plan = PLANNER.plan(recipe, place.site(seed), seed).plan().orElseThrow();
                    assertTrue(plan.damage().isPresent());
                    assertFalse(plan.stairs().isEmpty());
                    assertEquals(List.of(), Walkthrough.walk(plan).problems());
                    if (place.kind().equals("slop_poi:underground")) {
                        assertEquals(1, plan.openings().size());
                    }
                }
            }
        }
    }

    @Test
    void walksDamagedHouses() {
        int plans = Integer.getInteger("slop.poi.damage.plans", 200);
        Recipe burned = house("slop_poi:burned");
        Recipe abandoned = house("slop_poi:abandoned");
        AtomicInteger falls = new AtomicInteger();
        AtomicInteger webs = new AtomicInteger();
        Set<String> deposits = java.util.concurrent.ConcurrentHashMap.newKeySet();
        long start = System.nanoTime();
        IntStream.range(0, plans)
                .parallel()
                .forEach(seed -> {
                    boolean fire = (seed & 1) == 0;
                    Damage.Climate climate = Damage.Climate.values()[seed / 2 % 4];
                    Plan plan = plan(fire ? burned : abandoned, seed, climate);
                    Damage damage = plan.damage().orElseThrow();
                    assertEquals(fire, damage.fire());
                    assertEquals(climate, damage.climate());
                    assertEquals(List.of(), Walkthrough.walk(plan).problems(), "seed " + seed);
                    for (Marker marker : plan.markers()) {
                        if (climate == Damage.Climate.NETHER) {
                            assertFalse(marker.id().startsWith("minecraft:water"));
                        }
                        if (marker.id().equals("minecraft:cobweb") && !fire) {
                            webs.incrementAndGet();
                        }
                        if (DEBRIS.contains(marker.id())) {
                            deposits.add(marker.id());
                            checkFall(plan, marker);
                            falls.incrementAndGet();
                        }
                    }
                });
        System.out.printf(
                "%d damaged houses in %.2f s, %d fallen blocks%n",
                plans, (System.nanoTime() - start) / 1e9, falls.get());
        assertTrue(falls.get() > 0);
        assertTrue(webs.get() > 0);
        if (plans >= 200) {
            assertTrue(deposits.containsAll(DEBRIS), deposits.toString());
        }
    }

    private static void checkFall(Plan plan, Marker marker) {
        Room room =
                plan.rooms().stream()
                        .filter(r -> r.spot() == marker.spot())
                        .findFirst()
                        .orElseThrow();
        Box box = room.box();
        Pos at = marker.pos();
        assertEquals(box.from().y(), at.y());
        Pos above = new Pos(at.x(), at.y() + box.height(), at.z());
        assertTrue(
                plan.openings().stream()
                        .filter(o -> o.kind().equals("breach"))
                        .map(Opening::box)
                        .anyMatch(hole -> hole.from().equals(above)),
                "seed " + plan.seed());
    }
}
