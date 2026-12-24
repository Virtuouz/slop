package io.github.virtuouz.slop.weapons.impl.gem;

import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** What players see when a gem acts. The player's game draws them. */
public final class GemParticles {
    public static final SimpleParticleType DEBT_DRIP = FabricParticleTypes.simple();
    public static final SimpleParticleType DEBT_PAID = FabricParticleTypes.simple();
    // The figure marks a place to fight around, so reduced particle settings keep it.
    public static final SimpleParticleType SHADE = FabricParticleTypes.simple(true);
    public static final SimpleParticleType SHADE_WISP = FabricParticleTypes.simple();

    private GemParticles() {}

    static void register() {
        register("debt_drip", DEBT_DRIP);
        register("debt_paid", DEBT_PAID);
        register("shade", SHADE);
        register("shade_wisp", SHADE_WISP);
    }

    private static void register(String name, SimpleParticleType type) {
        Registry.register(BuiltInRegistries.PARTICLE_TYPE, GemTypes.id(name), type);
    }

    static void around(ServerPlayer player, SimpleParticleType type, int count) {
        player.serverLevel()
                .sendParticles(
                        type,
                        player.getX(),
                        player.getY() + 1,
                        player.getZ(),
                        count,
                        0.35,
                        0.45,
                        0.35,
                        0);
    }

    static void burst(ServerLevel level, Vec3 at, int count) {
        level.sendParticles(SHADE_WISP, at.x, at.y + 0.9, at.z, count, 0.3, 0.6, 0.3, 0.02);
    }
}
