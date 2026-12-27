package io.github.virtuouz.slop.biomes.life;

import io.github.virtuouz.slop.core.api.biome.BiomeLife;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.biome.Biome;

/** Only load the provider if another mod brought a recent enough core. */
public final class CoreLife {
    private CoreLife() {}

    public static void register() {
        if (FabricLoader.getInstance().isModLoaded("slop_core")
                && CoreLife.class
                                .getClassLoader()
                                .getResource(
                                        "io/github/virtuouz/slop/core/api/biome/BiomeLife.class")
                        != null) {
            Present.register();
        }
    }

    private static final class Present implements BiomeLife.Provider {
        static void register() {
            BiomeLife.provide(new Present());
        }

        @Override
        public double eliteFactor(Biome biome, ResourceLocation mob) {
            SpawnTables tables = SpawnTables.of(biome.getMobSettings());
            return tables == null
                    ? 1
                    : tables.elites() * tables.families().getOrDefault(mob.toString(), 1.0);
        }

        @Override
        public boolean prefers(Biome biome, ResourceLocation boss) {
            SpawnTables tables = SpawnTables.of(biome.getMobSettings());
            return tables != null && tables.boss().filter(boss::equals).isPresent();
        }
    }
}
