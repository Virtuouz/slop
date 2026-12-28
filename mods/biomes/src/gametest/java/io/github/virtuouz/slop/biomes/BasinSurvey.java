package io.github.virtuouz.slop.biomes;

import io.github.virtuouz.slop.biomes.layer.Layer;
import io.github.virtuouz.slop.biomes.layer.LayerMaker;
import io.github.virtuouz.slop.biomes.layer.Terrain;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;

/** Trial: how large and how high the game's forests are, and whether basins stay dry. */
final class BasinSurvey {
    static void add(MinecraftServer server, List<String> table) {
        ServerLevel level = server.overworld();
        NoiseBasedChunkGenerator generator =
                (NoiseBasedChunkGenerator) level.getChunkSource().getGenerator();
        Predicate<Holder<Biome>> forest = biome -> biome.is(BiomeTags.IS_FOREST);
        Predicate<Holder<Biome>> more =
                biome -> forest.test(biome) || biome.is(Biomes.PLAINS) || biome.is(Biomes.TAIGA);
        int fits = 0;
        int squares = 0;
        Layer live = Layer.of(level.getChunkSource().randomState().sampler());
        for (long seed = 1; seed <= 6; seed++) {
            RandomState state = state(server, generator, seed);
            RandomState own = state(server, generator, seed);
            Layer layer =
                    LayerMaker.make(
                            server.registryAccess().registryOrThrow(Registries.BIOME),
                            live.biomes(),
                            new LayerMaker.Dimension(
                                    Level.OVERWORLD,
                                    generator.getBiomeSource(),
                                    state.sampler(),
                                    seed,
                                    1,
                                    320),
                            SlopBiomes.settings());
            Terrain.install(layer, generator.generatorSettings(), own);
            squares += 16;
            fits += Terrain.of(own).basins.all(7500).size();
            rooms(generator, state, seed, "forest", forest, table);
            rooms(generator, state, seed, "forest, plains, taiga", more, table);
        }
        table.add("Squares of 5000 blocks with a basin near: " + fits + " of " + squares);
        dry(level, table);
    }

    private static RandomState state(
            MinecraftServer server, NoiseBasedChunkGenerator generator, long seed) {
        return RandomState.create(
                generator.generatorSettings().value(),
                server.registryAccess().lookupOrThrow(Registries.NOISE),
                seed);
    }

    private static void rooms(
            NoiseBasedChunkGenerator generator,
            RandomState state,
            long seed,
            String name,
            Predicate<Holder<Biome>> land,
            List<String> table) {
        List<String> found = new ArrayList<>();
        Random random = new Random(seed);
        for (int square = 0; square < 12; square++) {
            int most = 0;
            double ground = 0;
            for (int i = 0; i < 64; i++) {
                int x = (square % 4 - 2) * 5000 + random.nextInt(5000);
                int z = (square / 4 - 1) * 5000 + random.nextInt(5000);
                int room = 240;
                for (int ray = 0; ray < 16 && room > most; ray++) {
                    double angle = ray * Math.PI / 8;
                    for (int r = 0; r < room; r += 16) {
                        int atX = x + (int) (r * Math.cos(angle));
                        int atZ = z + (int) (r * Math.sin(angle));
                        if (!land.test(
                                generator
                                        .getBiomeSource()
                                        .getNoiseBiome(
                                                QuartPos.fromBlock(atX),
                                                80,
                                                QuartPos.fromBlock(atZ),
                                                state.sampler()))) {
                            room = r;
                        }
                    }
                }
                if (room > most) {
                    most = room;
                    ground = ground(state, x, z);
                }
            }
            found.add(most + "@" + Math.round(ground));
        }
        table.add(
                String.format(
                        Locale.ROOT, "Seed %d %s, best room@ground: %s", seed, name, found));
    }

    private static double ground(RandomState state, int x, int z) {
        return 64
                + 128
                        * state.router()
                                .depth()
                                .compute(new DensityFunction.SinglePointContext(x, 64, z));
    }

    /** Water that touches air from the side or stands above the floor, and the biomes of the floor. */
    private static void dry(ServerLevel level, List<String> table) {
        var sites = Terrain.of(level.getChunkSource().randomState()).basins.all(7500);
        for (var site : sites.subList(0, Math.min(3, sites.size()))) {
            int water = 0;
            int lava = 0;
            int hanging = 0;
            int others = 0;
            int columns = 0;
            StringBuilder profile = new StringBuilder();
            int chunkX = (int) site.x() >> 4;
            int chunkZ = (int) site.z() >> 4;
            int half = site.basin().radius() + 40 >> 4;
            for (int cx = chunkX - half; cx <= chunkX + half; cx++) {
                for (int cz = chunkZ - half; cz <= chunkZ + half; cz++) {
                    ChunkAccess chunk = level.getChunk(cx, cz, ChunkStatus.CARVERS, true);
                    for (BlockPos pos :
                            BlockPos.betweenClosed(
                                    cx * 16 + 1,
                                    (int) site.floorY() - 6,
                                    cz * 16 + 1,
                                    cx * 16 + 14,
                                    110,
                                    cz * 16 + 14)) {
                        var fluid = chunk.getBlockState(pos).getFluidState();
                        if (fluid.isEmpty()) {
                            continue;
                        }
                        water += fluid.is(net.minecraft.tags.FluidTags.WATER) ? 1 : 0;
                        lava += fluid.is(net.minecraft.tags.FluidTags.LAVA) ? 1 : 0;
                        for (var side : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                            if (chunk.getBlockState(pos.relative(side)).isAir()) {
                                hanging++;
                                break;
                            }
                        }
                    }
                }
            }
            for (int d = -200; d <= 200; d += 8) {
                int x = (int) site.x() + d;
                int z = (int) site.z();
                ChunkAccess chunk = level.getChunk(x >> 4, z >> 4, ChunkStatus.CARVERS, true);
                int y =
                        chunk.getHeight(
                                net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR_WG,
                                x & 15,
                                z & 15);
                profile.append(y).append(' ');
                columns++;
                Holder<Biome> biome = level.getBiome(new BlockPos(x, y + 1, z));
                if (Math.abs(d) < site.basin().radius() && !biome.is(id -> id.location().getPath().equals("grey_moor"))) {
                    others++;
                }
            }
            table.add(
                    site
                            + " water "
                            + water
                            + " lava "
                            + lava
                            + " open to the side "
                            + hanging
                            + " foreign biome "
                            + others
                            + "/"
                            + columns
                            + "\n  heights every 8 blocks: "
                            + profile);
        }
    }

    private BasinSurvey() {}
}
