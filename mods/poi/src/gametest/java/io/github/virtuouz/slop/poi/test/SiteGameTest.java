package io.github.virtuouz.slop.poi.test;

import com.google.gson.JsonObject;
import com.mojang.serialization.Codec;
import io.github.virtuouz.slop.poi.planner.Site;
import io.github.virtuouz.slop.poi.planner.data.Floors;
import io.github.virtuouz.slop.poi.planner.data.IntRange;
import io.github.virtuouz.slop.poi.planner.data.Poi;
import io.github.virtuouz.slop.poi.planner.data.SiteRules;
import io.github.virtuouz.slop.poi.planner.data.Size;
import io.github.virtuouz.slop.poi.planner.plan.Facing;
import io.github.virtuouz.slop.poi.site.SiteFinder;
import io.github.virtuouz.slop.poi.site.SiteKind;
import io.github.virtuouz.slop.poi.site.SiteKinds;
import io.github.virtuouz.slop.poi.site.Terrain;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterLists;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.flat.FlatLayerInfo;
import net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorSettings;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Sites on the game's own terrain generators and on flat, void and very high land. No chunk is
 * made: the finder only asks the generators. The shares, times and a few drawings go to the log.
 */
public final class SiteGameTest implements FabricGameTest {
    private static final Logger LOGGER = LoggerFactory.getLogger("slop_poi_test");
    private static final long SEED = 20261224L;

    /** One kind of land. */
    private record Land(
            String name,
            ChunkGenerator generator,
            LevelHeightAccessor heights,
            RandomState random,
            RegistryAccess registries,
            SiteFinder.Others others) {
        SiteFinder.Request at(ChunkPos chunk) {
            return new SiteFinder.Request(
                    generator, heights, random, chunk, SEED, registries, others);
        }

        NoiseColumn column(int x, int z) {
            return generator.getBaseColumn(x, z, heights, random);
        }
    }

    /** A site with the chunk it was found from. */
    private record At(ChunkPos chunk, SiteFinder.Found found) {}

    @GameTest(template = EMPTY_STRUCTURE, batch = "sites", timeoutTicks = 1200)
    public void sitesOnTheOverworld(GameTestHelper helper) {
        Land land = overworld(helper);
        List<At> surface = survey(helper, land, poi("slop_poi:surface"), 150, 40);
        for (At at : surface) {
            checkGround(helper, land, at, 1);
        }
        draw(land, "surface", surface);

        List<At> under = survey(helper, land, poi("slop_poi:underground"), 100, 60);
        under.forEach(at -> checkDry(helper, land, at));
        draw(land, "underground", under);

        JsonObject shaft = new JsonObject();
        shaft.addProperty("shaft", true);
        survey(helper, land, poi(rules("slop_poi:underground", List.of(), shaft)), 40, 30);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "sites", timeoutTicks = 1200)
    public void sitesInTheNetherAndTheEnd(GameTestHelper helper) {
        Land nether = dimension(helper, "nether", Level.NETHER, NoiseGeneratorSettings.NETHER);
        List<At> below = survey(helper, nether, poi("slop_poi:below_ceiling"), 200, 30);
        for (At at : below) {
            checkBelowCeiling(helper, nether, at);
        }
        draw(nether, "below_ceiling", below);
        refused(helper, nether, poi("slop_poi:surface"), "ceiling");

        Land end = dimension(helper, "end", Level.END, NoiseGeneratorSettings.END);
        List<At> islands = survey(helper, end, poi("slop_poi:floating_island"), 100, 15);
        for (At at : islands) {
            checkGround(helper, end, at, 4);
        }
        draw(end, "floating_island", islands);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "sites")
    public void flatVoidAndHighLand(GameTestHelper helper) {
        Land flat = flat(helper, "flat", 4);
        for (At at : survey(helper, flat, poi("slop_poi:surface"), 100, 100)) {
            helper.assertTrue(at.found().site().ground().isEmpty(), "Flat ground isn't flat");
            helper.assertTrue(at.found().origin().getY() == -60, "Wrong floor " + at.found());
        }
        refused(helper, flat, poi("slop_poi:underground"), "too little rock");
        refused(helper, flat, poi("slop_poi:below_ceiling"), "no ground under a ceiling");
        refused(helper, flat, poi("slop_poi:floating_island"), "not an island");

        Land empty = flat(helper, "void", 0);
        refused(helper, empty, poi("slop_poi:surface"), "void");
        refused(helper, empty, poi("slop_poi:underground"), "void");
        refused(helper, empty, poi("slop_poi:below_ceiling"), "no ground under a ceiling");
        refused(helper, empty, poi("slop_poi:floating_island"), "void");

        // Solid up to y 300 of a world that ends at 320.
        Land high = flat(helper, "high", 364);
        for (At at : survey(helper, high, poi("slop_poi:surface"), 100, 100)) {
            helper.assertTrue(at.found().origin().getY() == 300, "Wrong floor " + at.found());
            helper.assertTrue(at.found().site().height() == 20, "Above the world " + at.found());
        }
        Poi tall = poi(SiteRules.of("slop_poi:surface"), new IntRange(30, 40));
        refused(helper, high, tall, "build limit");
        survey(helper, high, poi("slop_poi:underground"), 100, 100);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "sites", timeoutTicks = 1200)
    public void sameSeedSameSiteOnEveryThread(GameTestHelper helper) {
        Land land = overworld(helper);
        for (String kind : List.of("slop_poi:surface", "slop_poi:underground")) {
            Poi poi = poi(kind);
            List<SiteFinder.Result> one =
                    IntStream.range(0, 40)
                            .mapToObj(i -> SiteFinder.find(land.at(chunk(i)), "test:a", poi))
                            .toList();
            List<SiteFinder.Result> many =
                    IntStream.range(0, 40)
                            .parallel()
                            .mapToObj(i -> SiteFinder.find(land.at(chunk(i)), "test:a", poi))
                            .toList();
            helper.assertTrue(one.equals(many), "Threads disagree: " + kind);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "sites")
    public void conditionsAreKept(GameTestHelper helper) {
        Land flat = flat(helper, "flat", 4);
        String kind = "slop_poi:surface";
        SiteRules base = SiteRules.of(kind);

        // The flat land is its own generator, so it belongs to no dimension.
        refused(
                helper,
                flat,
                poi(with(base, List.of(), List.of("minecraft:overworld"), 0, 0)),
                "no known dimension");
        MinecraftServer server = helper.getLevel().getServer();
        Land nether = dimension(helper, "nether", Level.NETHER, NoiseGeneratorSettings.NETHER);
        refused(
                helper,
                nether,
                poi(
                        with(
                                SiteRules.of("slop_poi:below_ceiling"),
                                List.of(),
                                List.of("minecraft:overworld"),
                                0,
                                0)),
                "not in minecraft:the_nether");
        Land real =
                new Land(
                        "server",
                        server.overworld().getChunkSource().getGenerator(),
                        server.overworld(),
                        server.overworld().getChunkSource().randomState(),
                        server.registryAccess(),
                        null);
        SiteFinder.Result there =
                SiteFinder.find(
                        real.at(chunk(1)),
                        "test:a",
                        poi(with(base, List.of(), List.of("minecraft:overworld"), 0, 0)));
        helper.assertTrue(there.found().isPresent(), "Its own dimension: " + there.reason());

        refused(
                helper,
                flat,
                poi(with(base, List.of("minecraft:desert"), List.of(), 0, 0)),
                "wrong biome");
        for (String biome : List.of("minecraft:plains", "#minecraft:is_overworld")) {
            SiteFinder.Result found =
                    SiteFinder.find(
                            flat.at(chunk(1)),
                            "test:a",
                            poi(with(base, List.of(biome), List.of(), 0, 0)));
            helper.assertTrue(found.found().isPresent(), biome + ": " + found.reason());
        }

        SiteRules far = with(base, List.of(), List.of(), 1000, 0);
        helper.assertTrue(
                SiteFinder.find(flat.at(new ChunkPos(10, 10)), "test:a", poi(far))
                        .reason()
                        .contains("spawn"),
                "Built near the spawn");
        helper.assertTrue(
                SiteFinder.find(flat.at(new ChunkPos(100, 100)), "test:a", poi(far))
                        .found()
                        .isPresent(),
                "Not built far from the spawn");

        refused(helper, flat, poi(with(base, List.of(), List.of(), 0, 100)), "isn't known");
        apart(helper, flat);

        SiteRules low =
                new SiteRules(
                        kind,
                        List.of(),
                        List.of(),
                        Optional.of(0),
                        Optional.empty(),
                        0,
                        0,
                        new JsonObject());
        refused(helper, flat, poi(low), "outside min_y");

        refused(helper, flat, poi("slop_poi:sky"), "no kind of site");
        JsonObject typo = new JsonObject();
        typo.addProperty("max_slop", 1);
        refused(helper, flat, poi(rules(kind, List.of(), typo)), "unknown field: max_slop");
        helper.succeed();
    }

    /** A kind from another mod. */
    private static final class Here implements SiteKind<Unit> {
        @Override
        public Codec<Unit> settings() {
            return Codec.unit(Unit.NONE);
        }

        @Override
        public Verdict judge(Footprint area, Terrain terrain, Unit settings, Random random) {
            return new Spot(70, area.maxHeight(), Facing.NORTH, List.of());
        }
    }

    private enum Unit {
        NONE
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "sites")
    public void otherModsAddKinds(GameTestHelper helper) {
        String id = "slop_poi_test:here";
        if (SiteKinds.get(id).isEmpty()) {
            SiteKinds.register(ResourceLocation.parse(id), new Here());
        }
        SiteFinder.Result result =
                SiteFinder.find(flat(helper, "void", 0).at(chunk(3)), "test:a", poi(id));
        helper.assertTrue(
                result.found().map(found -> found.site().kind().equals(id)).orElse(false),
                result.reason());
        helper.succeed();
    }

    /** No two places nearer than asked, and most chunks still get their turn. */
    private static void apart(GameTestHelper helper, Land land) {
        var placement = new RandomSpreadStructurePlacement(8, 2, RandomSpreadType.LINEAR, 148);
        Land spread =
                new Land(
                        land.name(),
                        land.generator(),
                        land.heights(),
                        land.random(),
                        land.registries(),
                        SiteFinder.Others.of(placement, SEED));
        Poi poi = poi(with(SiteRules.of("slop_poi:surface"), List.of(), List.of(), 0, 100));
        List<ChunkPos> built = new ArrayList<>();
        int tried = 0;
        for (int x = -80; x < 80; x += 8) {
            for (int z = -80; z < 80; z += 8) {
                ChunkPos chunk = placement.getPotentialStructureChunk(SEED, x, z);
                tried++;
                if (SiteFinder.find(spread.at(chunk), "test:a", poi).found().isPresent()) {
                    built.add(chunk);
                }
            }
        }
        for (ChunkPos a : built) {
            for (ChunkPos b : built) {
                double blocks = 16 * Math.hypot(a.x - b.x, a.z - b.z);
                helper.assertTrue(a.equals(b) || blocks >= 100, "Too close: " + a + " " + b);
            }
        }
        LOGGER.info("apart 100 blocks, spacing 8 chunks: {} of {} built", built.size(), tried);
        helper.assertTrue(built.size() > tried / 4, "Hardly anything left: " + built.size());
    }

    /** Tries many chunks, logs the share and the time, and returns the sites. */
    private static List<At> survey(
            GameTestHelper helper, Land land, Poi poi, int tries, int leastPercent) {
        List<At> found = new ArrayList<>();
        Map<String, Integer> reasons = new TreeMap<>();
        long[] times = new long[tries];
        long columns = 0;
        for (int i = 0; i < tries; i++) {
            ChunkPos chunk = chunk(i);
            SiteFinder.Request request = land.at(chunk);
            long start = System.nanoTime();
            SiteFinder.Result result = SiteFinder.find(request, "test:a", poi);
            times[i] = System.nanoTime() - start;
            columns += result.columns();
            helper.assertTrue(result.columns() <= SiteFinder.MOST_COLUMNS, "Too many columns");
            if (result.found().isPresent()) {
                found.add(new At(chunk, result.found().get()));
            } else {
                reasons.merge(result.reason(), 1, Integer::sum);
            }
        }
        Arrays.sort(times);
        String kind = poi.site().kind() + (poi.site().settings().size() > 0 ? " shaft" : "");
        LOGGER.info(
                "{} {}: {} of {} found, {} columns and {} ms per try (median {}, 95% {}, worst {});"
                        + " refused {}",
                land.name(),
                kind,
                found.size(),
                tries,
                columns / tries,
                millis(Arrays.stream(times).sum() / tries),
                millis(times[tries / 2]),
                millis(times[tries * 95 / 100]),
                millis(times[tries - 1]),
                reasons);
        helper.assertTrue(
                found.size() * 100 >= tries * leastPercent,
                land.name() + " " + kind + ": only " + found.size() + ", " + reasons);
        return found;
    }

    private static String millis(long nanos) {
        return String.format(java.util.Locale.ROOT, "%.2f", nanos / 1e6);
    }

    /** Chunks far apart and away from the middle of the End. */
    private static ChunkPos chunk(int i) {
        return new ChunkPos(100 + 61 * (i % 20), 100 + 67 * (i / 20));
    }

    private static void refused(GameTestHelper helper, Land land, Poi poi, String why) {
        for (int i = 0; i < 20; i++) {
            SiteFinder.Result result = SiteFinder.find(land.at(chunk(i)), "test:a", poi);
            helper.assertTrue(
                    result.found().isEmpty() && result.reason().contains(why),
                    land.name()
                            + " "
                            + poi.site().kind()
                            + ": "
                            + why
                            + " expected, got "
                            + result);
        }
    }

    /** Every column of a site has ground close to what the planner is told, and no lava or sea. */
    private static void checkGround(GameTestHelper helper, Land land, At at, int off) {
        Site site = at.found().site();
        BlockPos origin = at.found().origin();
        int wrong = 0;
        for (int z = 0; z < site.length(); z++) {
            for (int x = 0; x < site.width(); x++) {
                NoiseColumn column = land.column(origin.getX() + x, origin.getZ() + z);
                int ground = ground(land, column);
                helper.assertTrue(
                        ground > land.heights().getMinBuildHeight(), "Over the void " + at);
                int water = 0;
                while (!column.getBlock(ground + water).isAir()) {
                    helper.assertTrue(
                            !column.getBlock(ground + water).is(Blocks.LAVA), "In lava " + at);
                    water++;
                }
                helper.assertTrue(water <= 2, "In water " + water + " deep " + at);
                if (Math.abs(ground - origin.getY() - site.groundAt(x, z)) > off) {
                    wrong++;
                }
            }
        }
        helper.assertTrue(
                wrong * 20 <= site.width() * site.length(),
                wrong + " columns are off by more than " + off + ": " + at);
    }

    private static int ground(Land land, NoiseColumn column) {
        int y = land.heights().getMaxBuildHeight();
        while (y > land.heights().getMinBuildHeight()) {
            BlockState below = column.getBlock(y - 1);
            if (!below.isAir() && below.getFluidState().isEmpty()) {
                break;
            }
            y--;
        }
        return y;
    }

    private static void checkDry(GameTestHelper helper, Land land, At at) {
        Site site = at.found().site();
        BlockPos origin = at.found().origin();
        for (int z = 0; z < site.length(); z++) {
            for (int x = 0; x < site.width(); x++) {
                NoiseColumn column = land.column(origin.getX() + x, origin.getZ() + z);
                for (int y = origin.getY() - 1; y <= origin.getY() + site.height(); y++) {
                    helper.assertTrue(
                            column.getBlock(y).getFluidState().isEmpty(), "A fluid inside " + at);
                }
                helper.assertTrue(site.groundAt(x, z) > site.height(), "Not buried " + at);
            }
        }
    }

    private static void checkBelowCeiling(GameTestHelper helper, Land land, At at) {
        Site site = at.found().site();
        BlockPos origin = at.found().origin();
        for (int z = 0; z < site.length(); z++) {
            for (int x = 0; x < site.width(); x++) {
                NoiseColumn column = land.column(origin.getX() + x, origin.getZ() + z);
                int roof = ground(land, column);
                helper.assertTrue(origin.getY() + site.height() < roof, "In the ceiling " + at);
                int ground = origin.getY() + site.groundAt(x, z);
                for (int y = ground - 2; y < origin.getY() + site.height(); y++) {
                    helper.assertTrue(
                            column.getBlock(y).getFluidState().isEmpty(), "Lava there " + at);
                }
            }
        }
    }

    /**
     * Two sites of a kind, cut through along x in the middle of the site: {@code #} solid, {@code
     * ~} water, {@code !} lava, {@code .} air, {@code +} air inside the site, {@code %} rock inside
     * it.
     */
    private static void draw(Land land, String kind, List<At> found) {
        for (At at : found.stream().limit(2).toList()) {
            Site site = at.found().site();
            BlockPos origin = at.found().origin();
            int around = 8;
            int z = origin.getZ() + site.length() / 2;
            List<NoiseColumn> columns =
                    IntStream.range(-around, site.width() + around)
                            .mapToObj(x -> land.column(origin.getX() + x, z))
                            .toList();
            int bottom = origin.getY() - 8;
            int top = origin.getY() + site.height() + 6;
            if (kind.equals("underground")) {
                top = origin.getY() + site.groundAt(site.width() / 2, site.length() / 2) + 4;
            }
            StringBuilder picture = new StringBuilder();
            for (int y = top; y >= bottom; y--) {
                int height = y;
                picture.append(String.format("%5d ", y))
                        .append(
                                IntStream.range(0, columns.size())
                                        .mapToObj(i -> {
                                            int x = i - around;
                                            boolean inside =
                                                    x >= 0
                                                            && x < site.width()
                                                            && height >= origin.getY()
                                                            && height
                                                                    < origin.getY() + site.height();
                                            return cell(columns.get(i).getBlock(height), inside);
                                        })
                                        .collect(Collectors.joining()))
                        .append('\n');
            }
            LOGGER.info(
                    "{} at {} {}x{}x{} facing {}\n{}",
                    kind,
                    origin.toShortString(),
                    site.width(),
                    site.height(),
                    site.length(),
                    site.entrance(),
                    picture);
        }
    }

    private static String cell(BlockState state, boolean inside) {
        if (state.is(Blocks.WATER)) {
            return "~";
        }
        if (state.is(Blocks.LAVA)) {
            return "!";
        }
        if (state.isAir()) {
            return inside ? "+" : ".";
        }
        return inside ? "%" : "#";
    }

    private static Land overworld(GameTestHelper helper) {
        RegistryAccess registries = helper.getLevel().getServer().registryAccess();
        var biomes =
                MultiNoiseBiomeSource.createFromPreset(
                        registries
                                .registryOrThrow(Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST)
                                .getHolderOrThrow(MultiNoiseBiomeSourceParameterLists.OVERWORLD));
        var settings =
                registries
                        .registryOrThrow(Registries.NOISE_SETTINGS)
                        .getHolderOrThrow(NoiseGeneratorSettings.OVERWORLD);
        return new Land(
                "overworld",
                new NoiseBasedChunkGenerator(biomes, settings),
                LevelHeightAccessor.create(-64, 384),
                RandomState.create(
                        registries.asGetterLookup(), NoiseGeneratorSettings.OVERWORLD, SEED),
                registries,
                null);
    }

    /** The server's own generator of a dimension, with a fixed seed. */
    private static Land dimension(
            GameTestHelper helper,
            String name,
            net.minecraft.resources.ResourceKey<Level> level,
            net.minecraft.resources.ResourceKey<NoiseGeneratorSettings> settings) {
        MinecraftServer server = helper.getLevel().getServer();
        return new Land(
                name,
                server.getLevel(level).getChunkSource().getGenerator(),
                LevelHeightAccessor.create(0, 256),
                RandomState.create(server.registryAccess().asGetterLookup(), settings, SEED),
                server.registryAccess(),
                null);
    }

    private static Land flat(GameTestHelper helper, String name, int layers) {
        RegistryAccess registries = helper.getLevel().getServer().registryAccess();
        Holder<Biome> plains =
                registries.registryOrThrow(Registries.BIOME).getHolderOrThrow(Biomes.PLAINS);
        FlatLevelGeneratorSettings settings =
                new FlatLevelGeneratorSettings(Optional.empty(), plains, List.of())
                        .withBiomeAndLayers(
                                layers == 0
                                        ? List.of()
                                        : List.of(new FlatLayerInfo(layers, Blocks.STONE)),
                                Optional.empty(),
                                plains);
        return new Land(
                name,
                new FlatLevelSource(settings),
                LevelHeightAccessor.create(-64, 384),
                RandomState.create(
                        registries.asGetterLookup(), NoiseGeneratorSettings.OVERWORLD, SEED),
                registries,
                null);
    }

    private static Poi poi(String kind) {
        return poi(SiteRules.of(kind));
    }

    private static Poi poi(SiteRules rules) {
        return poi(rules, new IntRange(10, 30));
    }

    private static Poi poi(SiteRules rules, IntRange height) {
        return new Poi(
                "test:purpose",
                List.of(),
                List.of(),
                rules,
                new Size(new IntRange(7, 15), new IntRange(7, 15), height),
                1,
                Floors.DEFAULT);
    }

    private static SiteRules rules(String kind, List<String> biomes, JsonObject settings) {
        return new SiteRules(
                kind, biomes, List.of(), Optional.empty(), Optional.empty(), 0, 0, settings);
    }

    private static SiteRules with(
            SiteRules base,
            List<String> biomes,
            List<String> dimensions,
            int spawnDistance,
            int apart) {
        return new SiteRules(
                base.kind(),
                biomes,
                dimensions,
                Optional.empty(),
                Optional.empty(),
                spawnDistance,
                apart,
                new JsonObject());
    }
}
