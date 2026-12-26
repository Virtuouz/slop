package io.github.virtuouz.slop.core.api.biome;

import io.github.virtuouz.slop.core.impl.Guard;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biome;
import org.jetbrains.annotations.Nullable;

/** What the biome at a spawn site prefers. Asked on the server thread. */
public final class BiomeLife {
    public interface Provider {
        /** Multiplier on the chance of any tier, including the preference for this mob's family. */
        double eliteFactor(Biome biome, ResourceLocation mob);

        /** A reason to prefer this site among valid ones. Every other site still qualifies. */
        boolean prefers(Biome biome, ResourceLocation boss);
    }

    private static volatile @Nullable Provider provider;

    private BiomeLife() {}

    public static void provide(Provider life) {
        provider = life;
    }

    public static double eliteFactor(ServerLevel level, BlockPos pos, ResourceLocation mob) {
        Provider life = provider;
        if (life == null) {
            return 1;
        }
        double factor =
                Guard.get(life, () -> life.eliteFactor(level.getBiome(pos).value(), mob), 1.0);
        return Double.isFinite(factor) && factor >= 0 ? factor : 1;
    }

    public static boolean prefers(ServerLevel level, BlockPos pos, ResourceLocation boss) {
        Provider life = provider;
        return life != null
                && Guard.get(life, () -> life.prefers(level.getBiome(pos).value(), boss), false);
    }
}
