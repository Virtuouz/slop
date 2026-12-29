package io.github.virtuouz.slop.bosses.aveline;

import io.github.virtuouz.slop.bosses.SlopBosses;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;

/** Her cold light and her ash. The player's game draws them. */
public final class AvelineParticles {
    public static final SimpleParticleType SPARK = FabricParticleTypes.simple();
    public static final SimpleParticleType ASH = FabricParticleTypes.simple();

    private AvelineParticles() {}

    public static void register() {
        register("aveline_spark", SPARK);
        register("aveline_ash", ASH);
    }

    private static void register(String name, SimpleParticleType type) {
        Registry.register(BuiltInRegistries.PARTICLE_TYPE, SlopBosses.id(name), type);
    }
}
