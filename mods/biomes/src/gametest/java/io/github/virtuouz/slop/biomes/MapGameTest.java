package io.github.virtuouz.slop.biomes;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.virtuouz.slop.biomes.data.Atmosphere;
import io.github.virtuouz.slop.biomes.data.PartKind;
import io.github.virtuouz.slop.biomes.data.Places;
import io.github.virtuouz.slop.biomes.data.Shape;
import io.github.virtuouz.slop.biomes.layer.Layer;
import io.github.virtuouz.slop.biomes.layer.LayerMaker;
import io.github.virtuouz.slop.biomes.layer.Layers;
import io.github.virtuouz.slop.biomes.layer.Site;
import io.github.virtuouz.slop.biomes.layer.Terrain;
import io.github.virtuouz.slop.biomes.review.Survey;
import io.github.virtuouz.slop.biomes.world.OwnBiome;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeGenerationSettings;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.BiomeSpecialEffects;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.FeatureSorter;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterLists;
import net.minecraft.world.level.biome.TheEndBiomeSource;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;

/**
 * Where biomes from files are, on maps of many worlds. The worlds aren't made: a map follows from
 * the seed alone. Biomes that are only names and locations stand in for many real ones.
 */
public final class MapGameTest implements FabricGameTest {
    private static final Settings USUAL = Settings.DEFAULTS;
    private static final String LAND = "\"#minecraft:is_overworld\": true";
    private static final String NETHER = "\"#minecraft:is_nether\": true";
    private static final String END = "\"#minecraft:is_end\": true";

    /** A dimension of the game with a seed of its own. */
    private record World(GameTestHelper helper, ResourceKey<Level> key, long seed) {
        private RegistryAccess access() {
            return helper.getLevel().registryAccess();
        }

        private BiomeSource source() {
            if (key == Level.END) {
                return TheEndBiomeSource.create(access().lookupOrThrow(Registries.BIOME));
            }
            return MultiNoiseBiomeSource.createFromPreset(
                    access().registryOrThrow(Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST)
                            .getHolderOrThrow(
                                    key == Level.NETHER
                                            ? MultiNoiseBiomeSourceParameterLists.NETHER
                                            : MultiNoiseBiomeSourceParameterLists.OVERWORLD));
        }

        private RandomState state() {
            ResourceKey<NoiseGeneratorSettings> settings =
                    key == Level.END
                            ? NoiseGeneratorSettings.END
                            : key == Level.NETHER
                                    ? NoiseGeneratorSettings.NETHER
                                    : NoiseGeneratorSettings.OVERWORLD;
            return RandomState.create(
                    access().registryOrThrow(Registries.NOISE_SETTINGS).getOrThrow(settings),
                    access().lookupOrThrow(Registries.NOISE),
                    seed);
        }

        private Layer layer(List<Holder<Biome>> ours, Settings settings, double scale) {
            return LayerMaker.make(
                    access().registryOrThrow(Registries.BIOME),
                    ours,
                    new LayerMaker.Dimension(
                            key,
                            source(),
                            state().sampler(),
                            seed,
                            scale,
                            key == Level.OVERWORLD ? 320 : 256),
                    settings);
        }

        private Layer layer(List<Holder<Biome>> ours) {
            return layer(ours, USUAL, 1);
        }
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 2000)
    public void everydayNether(GameTestHelper helper) {
        Registry<Biome> registry =
                helper.getLevel().registryAccess().registryOrThrow(Registries.BIOME);
        Holder<Biome> steppe =
                registry.getHolder(ResourceLocation.parse("slop_biomes:red_steppe")).orElseThrow();
        Holder<Biome> grove =
                registry.getHolder(ResourceLocation.parse("slop_biomes:lamplight_grove"))
                        .orElseThrow();
        List<Holder<Biome>> both = List.of(steppe, grove);
        Map<Holder<Biome>, Integer> counts = new HashMap<>();
        int land = 0;
        for (long seed : List.of(1L, 382L, 419L)) {
            Layer layer = new World(helper, Level.NETHER, seed).layer(both);
            Survey map = Survey.of(layer, 0, 0, 384, 256);
            land += map.now().length;
            for (int i = 0; i < map.now().length; i++) {
                Holder<Biome> before = map.usual()[i];
                Holder<Biome> after = map.now()[i];
                if (before != after) {
                    helper.assertTrue(
                            before.is(Biomes.NETHER_WASTES) || before.is(Biomes.CRIMSON_FOREST),
                            "Unexpected replacement of " + name(before));
                    counts.merge(after, 1, Integer::sum);
                }
            }
            for (Survey.Found part : map.found()) {
                SlopBiomes.LOGGER.info(
                        "Seed {} {} of Nether {}, eligible {}",
                        seed,
                        name(part.biome()),
                        part.ofAll(),
                        part.ofItsLand());
            }
        }
        for (Holder<Biome> biome : both) {
            int found = counts.getOrDefault(biome, 0);
            SlopBiomes.LOGGER.info("{} takes {} of {} Nether points", name(biome), found, land);
            near(helper, name(biome), (double) found / land, biome == steppe ? 0.10 : 0.06, 0.005);
        }
        helper.succeed();
    }

    /** The list gives shares of dry land, while a file gives a share of eligible biomes. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 2000)
    public void everydayLand(GameTestHelper helper) {
        Registry<Biome> registry =
                helper.getLevel().registryAccess().registryOrThrow(Registries.BIOME);
        Holder<Biome> wood =
                registry.getHolder(ResourceLocation.parse("slop_biomes:rustwood")).orElseThrow();
        Holder<Biome> heath =
                registry.getHolder(ResourceLocation.parse("slop_biomes:sleepers_heath"))
                        .orElseThrow();
        List<Holder<Biome>> both = List.of(wood, heath);
        Map<Holder<Biome>, Integer> counts = new HashMap<>();
        int land = 0;
        for (long seed : List.of(1L, 382L, 416L)) {
            Layer layer = new World(helper, Level.OVERWORLD, seed).layer(both);
            Survey map = Survey.of(layer, 0, 0, 384, 256);
            for (int i = 0; i < map.now().length; i++) {
                Holder<Biome> before = map.usual()[i];
                Holder<Biome> after = map.now()[i];
                if (!before.is(BiomeTags.IS_OCEAN) && !before.is(BiomeTags.IS_RIVER)) {
                    land++;
                }
                if (before != after) {
                    boolean allowed =
                            after == wood
                                    ? before.is(Biomes.FOREST) || before.is(Biomes.TAIGA)
                                    : after == heath
                                            && (before.is(Biomes.PLAINS)
                                                    || before.is(Biomes.WINDSWEPT_HILLS));
                    helper.assertTrue(allowed, "Unexpected replacement of " + name(before));
                    counts.merge(after, 1, Integer::sum);
                }
            }
            for (Survey.Found part : map.found()) {
                SlopBiomes.LOGGER.info(
                        "Seed {} {} of map {}, eligible {}",
                        seed,
                        name(part.biome()),
                        part.ofAll(),
                        part.ofItsLand());
            }
        }
        for (Holder<Biome> biome : both) {
            int found = counts.getOrDefault(biome, 0);
            SlopBiomes.LOGGER.info("{} takes {} of {} land points", name(biome), found, land);
            near(helper, name(biome), (double) found / land, 0.04, 0.004);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 2000)
    public void orchardWoodAndPlainShares(GameTestHelper helper) {
        var registry = helper.getLevel().registryAccess().registryOrThrow(Registries.BIOME);
        var lands =
                List.of(
                                "straight_orchard",
                                "greybeard_wood",
                                "barrel_plain",
                                "rustwood",
                                "sleepers_heath")
                        .stream()
                        .<Holder<Biome>>map(id ->
                                registry.getHolder(ResourceLocation.parse("slop_biomes:" + id))
                                        .orElseThrow())
                        .toList();
        for (long seed : List.of(1L, 382L, 418L)) {
            Layer layer = new World(helper, Level.OVERWORLD, seed).layer(lands);
            Survey map = Survey.of(layer, 0, 0, 384, 256);
            long dry =
                    java.util.Arrays.stream(map.usual())
                            .filter(b -> !b.is(BiomeTags.IS_OCEAN) && !b.is(BiomeTags.IS_RIVER))
                            .count();
            for (Survey.Found part : map.found()) {
                double fraction = part.ofAll() * map.now().length / dry;
                SlopBiomes.LOGGER.info(
                        "Survey {} {} dry {} eligible {}",
                        seed,
                        name(part.biome()),
                        fraction,
                        part.ofItsLand());
                // The one-third limit wins wherever the source land is scarce.
                double eligible = fraction / part.ofItsLand();
                double target =
                        switch (name(part.biome())) {
                            case "slop_biomes:straight_orchard" -> 0.025;
                            case "slop_biomes:greybeard_wood", "slop_biomes:barrel_plain" ->
                                    Math.min(0.025, eligible / 3);
                            default -> 0.04;
                        };
                near(helper, name(part.biome()), fraction, target, 0.005);
                helper.assertTrue(part.ofItsLand() < 0.35, "Too much " + name(part.biome()));
            }
        }
        helper.succeed();
    }

    private static List<Site> basins(World world, Layer layer) {
        RandomState state = world.state();
        Terrain.install(
                layer,
                world.access()
                        .registryOrThrow(Registries.NOISE_SETTINGS)
                        .getHolderOrThrow(NoiseGeneratorSettings.OVERWORLD),
                state);
        return Terrain.of(state).landforms().near(0, 0, 16384);
    }

    /** Use the proposed Wingwood basin without requiring its pack. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 2000)
    public void sevenLandsLeaveRoomForWingwood(GameTestHelper helper) {
        var registry = helper.getLevel().registryAccess().registryOrThrow(Registries.BIOME);
        List<Holder<Biome>> lands = new ArrayList<>();
        for (String id :
                List.of(
                        "rustwood",
                        "sleepers_heath",
                        "thawline",
                        "blackwater_fen",
                        "straight_orchard",
                        "greybeard_wood",
                        "barrel_plain")) {
            lands.add(
                    registry.getHolder(ResourceLocation.parse("slop_biomes:" + id)).orElseThrow());
        }
        var wing =
                biome(
                        ResourceLocation.parse("slop_biomes:wingwood"),
                        Level.OVERWORLD,
                        "\"#minecraft:is_forest\":true,\"minecraft:plains\":true,\"#minecraft:is_taiga\":true",
                        "\"size\":\"large\",\"every\":5200,\"from_middle\":{\"min\":1500}",
                        new Shape(
                                List.of(
                                        new Shape.Point(0, -28),
                                        new Shape.Point(55, -28),
                                        new Shape.Point(127, 0)),
                                7,
                                1));
        var together = new ArrayList<>(lands);
        together.add(wing);
        // Each square searches for a basin. Use the wider survey for release measurements.
        int side = Boolean.getBoolean("slop.biomes.wideSurvey") ? 384 : 192;
        for (long seed : List.of(1L, 382L, 418L)) {
            World world = new World(helper, Level.OVERWORLD, seed);
            Layer ordinaryLayer = world.layer(lands);
            Survey ordinary = Survey.of(ordinaryLayer, 0, 0, side, 256);
            Layer mixedLayer = world.layer(together);
            Layer aloneLayer = world.layer(List.of(wing));
            var sites = basins(world, aloneLayer);
            helper.assertTrue(
                    !sites.isEmpty() && sites.equals(basins(world, mixedLayer)),
                    "Wingwood basins changed on " + seed);
            Survey mixed = Survey.of(mixedLayer, 0, 0, side, 256);
            Survey alone = Survey.of(aloneLayer, 0, 0, side, 256);
            int dry = 0, original = 0, retained = 0;
            Map<Holder<Biome>, Integer> counts = new HashMap<>();
            Map<Holder<Biome>, Integer> withWing = new HashMap<>();
            Map<Holder<Biome>, Integer> overlap = new HashMap<>();
            Map<Holder<Biome>, Integer> kept = new HashMap<>();
            for (int i = 0; i < ordinary.now().length; i++) {
                var source = ordinary.usual()[i];
                if (!source.is(BiomeTags.IS_OCEAN) && !source.is(BiomeTags.IS_RIVER)) dry++;
                counts.merge(ordinary.now()[i], 1, Integer::sum);
                withWing.merge(mixed.now()[i], 1, Integer::sum);
                if (mixed.now()[i] == wing) overlap.merge(ordinary.now()[i], 1, Integer::sum);
                if (mixed.now()[i] == ordinary.now()[i])
                    kept.merge(ordinary.now()[i], 1, Integer::sum);
                // Border votes can move a few points even when every basin stays put.
                if (alone.now()[i] == wing) {
                    original++;
                    if (mixed.now()[i] == wing) retained++;
                }
            }
            SlopBiomes.LOGGER.info(
                    "Together {} dry {} Wingwood {} alone {} retained {} basins {}",
                    seed,
                    dry,
                    withWing.get(wing),
                    original,
                    retained,
                    sites.size());
            helper.assertTrue(
                    original > 0 && retained >= 0.95 * original, "Wingwood lost land on " + seed);
            for (var land : lands) {
                int before = counts.getOrDefault(land, 0), after = withWing.getOrDefault(land, 0);
                // Rare sites have first pick. Check the ordinary land outside those sites too.
                int taken = overlap.getOrDefault(land, 0);
                int same = kept.getOrDefault(land, 0);
                SlopBiomes.LOGGER.info(
                        "Together {} {} {} with Wingwood {} overlap {} kept {}",
                        seed,
                        name(land),
                        before,
                        after,
                        taken,
                        same);
                helper.assertTrue(
                        before > dry / 100 && after > dry / 100 && same >= 0.9 * (before - taken),
                        "Starved " + name(land) + " on " + seed);
            }
            Survey climate = side == 384 ? ordinary : Survey.of(ordinaryLayer, 0, 0, 384, 256);
            climate.lost()
                    .forEach((source, share) -> {
                        if (source.is(Biomes.TAIGA)
                                || source.is(Biomes.PLAINS)
                                || source.is(Biomes.FOREST)) {
                            double target =
                                    source.is(Biomes.TAIGA)
                                            ? 0.33
                                            : source.is(Biomes.PLAINS) ? 0.307 : 0.227;
                            SlopBiomes.LOGGER.info("Shared {} {} {}", seed, name(source), share);
                            near(helper, name(source), share, target, 0.035);
                        }
                    });
        }
        helper.succeed();
    }

    /** Taiga is shared with Rustwood. Measure the two new lands with all competitors present. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 2000)
    public void coldLands(GameTestHelper helper) {
        Registry<Biome> registry =
                helper.getLevel().registryAccess().registryOrThrow(Registries.BIOME);
        Holder<Biome> thaw =
                registry.getHolder(ResourceLocation.parse("slop_biomes:thawline")).orElseThrow();
        Holder<Biome> fen =
                registry.getHolder(ResourceLocation.parse("slop_biomes:blackwater_fen"))
                        .orElseThrow();
        List<Holder<Biome>> all =
                List.of(
                        thaw,
                        fen,
                        registry.getHolder(ResourceLocation.parse("slop_biomes:rustwood"))
                                .orElseThrow(),
                        registry.getHolder(ResourceLocation.parse("slop_biomes:sleepers_heath"))
                                .orElseThrow());
        int land = 0;
        Map<Holder<Biome>, Integer> counts = new HashMap<>();
        Map<Holder<Biome>, Integer> taiga = new HashMap<>();
        for (long seed : List.of(1L, 382L, 416L)) {
            Layer layer = new World(helper, Level.OVERWORLD, seed).layer(all);
            Survey map = Survey.of(layer, 0, 0, 384, 256);
            for (int i = 0; i < map.now().length; i++) {
                Holder<Biome> before = map.usual()[i];
                Holder<Biome> after = map.now()[i];
                if (!before.is(BiomeTags.IS_OCEAN) && !before.is(BiomeTags.IS_RIVER)) {
                    land++;
                }
                if (before.is(Biomes.TAIGA)) {
                    taiga.merge(after, 1, Integer::sum);
                }
                if (after == thaw || after == fen) {
                    helper.assertTrue(
                            before.is(Biomes.TAIGA)
                                    || before.is(
                                            after == thaw ? Biomes.SNOWY_PLAINS : Biomes.SWAMP),
                            name(after) + " replaced " + name(before));
                }
                if (before != after) {
                    counts.merge(after, 1, Integer::sum);
                }
            }
        }
        for (var biome : all) {
            SlopBiomes.LOGGER.info(
                    "{} on {} of {} land points, {} from taiga",
                    name(biome),
                    counts.get(biome),
                    land,
                    taiga.getOrDefault(biome, 0));
        }
        // The limit per source comes first. The three sources together are only 12% of land.
        double trees = taiga.values().stream().mapToInt(Integer::intValue).sum();
        near(helper, "Thawline in taiga", taiga.getOrDefault(thaw, 0) / trees, 0.03, 0.005);
        near(helper, "Fen in taiga", taiga.getOrDefault(fen, 0) / trees, 0.14, 0.012);
        near(helper, name(thaw), counts.getOrDefault(thaw, 0) / (double) land, 0.017, 0.0015);
        near(helper, name(fen), counts.getOrDefault(fen, 0) / (double) land, 0.0133, 0.0015);
        helper.succeed();
    }

    /** Shares are of the land that a biome may have, in every dimension. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 2000)
    public void sharesAreAsTheFilesAsk(GameTestHelper helper) {
        for (ResourceKey<Level> key : List.of(Level.OVERWORLD, Level.NETHER, Level.END)) {
            String land = key == Level.OVERWORLD ? LAND : key == Level.NETHER ? NETHER : END;
            Map<String, Double> asked = Map.of("a", 0.04, "b", 0.08, "c", 0.12);
            List<Holder<Biome>> ours =
                    List.of(
                            biome("a", key, land, "\"share\": 0.04, \"size\": \"small\""),
                            biome("b", key, land, "\"share\": 0.08"),
                            biome("c", key, land, "\"share\": 0.12, \"size\": \"large\""));
            Map<String, Double> found = new HashMap<>();
            int seeds = 12;
            for (int seed = 0; seed < seeds; seed++) {
                Survey survey = Survey.of(new World(helper, key, seed).layer(ours), 0, 0, 200, 200);
                survey.found()
                        .forEach(one ->
                                found.merge(
                                        name(one.biome()), one.ofItsLand() / seeds, Double::sum));
            }
            asked.forEach((name, share) ->
                    near(
                            helper,
                            key.location() + " " + name,
                            found.get(name),
                            share,
                            0.15 * share));
        }
        helper.succeed();
    }

    /** Fifty biomes want five times the world. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 2000)
    public void howeverManyThereAreMostStaysTheGames(GameTestHelper helper) {
        List<Holder<Biome>> ours = new ArrayList<>(many(50, 0.1));
        ours.add(rare("rare", 3000));
        Map<String, Double> lost = new HashMap<>();
        int seeds = 12;
        double all = 0;
        for (int seed = 0; seed < seeds; seed++) {
            Layer layer = new World(helper, Level.OVERWORLD, seed).layer(ours);
            Survey survey = Survey.of(layer, 0, 0, 200, 200);
            survey.lost()
                    .forEach((biome, part) -> lost.merge(name(biome), part / seeds, Double::sum));
            all += survey.ours() / seeds;
        }
        // Beaches count as land here and always stay, and one rare biome needs less than the part
        // that is kept for them.
        near(helper, "all of ours", all, 0.35, 0.02);
        for (String common : List.of("plains", "forest", "savanna", "dark_forest", "taiga")) {
            double part = lost.get("minecraft:" + common);
            helper.assertTrue(part < 0.4, common + " lost " + part);
        }
        Settings less =
                new Settings(
                        true,
                        1,
                        List.of(),
                        USUAL.limits(),
                        Map.of("minecraft:overworld", new Settings.Limits(0.1, 0)));
        double few = 0;
        for (int seed = 0; seed < seeds; seed++) {
            Layer layer = new World(helper, Level.OVERWORLD, seed).layer(ours, less, 1);
            few += Survey.of(layer, 0, 0, 200, 200).ours() / seeds;
        }
        near(helper, "with a lower limit", few, 0.1, 0.02);
        helper.succeed();
    }

    /** Water, shores and caves stay, unless a file names them. The dragon's island always does. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 2000)
    public void whatNobodyAskedForStays(GameTestHelper helper) {
        Settings everything = new Settings(true, 1, List.of(), new Settings.Limits(1, 0), Map.of());
        Holder<Biome> land = biome("land", Level.OVERWORLD, LAND, "\"share\": 1");
        Survey survey =
                Survey.of(
                        new World(helper, Level.OVERWORLD, 1).layer(List.of(land), everything, 1),
                        0,
                        0,
                        300,
                        64);
        survey.lost()
                .forEach((biome, part) -> {
                    boolean stays =
                            biome.is(BiomeTags.IS_OCEAN)
                                    || biome.is(BiomeTags.IS_RIVER)
                                    || biome.is(BiomeTags.IS_BEACH)
                                    || biome.is(Biomes.STONY_SHORE)
                                    || biome.is(Biomes.MUSHROOM_FIELDS);
                    if (stays) {
                        near(helper, name(biome), part, 0, 0);
                    } else if (part < 0.9) {
                        helper.fail(name(biome) + " stayed: " + part);
                    }
                });

        Holder<Biome> river =
                biome("river", Level.OVERWORLD, "\"#minecraft:is_river\": true", "\"share\": 1");
        Layer rivers = new World(helper, Level.OVERWORLD, 1).layer(List.of(river), everything, 1);
        helper.assertTrue(
                Survey.of(rivers, 0, 0, 300, 64).found().get(0).ofItsLand() > 0.8, "No rivers");

        Holder<Biome> cave =
                biome("cave", Level.OVERWORLD, "\"minecraft:lush_caves\": true", "\"share\": 1");
        World world = new World(helper, Level.OVERWORLD, 1);
        Layer caves = world.layer(List.of(cave), everything, 1);
        int lush = 0;
        for (int x = -400; x < 400; x += 5) {
            for (int z = -400; z < 400; z += 5) {
                for (int y = -16; y < 20; y += 4) {
                    Holder<Biome> usual = caves.usual(x, y, z);
                    Holder<Biome> now = caves.at(x, y, z, usual);
                    boolean isLush = usual.is(Biomes.LUSH_CAVES);
                    lush += isLush ? 1 : 0;
                    helper.assertTrue((now == cave) == isLush, name(usual) + " > " + name(now));
                }
            }
        }
        helper.assertTrue(lush > 50, "Only " + lush + " lush caves");

        Holder<Biome> isles =
                biome("isles", Level.END, END + ", \"minecraft:the_end\": true", "\"share\": 1");
        Layer end = new World(helper, Level.END, 1).layer(List.of(isles), everything, 1);
        for (int x = -300; x < 300; x++) {
            for (int z = -300; z < 300; z++) {
                Holder<Biome> usual = end.usual(x, 16, z);
                boolean ours = end.at(x, 16, z, usual) == isles;
                double away = Math.hypot(x, z) * 4;
                helper.assertTrue(!ours || away >= 1100, "Ours at " + x + " " + z);
                helper.assertTrue(ours || away < 1150, "Not ours at " + x + " " + z);
            }
        }
        helper.succeed();
    }

    /** Whoever asks first, and on however many threads. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 2000)
    public void theOrderOfAskingDoesNotMatter(GameTestHelper helper) {
        List<Holder<Biome>> ours = new ArrayList<>(many(15, 0.02));
        ours.add(rare("rare", 3000));
        World world = new World(helper, Level.OVERWORLD, 5);
        Layer straight = world.layer(ours);
        List<BlockPos> points = new ArrayList<>();
        Map<BlockPos, Holder<Biome>> expected = new HashMap<>();
        for (int x = -1500; x < 1500; x += 13) {
            for (int z = -1500; z < 1500; z += 13) {
                BlockPos point = new BlockPos(x, 80, z);
                points.add(point);
                expected.put(point, ask(straight, point));
            }
        }
        Map<BlockPos, Holder<Biome>> usual =
                points.stream().collect(Collectors.toMap(p -> p, p -> usual(straight, p)));
        Collections.reverse(ours);
        Collections.shuffle(points, new Random(379));
        Layer shuffled = world.layer(ours);
        AtomicInteger others = new AtomicInteger();
        AtomicInteger gamesOthers = new AtomicInteger();
        points.parallelStream()
                .forEach(point -> {
                    if (ask(shuffled, point) != expected.get(point)) {
                        others.incrementAndGet();
                    }
                    if (usual(shuffled, point) != usual.get(point)) {
                        gamesOthers.incrementAndGet();
                    }
                });
        SlopBiomes.LOGGER.info(
                "Of {} points, {} are different when asked in another order, and {} without us",
                points.size(),
                others,
                gamesOthers);
        // Where two of the game's biomes fit equally well, it takes the one it had last.
        helper.assertTrue(others.get() <= points.size() / 2000, others + " points are different");
        helper.succeed();
    }

    /** The rest of the map stays nearly as it is when a biome joins, and rare ones never move. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 2000)
    public void oneMoreBiomeMovesFewOthers(GameTestHelper helper) {
        List<Holder<Biome>> before = new ArrayList<>(many(15, 0.015));
        Holder<Biome> rare = rare("rare", 4000);
        before.add(rare);
        List<Holder<Biome>> after = new ArrayList<>(before);
        after.add(biome("one_more", Level.OVERWORLD, LAND, "\"share\": 0.03"));
        int stayed = 0;
        int had = 0;
        int rareHad = 0;
        int rareMoved = 0;
        for (int seed = 0; seed < 6; seed++) {
            World world = new World(helper, Level.OVERWORLD, seed);
            Survey old = Survey.of(world.layer(before), 0, 0, 250, 100);
            Survey now = Survey.of(world.layer(after), 0, 0, 250, 100);
            for (int i = 0; i < old.now().length; i++) {
                if (old.now()[i] != old.usual()[i]) {
                    had++;
                    stayed += old.now()[i] == now.now()[i] ? 1 : 0;
                }
                rareHad += old.now()[i] == rare ? 1 : 0;
                rareMoved += (old.now()[i] == rare) != (now.now()[i] == rare) ? 1 : 0;
            }
        }
        // Only where a border next to another of ours is smoothed.
        helper.assertTrue(
                rareHad > 100 && rareMoved <= rareHad * 0.01,
                rareMoved + " of " + rareHad + " points of a rare one moved");
        double part = (double) stayed / had;
        SlopBiomes.LOGGER.info("One more biome: {} of the others' land stays", part);
        helper.assertTrue(part > 0.95, "Only this much stayed: " + part);
        helper.succeed();
    }

    /** Pieces of a few blocks: about as many as the game has without us, for its land and ours. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 2000)
    public void bordersLeaveNoScraps(GameTestHelper helper) {
        List<Holder<Biome>> ours = many(15, 0.02);
        for (int seed = 0; seed < 4; seed++) {
            Layer layer = new World(helper, Level.OVERWORLD, seed).layer(ours);
            Survey survey = Survey.of(layer, 3000, 0, 700, 4);
            int usual = scraps(survey.usual(), 700, false);
            int now = scraps(survey.now(), 700, false);
            SlopBiomes.LOGGER.info(
                    "Scraps with seed {}: {}, {} of them ours, without us {}",
                    seed,
                    now,
                    scraps(survey.now(), 700, true),
                    usual);
            helper.assertTrue(now <= usual * 1.15 + 5, now + " scraps, not " + usual);
        }
        helper.succeed();
    }

    private static int scraps(Holder<Biome>[] map, int side, boolean onlyOurs) {
        boolean[] seen = new boolean[map.length];
        int scraps = 0;
        for (int start = 0; start < map.length; start++) {
            if (seen[start]) {
                continue;
            }
            List<Integer> piece = new ArrayList<>(List.of(start));
            seen[start] = true;
            boolean cut = false;
            for (int i = 0; i < piece.size(); i++) {
                int at = piece.get(i);
                int x = at % side;
                int z = at / side;
                cut |= x == 0 || z == 0 || x == side - 1 || z == side - 1;
                for (int next :
                        new int[] {
                            x > 0 ? at - 1 : at,
                            x < side - 1 ? at + 1 : at,
                            z > 0 ? at - side : at,
                            z < side - 1 ? at + side : at
                        }) {
                    if (!seen[next] && map[next] == map[at]) {
                        seen[next] = true;
                        piece.add(next);
                    }
                }
            }
            boolean counts = !onlyOurs || OwnBiome.of(map[start].value()).isPresent();
            scraps += counts && !cut && piece.size() < 8 ? 1 : 0;
        }
        return scraps;
    }

    /** A land should be more than a few trees, also when there are many that want land. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 4000)
    public void landsAreLargeEnough(GameTestHelper helper) {
        List<Holder<Biome>> ours = new ArrayList<>(choosy(50));
        ours.add(rare("rare", 4000));
        Map<String, List<Integer>> pieces = new HashMap<>();
        for (int seed = 0; seed < 2; seed++) {
            addPieces(new World(helper, Level.OVERWORLD, seed).layer(ours), pieces);
        }
        double ordinary = inSmallPieces("ordinary", pieces);
        double rare = inSmallPieces("rare", pieces);
        helper.assertTrue(ordinary < 0.12, "Ordinary land in small pieces: " + ordinary);
        helper.assertTrue(rare < 0.05, "Rare land in small pieces: " + rare);

        Map<String, List<Integer>> isles = new HashMap<>();
        String three = END + ", \"minecraft:small_end_islands\": false";
        addPieces(
                new World(helper, Level.END, 0)
                        .layer(List.of(biome("isles", Level.END, three, "\"share\": 0.15"))),
                isles);
        double inTheEnd = inSmallPieces("ordinary", isles);
        helper.assertTrue(inTheEnd < 0.12, "Land of the End in small pieces: " + inTheEnd);
        helper.succeed();
    }

    /** How much of the land is in pieces less than 100 blocks across. */
    private static double inSmallPieces(String who, Map<String, List<Integer>> pieces) {
        List<Integer> sizes = pieces.get(who);
        double all = sizes.stream().mapToLong(size -> size).sum();
        double small = sizes.stream().filter(size -> across(size) < 100).mapToLong(i -> i).sum();
        SlopBiomes.LOGGER.info(
                "{} pieces of {} land, {} of it in ones under 100 blocks",
                sizes.size(),
                who,
                Survey.percent(small / all));
        return small / all;
    }

    /** The side of a square of the same area, in blocks. */
    private static double across(int points) {
        return 8 * Math.sqrt(points);
    }

    /** Adds the sizes of our lands around the middle, without those that the map's edge cuts. */
    private static void addPieces(Layer layer, Map<String, List<Integer>> pieces) {
        int side = 1000;
        Holder<Biome>[] map = Survey.of(layer, 0, 0, side, 8).now();
        boolean[] seen = new boolean[map.length];
        int[] piece = new int[map.length];
        for (int start = 0; start < map.length; start++) {
            var own = OwnBiome.of(map[start].value());
            if (seen[start] || own.isEmpty()) {
                continue;
            }
            int size = 1;
            piece[0] = start;
            seen[start] = true;
            boolean cut = false;
            for (int i = 0; i < size; i++) {
                int x = piece[i] % side;
                int z = piece[i] / side;
                if (x == 0 || z == 0 || x == side - 1 || z == side - 1) {
                    cut = true;
                    continue;
                }
                for (int around = 0; around < 9; around++) {
                    int next = piece[i] + around % 3 - 1 + (around / 3 - 1) * side;
                    if (!seen[next] && map[next] == map[start]) {
                        seen[next] = true;
                        piece[size++] = next;
                    }
                }
            }
            if (!cut) {
                String who = own.get().id().getPath().equals("rare") ? "rare" : "ordinary";
                pieces.computeIfAbsent(who, name -> new ArrayList<>()).add(size);
            }
        }
    }

    /** Ordinary biomes that each want only some kinds of land, as real ones do. */
    private static List<Holder<Biome>> choosy(int count) {
        List<String> lands =
                List.of(
                        "\"#minecraft:is_forest\": true, \"#minecraft:is_taiga\": true",
                        "\"minecraft:plains\": true, \"#minecraft:is_hill\": true",
                        "\"minecraft:plains\": true, \"#minecraft:is_forest\": true",
                        "\"minecraft:snowy_plains\": true, \"#minecraft:is_taiga\": true",
                        "\"#minecraft:is_savanna\": true, \"minecraft:desert\": true");
        List<Holder<Biome>> all = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            String size = List.of("small", "medium", "large").get(i % 3);
            all.add(
                    biome(
                            "c" + i,
                            Level.OVERWORLD,
                            lands.get(i % lands.size()),
                            "\"share\": 0.06, \"size\": \"" + size + "\""));
        }
        return all;
    }

    /** Highlands, midlands and barrens lie in rings, so a land should take all or none. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void whoeverCutsTheEndsIslandsIsTold(GameTestHelper helper) {
        Registry<Biome> registry =
                helper.getLevel().registryAccess().registryOrThrow(Registries.BIOME);
        Map<String, Boolean> warned =
                Map.of(
                        END,
                        false,
                        "\"minecraft:small_end_islands\": true",
                        false,
                        "\"minecraft:end_highlands\": true",
                        true,
                        END + ", \"minecraft:end_barrens\": false",
                        true);
        warned.forEach((insteadOf, expected) -> {
            Holder<Biome> biome = biome("isles", Level.END, insteadOf, "\"share\": 0.1");
            String note =
                    LayerMaker.cutsIslands(registry, OwnBiome.of(biome.value()).orElseThrow());
            helper.assertTrue((note != null) == expected, insteadOf + ": " + note);
        });
        helper.succeed();
    }

    /** A rare land is a journey away, but it is always there. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 4000)
    public void rareOnesAreNeitherNearNorMissing(GameTestHelper helper) {
        String far = ", \"from_middle\": {\"min\": 1500}";
        List<Holder<Biome>> overworld =
                List.of(
                        biome(
                                "wood",
                                Level.OVERWORLD,
                                "\"#minecraft:is_forest\": true",
                                "\"every\": 5000" + far),
                        biome(
                                "snow",
                                Level.OVERWORLD,
                                "\"minecraft:snowy_plains\": true, \"minecraft:snowy_taiga\": true",
                                "\"every\": 5000" + far),
                        biome("any", Level.OVERWORLD, LAND, "\"every\": 5000" + far));
        List<Holder<Biome>> nether = List.of(biome("ash", Level.NETHER, NETHER, "\"every\": 2500"));
        List<Holder<Biome>> end = List.of(biome("isles", Level.END, END, "\"every\": 5000"));
        int seeds = 10;
        Map<String, List<Integer>> away = new HashMap<>();
        for (int seed = 0; seed < seeds; seed++) {
            for (Layer layer :
                    List.of(
                            new World(helper, Level.OVERWORLD, seed).layer(overworld),
                            new World(helper, Level.NETHER, seed).layer(nether),
                            new World(helper, Level.END, seed).layer(end))) {
                for (Survey.Found found : Survey.of(layer, 0, 0, 250, 100).found()) {
                    away.computeIfAbsent(name(found.biome()), name -> new ArrayList<>())
                            .add(found.nearest());
                }
            }
        }
        away.forEach((name, all) -> {
            SlopBiomes.LOGGER.info("Nearest {}: {}", name, all);
            helper.assertTrue(
                    all.stream().allMatch(blocks -> blocks > 0 && blocks < 7500),
                    name + " is missing: " + all);
        });
        for (String name : List.of("wood", "any")) {
            helper.assertTrue(
                    away.get("t:" + name).stream().allMatch(blocks -> blocks > 1000),
                    name + " is too near: " + away.get("t:" + name));
        }
        helper.succeed();
    }

    /** Fifty ordinary ones take nothing from a rare one, and too many rare ones stay few. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 2000)
    public void rareOnesHaveAPartOfTheirOwn(GameTestHelper helper) {
        Holder<Biome> rare = rare("rare", 4000);
        List<Holder<Biome>> crowd = new ArrayList<>(many(50, 0.1));
        crowd.add(rare);
        List<Holder<Biome>> rares =
                IntStream.range(0, 20).mapToObj(i -> rare("rare" + i, 3000)).toList();
        double all = 0;
        int seeds = 8;
        for (int seed = 0; seed < seeds; seed++) {
            World world = new World(helper, Level.OVERWORLD, seed);
            Survey alone = Survey.of(world.layer(List.of(rare)), 0, 0, 150, 150);
            Survey crowded = Survey.of(world.layer(crowd), 0, 0, 150, 150);
            near(
                    helper,
                    "the rare one among many",
                    crowded.found().stream()
                            .filter(found -> found.biome() == rare)
                            .findFirst()
                            .orElseThrow()
                            .ofAll(),
                    alone.found().get(0).ofAll(),
                    0.001);
            all += Survey.of(world.layer(rares), 0, 0, 150, 150).ours() / seeds;
        }
        helper.assertTrue(all > 0.02 && all < 0.065, "Twenty rare ones have " + all);
        helper.succeed();
    }

    /** The game's own maps don't change with height there, so a land has one floor and ceiling. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void inTheNetherLandGoesFromFloorToCeiling(GameTestHelper helper) {
        Layer layer =
                new World(helper, Level.NETHER, 3)
                        .layer(List.of(biome("ash", Level.NETHER, NETHER, "\"share\": 0.3")));
        for (int x = -300; x < 300; x += 3) {
            for (int z = -300; z < 300; z += 3) {
                Holder<Biome> floor = ask(layer, new BlockPos(x, 0, z));
                for (int y = 1; y < 32; y++) {
                    helper.assertTrue(
                            ask(layer, new BlockPos(x, y, z)) == floor,
                            "Two lands in one column at " + x + " " + y + " " + z);
                }
            }
        }
        helper.succeed();
    }

    /**
     * As `/locate biome`, structures and new chunks ask, by way of the game's own source. Other
     * mods change that too, Fabric API for one in the End, and may not keep it from asking us.
     */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 2000)
    public void theGameKnowsAndFindsThem(GameTestHelper helper) {
        for (ResourceKey<Level> key : List.of(Level.OVERWORLD, Level.NETHER, Level.END)) {
            String land = key == Level.OVERWORLD ? LAND : key == Level.NETHER ? NETHER : END;
            World world = new World(helper, key, 2);
            Holder<Biome> rare = biome("rare", key, land, "\"every\": 4000");
            Layer layer = world.layer(List.of(rare));
            BiomeSource source = world.source();
            Climate.Sampler climate = world.state().sampler();
            ((Layer.Carrier) (Object) climate).slopBiomes$layer(layer);
            ((Layers.Possible) source).slopBiomes$add(layer.biomes());
            helper.assertTrue(source.possibleBiomes().contains(rare), key + ": not possible");
            var found =
                    source.findClosestBiome3d(
                            BlockPos.ZERO,
                            6400,
                            32,
                            64,
                            biome -> biome == rare,
                            climate,
                            helper.getLevel());
            helper.assertTrue(found != null, key + ": not found");
            int differ = 0;
            for (int x = -1000; x < 1000; x += 7) {
                for (int z = -1000; z < 1000; z += 7) {
                    Holder<Biome> asked = source.getNoiseBiome(x, 16, z, climate);
                    differ += asked == ask(layer, new BlockPos(x, 16, z)) ? 0 : 1;
                }
            }
            // The game's own ties, as above.
            helper.assertTrue(differ <= 40, key + ": the game has other land at " + differ);
        }
        helper.succeed();
    }

    /** Where a tree of the game's biomes grows follows from its number, so all must stay. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void theGamesGrowthKeepsItsNumbers(GameTestHelper helper) {
        Registry<Biome> registry =
                helper.getLevel().registryAccess().registryOrThrow(Registries.BIOME);
        List<Holder<Biome>> games =
                List.copyOf(new World(helper, Level.OVERWORLD, 0).source().possibleBiomes());
        List<Holder<Biome>> mixed = new ArrayList<>();
        SlopBiomes.placeable(helper.getLevel().registryAccess())
                .forEach(own -> mixed.add(registry.getHolder(own.id()).orElseThrow()));
        int ours = mixed.size();
        mixed.addAll(games);
        List<FeatureSorter.StepFeatureData> usual = grown(games);
        List<FeatureSorter.StepFeatureData> now = grown(mixed);
        int added = 0;
        for (int step = 0; step < now.size(); step++) {
            var before = step < usual.size() ? usual.get(step).features() : List.of();
            var after = now.get(step).features();
            helper.assertTrue(
                    after.subList(0, before.size()).equals(before), "Other numbers in " + step);
            added += after.size() - before.size();
            for (Holder<Biome> biome : mixed) {
                var steps = biome.value().getGenerationSettings().features();
                if (step < steps.size()) {
                    int now1 = step;
                    steps.get(step)
                            .forEach(feature ->
                                    helper.assertTrue(
                                            after.get(
                                                            now.get(now1)
                                                                    .indexMapping()
                                                                    .applyAsInt(feature.value()))
                                                    == feature.value(),
                                            "No number for " + feature));
                }
            }
        }
        helper.assertTrue(ours > 2 && added > 0, "Nothing was added, so this shows nothing");
        helper.succeed();
    }

    private static List<FeatureSorter.StepFeatureData> grown(List<Holder<Biome>> biomes) {
        return FeatureSorter.buildFeaturesPerStep(
                biomes, biome -> biome.value().getGenerationSettings().features(), true);
    }

    /** Four times the size for "Large Biomes", and the same shares. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 2000)
    public void largeBiomesHaveLargeLands(GameTestHelper helper) {
        List<Holder<Biome>> ours = List.of(biome("a", Level.NETHER, NETHER, "\"share\": 0.2"));
        World world = new World(helper, Level.NETHER, 4);
        int[] borders = new int[2];
        double[] shares = new double[2];
        for (int large = 0; large < 2; large++) {
            Survey survey = Survey.of(world.layer(ours, USUAL, large == 0 ? 1 : 4), 0, 0, 1000, 16);
            shares[large] = survey.found().get(0).ofAll();
            for (int i = 1; i < survey.now().length; i++) {
                boolean here = survey.now()[i] == ours.get(0);
                boolean before = survey.now()[i - 1] == ours.get(0);
                // Only our own borders, as the game's land has its usual size here.
                borders[large] +=
                        here != before && survey.usual()[i] == survey.usual()[i - 1] ? 1 : 0;
            }
        }
        double fewer = (double) borders[0] / borders[1];
        helper.assertTrue(fewer > 2.7 && fewer < 6, "Borders are so many times fewer: " + fewer);
        near(helper, "share", shares[1], 0.2, 0.09);
        helper.succeed();
    }

    private static Holder<Biome> usual(Layer layer, BlockPos quarter) {
        return layer.usual(quarter.getX(), quarter.getY(), quarter.getZ());
    }

    private static Holder<Biome> ask(Layer layer, BlockPos quarter) {
        int x = quarter.getX();
        int y = quarter.getY();
        int z = quarter.getZ();
        return layer.at(x, y, z, layer.usual(x, y, z));
    }

    /** So many ordinary biomes, of all sizes. */
    private static List<Holder<Biome>> many(int count, double share) {
        List<Holder<Biome>> all = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            String size = List.of("small", "medium", "large").get(i % 3);
            all.add(
                    biome(
                            "b" + i,
                            Level.OVERWORLD,
                            LAND,
                            "\"share\": " + share + ", \"size\": \"" + size + "\""));
        }
        return all;
    }

    private static Holder<Biome> rare(String name, int every) {
        return biome(name, Level.OVERWORLD, LAND, "\"every\": " + every);
    }

    /** A biome that is nothing but its location, and only known to these tests. */
    private static Holder<Biome> biome(
            String name, ResourceKey<Level> dimension, String insteadOf, String more) {
        return biome(
                ResourceLocation.fromNamespaceAndPath("t", name),
                dimension,
                insteadOf,
                more,
                Shape.NONE);
    }

    private static Holder<Biome> biome(
            ResourceLocation id,
            ResourceKey<Level> dimension,
            String insteadOf,
            String more,
            Shape shape) {
        JsonObject location =
                JsonParser.parseString(
                                "{\""
                                        + dimension.location()
                                        + "\": {\"instead_of\": {"
                                        + insteadOf
                                        + "}, "
                                        + more
                                        + "}}")
                        .getAsJsonObject();
        Biome biome =
                new Biome.BiomeBuilder()
                        .temperature(1)
                        .downfall(0)
                        .specialEffects(
                                new BiomeSpecialEffects.Builder()
                                        .fogColor(0)
                                        .waterColor(0)
                                        .waterFogColor(0)
                                        .skyColor(0)
                                        .build())
                        .mobSpawnSettings(MobSpawnSettings.EMPTY)
                        .generationSettings(BiomeGenerationSettings.EMPTY)
                        .build();
        new OwnBiome(
                        id,
                        true,
                        null,
                        shape,
                        Places.NONE,
                        PartKind.LOCATION.read(location),
                        Atmosphere.NONE,
                        List.of())
                .attach(biome);
        return Holder.direct(biome);
    }

    private static String name(Holder<Biome> biome) {
        return OwnBiome.of(biome.value())
                .map(own -> own.id().toString().replaceAll("^t:(?=[abc]$)", ""))
                .orElseGet(() -> biome.unwrapKey().orElseThrow().location().toString());
    }

    private static void near(
            GameTestHelper helper, String what, double is, double should, double tolerance) {
        helper.assertTrue(Math.abs(is - should) <= tolerance, what + ": " + is + ", not " + should);
    }
}
