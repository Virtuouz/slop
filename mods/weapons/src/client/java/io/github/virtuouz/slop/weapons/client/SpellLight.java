package io.github.virtuouz.slop.weapons.client;

import io.github.virtuouz.slop.weapons.impl.SpellShapes;
import net.fabricmc.fabric.api.client.particle.v1.FabricSpriteProvider;
import net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;

/** A stroke lasts until the next drawing. A longer trail would blur the runes. */
final class SpellLight extends TextureSheetParticle {
    static void register() {
        light(SpellShapes.PALE, 0.87F, 0.95F, 1);
        light(SpellShapes.VIOLET, 0.67F, 0.34F, 1);
        light(SpellShapes.RED, 1, 0.12F, 0.05F);
        light(SpellShapes.GOLD, 1, 0.66F, 0.18F);
    }

    private static void light(SimpleParticleType type, float red, float green, float blue) {
        ParticleFactoryRegistry.getInstance()
                .register(
                        type,
                        (FabricSpriteProvider sprites) ->
                                (options, level, x, y, z, vx, vy, vz) -> {
                                    SpellLight light = new SpellLight(level, x, y, z);
                                    light.pickSprite(sprites);
                                    light.setColor(red, green, blue);
                                    return light;
                                });
    }

    private SpellLight(ClientLevel level, double x, double y, double z) {
        super(level, x, y, z);
        lifetime = 2;
        quadSize = 0.075F;
        hasPhysics = false;
    }

    @Override
    public int getLightColor(float delta) {
        return 0xF000F0;
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }
}
