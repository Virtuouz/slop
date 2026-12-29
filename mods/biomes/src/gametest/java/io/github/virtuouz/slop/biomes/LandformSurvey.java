package io.github.virtuouz.slop.biomes;

import io.github.virtuouz.slop.biomes.layer.Landforms;
import io.github.virtuouz.slop.biomes.layer.Layer;
import io.github.virtuouz.slop.biomes.layer.LayerMaker;
import io.github.virtuouz.slop.biomes.layer.Site;
import io.github.virtuouz.slop.biomes.layer.Terrain;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.material.FluidState;

/** How far the nearest landform is in many worlds, and whether water runs into some of them. */
final class LandformSurvey {
    private static final int SEEDS = 50;
    private static final int[] WITHIN = {3000, 6000, 12_000};
    private static final int WET = 5;

    static void add(MinecraftServer server, List<String> table) {
        ServerLevel level = server.overworld();
        distances(server, level, table);
        List<Site> sites =
                Terrain.of(level.getChunkSource().randomState()).landforms().near(0, 0, 12_000);
        sites.stream()
                .limit(WET)
                .forEach(site -> {
                    BiomeTimes.forget(level);
                    table.add(water(level, site));
                });
    }

    private static void distances(MinecraftServer server, ServerLevel level, List<String> table) {
        NoiseBasedChunkGenerator generator =
                (NoiseBasedChunkGenerator) level.getChunkSource().getGenerator();
        Layer live = Layer.of(level.getChunkSource().randomState().sampler());
        List<Double> distances = new ArrayList<>();
        int[] scales = new int[3];
        long start = System.nanoTime();
        for (long seed = 1; seed <= SEEDS; seed++) {
            Landforms landforms = landforms(server, generator, live, seed);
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

    private static Landforms landforms(
            MinecraftServer server, NoiseBasedChunkGenerator generator, Layer live, long seed) {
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
                        live.biomes(),
                        new LayerMaker.Dimension(
                                Level.OVERWORLD,
                                generator.getBiomeSource(),
                                states[0].sampler(),
                                seed,
                                1,
                                320),
                        SlopBiomes.settings());
        Terrain.install(layer, generator.generatorSettings(), states[1]);
        return Terrain.of(states[1]).landforms();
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
