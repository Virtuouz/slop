package io.github.virtuouz.slop.poi.locate;

import com.google.gson.JsonObject;
import io.github.virtuouz.slop.poi.SlopPoi;
import io.github.virtuouz.slop.poi.planner.Catalog;
import io.github.virtuouz.slop.poi.planner.Recipe;
import io.github.virtuouz.slop.poi.planner.data.Poi;
import io.github.virtuouz.slop.poi.planner.data.SiteRules;
import io.github.virtuouz.slop.poi.site.SiteFinder;
import io.github.virtuouz.slop.poi.world.OutsideSamples;
import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import java.util.stream.IntStream;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.ChunkPos;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * What the search for sites costs in an ordinary world, for the log and docs/performance.md. {@code
 * places} is the same number in two runs that found the same places. It checks nothing and only
 * runs when asked for:
 *
 * <pre>./gradlew :mods:poi:runGameTest -PpoiSites=200</pre>
 */
public final class SiteSurvey implements FabricGameTest {
    private static final Logger LOGGER = LoggerFactory.getLogger("slop_poi_survey");
    private static final int SPOTS = Integer.parseInt("0" + System.getProperty("slop.poi.sites"));
    private static final int SEARCHES = 10;
    private static final long SEED = 297;

    private static final List<BlockPos> SEEN =
            List.of(
                    new BlockPos(360, 72, 888),
                    new BlockPos(3176, 72, -2936),
                    new BlockPos(2392, 69, 344),
                    new BlockPos(248, 72, 872),
                    new BlockPos(3768, 68, 3672),
                    new BlockPos(3784, 64, 1624),
                    new BlockPos(600, 93, 584),
                    new BlockPos(3384, 92, -184),
                    new BlockPos(3960, 122, 104),
                    new BlockPos(-3192, 98, -3064),
                    new BlockPos(1096, 112, -3896),
                    new BlockPos(920, 67, 472));
    private static final List<BlockPos> SEEN_IN_THE_NETHER =
            List.of(
                    new BlockPos(0, 60, 0),
                    new BlockPos(600, 60, 600),
                    new BlockPos(-600, 60, 400));

    @GameTest(template = EMPTY_STRUCTURE, batch = "slopPoiSurvey", timeoutTicks = 100000)
    public void survey(GameTestHelper helper) {
        if (SPOTS > 0) {
            MinecraftServer server = helper.getLevel().getServer();
            Catalog tests = SlopPoi.catalog();
            for (RealLand land :
                    List.of(
                            RealLand.overworld(server, SEED),
                            RealLand.nether(server, SEED),
                            RealLand.end(server, SEED))) {
                asks(land);
            }
            try {
                for (Catalog catalog : List.of(tests, OutsideSamples.catalog())) {
                    set(catalog);
                    String name = catalog == tests ? "test places" : "samples";
                    made(RealLand.overworld(server, SEED), name);
                    made(RealLand.nether(server, SEED), name);
                }
            } finally {
                set(tests);
            }
            for (Catalog catalog : List.of(tests, OutsideSamples.catalog())) {
                for (Recipe recipe : catalog.recipes().values()) {
                    // The three styles of a sample have the same sites.
                    if (!recipe.id().endsWith("pale") && !recipe.id().endsWith("timber")) {
                        spots(land(server, recipe.poi().site().kind()), recipe.id(), recipe.poi());
                    }
                }
            }
            Poi tower = tests.recipe("slop_poi_test:watchtower").orElseThrow().poi();
            for (String biome :
                    List.of("#minecraft:is_forest", "minecraft:desert", "minecraft:cherry_grove")) {
                spots(
                        land(server, tower.site().kind()),
                        "watchtower in " + biome,
                        in(tower, biome));
            }
            try {
                for (Catalog catalog : List.of(tests, OutsideSamples.catalog())) {
                    set(catalog);
                    String name = catalog == tests ? "test places" : "samples";
                    for (String kind :
                            List.of("surface", "underground", "below_ceiling", "floating_island")) {
                        if (catalog.recipes().values().stream()
                                .anyMatch(r -> r.poi().site().kind().equals("slop_poi:" + kind))) {
                            searches(
                                    land(server, "slop_poi:" + kind),
                                    "slop_poi:" + kind,
                                    name,
                                    IntStream.range(0, SEARCHES)
                                            .mapToObj(
                                                    i -> new BlockPos(20000 + 9000 * i, 64, 20000))
                                            .toList(),
                                    2000);
                        }
                    }
                }
                // Where /locate was seen to take minutes, in the world it was seen in.
                set(OutsideSamples.catalog());
                searches(
                        RealLand.overworld(server, 1),
                        "slop_poi:surface",
                        "samples, as in the issue",
                        SEEN,
                        2000);
                searches(
                        RealLand.nether(server, 1),
                        "slop_poi:below_ceiling",
                        "samples, as in the issue",
                        SEEN_IN_THE_NETHER,
                        2000);
                Recipe recipe = tests.recipe("slop_poi_test:watchtower").orElseThrow();
                for (String biome :
                        List.of(
                                "#minecraft:is_forest",
                                "minecraft:desert",
                                "minecraft:cherry_grove",
                                "minecraft:mushroom_fields")) {
                    set(only(recipe, in(tower, biome)));
                    searches(
                            RealLand.overworld(server, SEED),
                            "slop_poi:surface",
                            "a tower only in " + biome,
                            List.of(
                                    new BlockPos(20000, 64, 20000),
                                    new BlockPos(-20000, 64, 20000),
                                    new BlockPos(20000, 64, -20000)),
                            1200);
                }
            } finally {
                set(tests);
            }
        }
        helper.succeed();
    }

    private static RealLand land(MinecraftServer server, String kind) {
        return switch (kind) {
            case "slop_poi:below_ceiling" -> RealLand.nether(server, SEED);
            case "slop_poi:floating_island" -> RealLand.end(server, SEED);
            default -> RealLand.overworld(server, SEED);
        };
    }

    private static Poi in(Poi poi, String biome) {
        SiteRules rules = poi.site();
        return new Poi(
                poi.purpose(),
                poi.styles(),
                poi.histories(),
                new SiteRules(
                        rules.kind(),
                        List.of(biome),
                        rules.dimensions(),
                        rules.minY(),
                        rules.maxY(),
                        0,
                        0,
                        new JsonObject()),
                poi.size(),
                poi.rarity(),
                poi.floors());
    }

    /** One place alone, at many spots, whatever biome is there. */
    private static void spots(RealLand land, String name, Poi poi) {
        Map<String, Integer> refused = new TreeMap<>();
        long[] times = new long[SPOTS];
        long columns = 0;
        int found = 0;
        int places = 0;
        for (int i = 0; i < SPOTS; i++) {
            ChunkPos chunk = new ChunkPos(100 + 24 * (i % 20), 100 + 24 * (i / 20));
            long before = System.nanoTime();
            SiteFinder.Result result = SiteFinder.find(land.at(chunk), name, poi);
            times[i] = System.nanoTime() - before;
            columns += result.columns();
            found += result.found().isPresent() ? 1 : 0;
            places = 31 * places + result.found().map(at -> at.toString().hashCode()).orElse(0);
            for (String reason : result.refused()) {
                refused.merge(reason.replaceAll("-?\\d+", "#"), 1, Integer::sum);
            }
        }
        LOGGER.info(
                "SPOTS\t{}\t{}\tfound {} of {}\tcolumns {}\tms {}\tworst {}\tplaces {}\trefused {}",
                land.name,
                name,
                found,
                SPOTS,
                columns / SPOTS,
                mean(times),
                millis(Arrays.stream(times).max().orElse(0)),
                Integer.toHexString(places),
                refused);
    }

    /** What single questions to the generator cost. */
    private static void asks(RealLand land) {
        int asked = 1000;
        long start = System.nanoTime();
        for (int i = 0; i < asked; i++) {
            land.column(1000 + 100 * i, 5000);
        }
        long columns = System.nanoTime();
        for (int i = 0; i < asked; i++) {
            land.height(1000 + 100 * i, 9000);
        }
        long heights = System.nanoTime();
        for (int i = 0; i < 100 * asked; i++) {
            land.biome(1000 + 100 * i, 64 + i % 16, 13000);
        }
        long biomes = System.nanoTime();
        LOGGER.info(
                "ASKS\t{}\tcolumn {} us\theight {} us\tbiome {} us",
                land.name,
                (columns - start) / asked / 1000,
                (heights - columns) / asked / 1000,
                (biomes - heights) / asked / 100 / 1000.0);
    }

    /**
     * What generating the world pays at each spot of the mod's own structure set: the search for a
     * site for every kind of place in turn, and the plan. Only one chunk in {@code distance}² has a
     * spot.
     */
    private static void made(RealLand land, String catalog) {
        Locate.Input input = land.input(null, BlockPos.ZERO);
        Locate.Spread spread =
                input.spreads().stream()
                        .max(Comparator.comparingInt(s -> s.entries().size()))
                        .orElseThrow();
        int distance = spread.placement().spacing();
        long columns = land.generator.columns.sum();
        long before = System.nanoTime();
        int found = 0;
        for (int i = 0; i < SPOTS; i++) {
            ChunkPos chunk =
                    spread.placement()
                            .getPotentialStructureChunk(
                                    land.seed, distance * (i % 20), distance * (50 + i / 20));
            found += Locate.generated(input, spread, chunk) != null ? 1 : 0;
        }
        double millis = (System.nanoTime() - before) / 1e6;
        LOGGER.info(
                "MADE\t{}\t{}\tplaces at {} of {}\tcolumns {}\tms {} a spot, {} a chunk",
                land.name,
                catalog,
                found,
                SPOTS,
                (land.generator.columns.sum() - columns) / SPOTS,
                String.format(Locale.ROOT, "%.1f", millis / SPOTS),
                String.format(Locale.ROOT, "%.3f", millis / SPOTS / distance / distance));
    }

    /** The whole search of /slop_poi locate, from places far apart. */
    private static void searches(
            RealLand land, String structure, String catalog, List<BlockPos> starts, int most) {
        double[] times = new double[starts.size()];
        int[] spots = new int[starts.size()];
        long[] columns = new long[starts.size()];
        int found = 0;
        int places = 0;
        for (int i = 0; i < starts.size(); i++) {
            BlockPos from = starts.get(i);
            AtomicInteger asked = new AtomicInteger();
            long columnsBefore = land.generator.columns.sum() + land.generator.heights.sum();
            long before = System.nanoTime();
            Locate.Answer answer =
                    Locate.search(land.input(land.structure(structure), from), upTo(asked, most));
            times[i] = (System.nanoTime() - before) / 1e6;
            columns[i] =
                    land.generator.columns.sum() + land.generator.heights.sum() - columnsBefore;
            spots[i] = asked.get();
            if (answer != null && answer.found() != null) {
                found++;
                places = 31 * places + answer.found().getFirst().hashCode();
            }
        }
        LOGGER.info(
                "LOCATE\t{}\t{}\t{}\tfound {} of {}\tms {}\tspots {}\tcolumns {}\tplaces {}",
                land.name,
                structure,
                catalog,
                found,
                starts.size(),
                Arrays.toString(
                        Arrays.stream(times)
                                .mapToObj(t -> String.format(Locale.ROOT, "%.0f", t))
                                .toArray()),
                Arrays.toString(spots),
                Arrays.toString(columns),
                Integer.toHexString(places));
    }

    /** Never stops a search before it looked at so many spots, and counts them. */
    static Searches.Cancel upTo(AtomicInteger asked, int most) {
        return new Searches.Cancel() {
            @Override
            public boolean cancelled() {
                return asked.incrementAndGet() > most;
            }

            @Override
            @Nullable
            public <T> T unlessCancelled(Supplier<T> start) {
                return start.get();
            }
        };
    }

    private static Catalog only(Recipe recipe, Poi poi) {
        Recipe changed =
                new Recipe(
                        recipe.id(),
                        poi,
                        recipe.purpose(),
                        recipe.shape(),
                        recipe.rooms(),
                        recipe.roomTags(),
                        recipe.styles(),
                        recipe.histories(),
                        recipe.pieces());
        try {
            var made = Catalog.class.getDeclaredConstructor(SortedMap.class, List.class);
            made.setAccessible(true);
            return made.newInstance(new TreeMap<>(Map.of(recipe.id(), changed)), List.of());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    static void set(Catalog catalog) {
        try {
            Field field = SlopPoi.class.getDeclaredField("catalog");
            field.setAccessible(true);
            field.set(null, catalog);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String mean(long[] nanos) {
        return millis(Arrays.stream(nanos).sum() / nanos.length);
    }

    private static String millis(long nanos) {
        return String.format(Locale.ROOT, "%.1f", nanos / 1e6);
    }
}
