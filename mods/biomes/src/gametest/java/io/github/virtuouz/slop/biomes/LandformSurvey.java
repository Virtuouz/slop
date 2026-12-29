package io.github.virtuouz.slop.biomes;

import io.github.virtuouz.slop.biomes.layer.Landforms;
import io.github.virtuouz.slop.biomes.layer.Layer;
import io.github.virtuouz.slop.biomes.layer.LayerMaker;
import io.github.virtuouz.slop.biomes.layer.Site;
import io.github.virtuouz.slop.biomes.layer.Terrain;
import io.github.virtuouz.slop.biomes.review.Survey;
import io.github.virtuouz.slop.biomes.world.OwnBiome;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.TreeMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.material.FluidState;

/** How far landforms are in many worlds, and whether some of them are dry and have ways out. */
final class LandformSurvey {
    private static final int SEEDS = 50;
    private static final int[] WITHIN = {3000, 6000, 12_000};
    private static final int FINISHED = 6;

    static void add(MinecraftServer server, String asked, List<String> table) {
        ServerLevel level = server.overworld();
        Layer live = Layer.of(level.getChunkSource().randomState().sampler());
        List<Site> sites =
                Terrain.of(level.getChunkSource().randomState()).landforms().near(0, 0, 12_000);
        for (Holder<Biome> biome : live.biomes()) {
            OwnBiome own = OwnBiome.of(biome.value()).orElseThrow();
            if (own.shape().isNone()
                    || !asked.equals("all") && !asked.equals(own.id().toString())) {
                continue;
            }
            table.add(own.id().toString());
            distances(server, level, only(live, biome), table);
            sites.stream()
                    .filter(site -> biome.equals(at(level, site)))
                    .limit(FINISHED)
                    .forEach(site -> {
                        for (int i = 0; i < 5; i++) {
                            BiomeTimes.forget(level);
                        }
                        // Before the water runs, which changes the land.
                        String ways = ways(level, site);
                        String line = water(level, site) + ", ways out: " + ways;
                        // Here too, in case a later one runs out of memory.
                        SlopBiomes.LOGGER.info("{}", line);
                        table.add(line);
                    });
        }
    }

    static void wingwood(ServerLevel level, List<String> table) {
        spacing(level, table);
        var plants = new TreeMap<String, Integer>();
        var sites = Terrain.of(level.getChunkSource().randomState()).landforms().near(0, 0, 24_000);
        int count = 0;
        for (Site site : sites) {
            var biome = at(level, site).unwrapKey().orElseThrow().location();
            if (!biome.toString().equals("slop_biomes:wingwood")) {
                continue;
            }
            for (int i = 0; i < 5; i++) BiomeTimes.forget(level);
            String line = ways(level, site);
            table.add(line);
            SlopBiomes.LOGGER.info("{}", line);
            // Count plants on the ground, sides and undersides, including above the player.
            BlockPos center = BlockPos.containing(site.x(), site.level(), site.z());
            for (BlockPos pos :
                    BlockPos.betweenClosed(
                            center.offset(-48, -40, -48), center.offset(47, 40, 47))) {
                var id = BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock());
                if (id.getNamespace().equals("slop_blocks")) {
                    plants.merge(id.getPath(), 1, Integer::sum);
                }
            }
            if (++count == FINISHED) break;
        }
        table.add("Plant blocks in central squares: " + plants);
        if (count != FINISHED
                || !plants.keySet()
                        .containsAll(
                                List.of(
                                        "lidwort",
                                        "stillwing",
                                        "broodreed",
                                        "coiltongue",
                                        "hushpod",
                                        "mothshelf"))) {
            throw new IllegalStateException(table.toString());
        }
    }

    // The seven ordinary locations in #418. On this branch a different share for taiga
    // needs a separate entry with the same id, so it gets the same choice of areas.
    private static Holder<Biome> ordinary(String name, double share, String... sources) {
        String land =
                java.util.Arrays.stream(sources)
                        .map(source -> "\"minecraft:" + source + "\":true")
                        .collect(java.util.stream.Collectors.joining(","));
        return MapGameTest.biome(
                ResourceLocation.fromNamespaceAndPath(SlopBiomes.MOD_ID, name),
                Level.OVERWORLD,
                land,
                "\"share\":" + share);
    }

    private static void spacing(ServerLevel level, List<String> table) {
        var wing =
                level.registryAccess()
                        .registryOrThrow(Registries.BIOME)
                        .getHolder(ResourceLocation.parse("slop_biomes:wingwood"))
                        .orElseThrow();
        var all =
                List.of(
                        wing,
                        ordinary("rustwood", .16, "forest", "taiga"),
                        ordinary("sleepers_heath", .24, "plains", "windswept_hills"),
                        ordinary("thawline", .33, "snowy_plains"),
                        ordinary("thawline", .03, "taiga"),
                        ordinary("blackwater_fen", .33, "swamp"),
                        ordinary("blackwater_fen", .14, "taiga"),
                        ordinary("straight_orchard", .067, "plains", "forest"),
                        ordinary(
                                "greybeard_wood",
                                .33,
                                "dark_forest",
                                "old_growth_pine_taiga",
                                "old_growth_spruce_taiga"),
                        ordinary("barrel_plain", .33, "savanna"));
        var generator = (NoiseBasedChunkGenerator) level.getChunkSource().getGenerator();
        for (long seed : List.of(1L, 382L, 418L)) {
            var mixed = map(level.getServer(), generator, all, seed);
            var sites = mixed.landforms().near(0, 0, 60_000);
            var alone = map(level.getServer(), generator, List.of(wing), seed);
            if (sites.isEmpty() || !sites.equals(alone.landforms().near(0, 0, 60_000))) {
                throw new IllegalStateException("Basin sites changed on " + seed);
            }
            var distances =
                    sites.stream()
                            .filter(site -> Math.hypot(site.x(), site.z()) <= 40_000)
                            .mapToDouble(site ->
                                    sites.stream()
                                            .filter(other -> other != site)
                                            .mapToDouble(other ->
                                                    Math.hypot(
                                                            other.x() - site.x(),
                                                            other.z() - site.z()))
                                            .min()
                                            .orElseThrow())
                            .summaryStatistics();
            if (distances.getMax() > 20_000 || distances.getCount() == 0)
                throw new IllegalStateException("Search farther");
            var survey = Survey.of(mixed.layer(), 0, 0, 384, 256);
            int dry = 0, count = 0;
            for (int i = 0; i < survey.now().length; i++) {
                var source = survey.usual()[i];
                if (!source.is(BiomeTags.IS_OCEAN) && !source.is(BiomeTags.IS_RIVER)) dry++;
                if (survey.now()[i] == wing) count++;
            }
            var nearest =
                    sites.stream()
                            .min(
                                    java.util.Comparator.comparingDouble(
                                            site -> Math.hypot(site.x(), site.z())))
                            .orElseThrow();
            String line =
                    String.format(
                            Locale.ROOT,
                            "Seed %d Wingwood %d/%d dry (%.3f%%), %d matching sites, nearest %s, mean next %.1f over %d",
                            seed,
                            count,
                            dry,
                            100.0 * count / dry,
                            sites.size(),
                            nearest,
                            distances.getAverage(),
                            distances.getCount());
            table.add(line);
            SlopBiomes.LOGGER.info("{}", line);
        }
    }

    private static Holder<Biome> at(ServerLevel level, Site site) {
        return level.getUncachedNoiseBiome(
                QuartPos.fromBlock((int) site.x()),
                QuartPos.fromBlock(level.getMaxBuildHeight() - 1),
                QuartPos.fromBlock((int) site.z()));
    }

    /** Without those of the test packs, which would take places. */
    private static List<Holder<Biome>> only(Layer live, Holder<Biome> biome) {
        return live.biomes().stream()
                .filter(other -> other.equals(biome) || shipped(OwnBiome.of(other.value())))
                .toList();
    }

    private static boolean shipped(Optional<OwnBiome> biome) {
        return biome.orElseThrow().id().getNamespace().equals(SlopBiomes.MOD_ID);
    }

    /**
     * To how many of eight sides one can walk from the middle to the rim, with all that stands
     * there: two blocks of room, up one block at a time and down no more than three.
     */
    private static String ways(ServerLevel level, Site site) {
        double rim = site.shape().radius() * site.scale();
        double floor = site.level() + site.shape().profile().getFirst().height();
        Deque<BlockPos> open = new ArrayDeque<>();
        LongOpenHashSet seen = new LongOpenHashSet();
        BlockPos middle = BlockPos.containing(site.x(), floor, site.z());
        for (BlockPos pos :
                BlockPos.betweenClosed(middle.offset(-12, -4, -12), middle.offset(12, 6, 12))) {
            if (stands(level, pos) && seen.add(pos.asLong())) {
                open.add(pos.immutable());
            }
        }
        int starts = open.size();
        boolean[] ways = new boolean[8];
        int ground = 0, spawn = 0;
        while (!open.isEmpty()) {
            BlockPos pos = open.poll();
            double x = pos.getX() - site.x();
            double z = pos.getZ() - site.z();
            if (Math.hypot(x, z) > rim) {
                // Caves lead out too, but not to the rim.
                if (level.canSeeSky(pos) || pos.getY() > site.level() - 10) {
                    ways[(int) ((Math.atan2(z, x) / Math.PI + 1) * 4) & 7] = true;
                }
                continue;
            }
            // Walkable surfaces inside the rim. Ignore random sky rolls and mob caps.
            ground++;
            if (level.getBrightness(LightLayer.BLOCK, pos) == 0
                    && SpawnPlacements.isSpawnPositionOk(EntityType.ZOMBIE, level, pos)) spawn++;
            for (Direction side : Direction.Plane.HORIZONTAL) {
                for (int up = 1; up >= -3; up--) {
                    BlockPos next = pos.relative(side).above(up);
                    boolean room =
                            up > 0
                                    ? free(level, pos.above(2))
                                    : up == 0 || free(level, pos.relative(side).above());
                    // A drop must be clear all the way down.
                    if (up < 0 && !free(level, next.above())) break;
                    if (room && stands(level, next)) {
                        if (next.getY() > floor - 8 && seen.add(next.asLong())) {
                            open.add(next);
                        }
                        break;
                    }
                }
            }
        }
        int count = 0;
        for (boolean way : ways) {
            count += way ? 1 : 0;
        }
        return count
                + " of 8 from "
                + starts
                + " places in the middle, dark zombie sites "
                + spawn
                + "/"
                + ground;
    }

    private static boolean stands(ServerLevel level, BlockPos pos) {
        return free(level, pos) && free(level, pos.above()) && !free(level, pos.below());
    }

    private static boolean free(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
    }

    private static void distances(
            MinecraftServer server,
            ServerLevel level,
            List<Holder<Biome>> biomes,
            List<String> table) {
        NoiseBasedChunkGenerator generator =
                (NoiseBasedChunkGenerator) level.getChunkSource().getGenerator();
        List<Double> distances = new ArrayList<>();
        int[] scales = new int[3];
        long start = System.nanoTime();
        for (long seed = 1; seed <= SEEDS; seed++) {
            Landforms landforms = map(server, generator, biomes, seed).landforms();
            double nearest = Double.POSITIVE_INFINITY;
            for (int within : WITHIN) {
                List<Site> sites = landforms.near(0, 0, within);
                nearest =
                        sites.stream()
                                .mapToDouble(site -> Math.hypot(site.x(), site.z()))
                                .min()
                                .orElse(nearest);
                if (nearest <= within) {
                    sites.forEach(site -> scales[(int) Math.round((1 - site.scale()) * 8)]++);
                    break;
                }
            }
            distances.add(nearest);
        }
        distances.sort(null);
        table.add(
                String.format(
                        Locale.ROOT,
                        "Nearest from the middle over %d seeds: half within %.0f, 90 %% within"
                                + " %.0f, least %.0f, most %.0f blocks",
                        SEEDS,
                        distances.get(SEEDS / 2),
                        distances.get(SEEDS * 9 / 10),
                        distances.getFirst(),
                        distances.getLast()));
        table.add(
                String.format(
                        Locale.ROOT,
                        "Of those looked at %d full size, %d a bit smaller, %d at 75 %%. %.0f s.",
                        scales[0],
                        scales[1],
                        scales[2],
                        (System.nanoTime() - start) / 1e9));
    }

    private record MapLayer(Layer layer, Landforms landforms) {}

    private static MapLayer map(
            MinecraftServer server,
            NoiseBasedChunkGenerator generator,
            List<Holder<Biome>> biomes,
            long seed) {
        RandomState[] states = new RandomState[2];
        for (int i = 0; i < 2; i++) {
            states[i] =
                    RandomState.create(
                            generator.generatorSettings().value(),
                            server.registryAccess().lookupOrThrow(Registries.NOISE),
                            seed);
        }
        Layer layer =
                LayerMaker.make(
                        server.registryAccess().registryOrThrow(Registries.BIOME),
                        biomes,
                        new LayerMaker.Dimension(
                                Level.OVERWORLD,
                                generator.getBiomeSource(),
                                states[0].sampler(),
                                seed,
                                1,
                                320),
                        SlopBiomes.settings());
        Terrain.install(layer, generator.generatorSettings(), states[1]);
        return new MapLayer(layer, Terrain.of(states[1]).landforms());
    }

    /** Lets all water and lava run at once, as if every block had been changed. */
    private static String water(ServerLevel level, Site site) {
        Landforms landforms = Terrain.of(level.getChunkSource().randomState()).landforms();
        int chunks = (int) (site.reach() + 24) >> 4;
        int chunkX = (int) site.x() >> 4;
        int chunkZ = (int) site.z() >> 4;
        Deque<BlockPos> wet = new ArrayDeque<>();
        int before = 0;
        for (int x = chunkX - chunks; x <= chunkX + chunks; x++) {
            for (int z = chunkZ - chunks; z <= chunkZ + chunks; z++) {
                LevelChunk chunk = level.getChunk(x, z);
                for (BlockPos pos :
                        BlockPos.betweenClosed(x * 16, 0, z * 16, x * 16 + 15, 150, z * 16 + 15)) {
                    if (!chunk.getFluidState(pos).isEmpty()) {
                        wet.add(pos.immutable());
                        before += inside(landforms, pos) ? 1 : 0;
                    }
                }
            }
        }
        int after = before;
        int lava = 0;
        BlockPos first = null;
        for (int steps = 0; !wet.isEmpty() && steps < 2_000_000; steps++) {
            BlockPos pos = wet.poll();
            FluidState fluid = level.getFluidState(pos);
            boolean[] dry = new boolean[6];
            for (Direction side : Direction.values()) {
                dry[side.ordinal()] = level.getFluidState(pos.relative(side)).isEmpty();
            }
            fluid.tick(level, pos);
            for (Direction side : Direction.values()) {
                BlockPos beside = pos.relative(side);
                FluidState now = level.getFluidState(beside);
                if (dry[side.ordinal()] && !now.isEmpty()) {
                    wet.add(beside);
                    if (inside(landforms, beside)) {
                        after++;
                        lava += now.is(net.minecraft.tags.FluidTags.LAVA) ? 1 : 0;
                        first = first == null ? beside : first;
                    }
                }
            }
        }
        return String.format(
                Locale.ROOT,
                "At %.0f %.0f, scale %.3f, ground %.0f: %d wet blocks inside, %d after all ran"
                        + " (%d new lava, first %s)",
                site.x(),
                site.z(),
                site.scale(),
                site.level(),
                before,
                after,
                lava,
                first == null ? "none" : first.toShortString());
    }

    private static boolean inside(Landforms landforms, BlockPos pos) {
        return landforms.dry(pos.getX(), pos.getY(), pos.getZ());
    }

    private LandformSurvey() {}
}
