package io.github.virtuouz.slop.weapons.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.virtuouz.slop.weapons.impl.SpellShapes;
import net.fabricmc.fabric.api.client.particle.v1.FabricSpriteProvider;
import net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;

/** A stroke lasts until the next drawing. A longer trail would blur the runes. */
final class SpellLight extends TextureSheetParticle {
    static void register() {
        SpellVisuals.register();
        light(SpellShapes.PALE, 0.075F, 2, 0.87F, 0.95F, 1);
        light(SpellShapes.VIOLET, 0.024F, 2, 0.67F, 0.34F, 1);
        light(SpellShapes.RED, 0.055F, 2, 1, 0.12F, 0.05F);
        light(SpellShapes.GOLD, 0.055F, 2, 1, 0.66F, 0.18F);
    }

    private static void light(
            SimpleParticleType type, float size, int ticks, float red, float green, float blue) {
        ParticleFactoryRegistry.getInstance()
                .register(
                        type,
                        (FabricSpriteProvider sprites) ->
                                (options, level, x, y, z, vx, vy, vz) -> {
                                    SpellLight light = new SpellLight(level, x, y, z);
                                    light.lifetime = ticks;
                                    light.quadSize = size;
                                    light.pickSprite(sprites);
                                    light.setColor(red, green, blue);
                                    return light;
                                });
    }

    private SpellLight(ClientLevel level, double x, double y, double z) {
        super(level, x, y, z);
        hasPhysics = false;
    }

    @Override
    public void render(VertexConsumer buffer, Camera camera, float partial) {
        // A stroke from the previous tick may still be waiting in the core's effect queue.
        if (!SpellVisuals.released(x, y, z)) {
            super.render(buffer, camera, partial);
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (age == lifetime) {
            alpha = 0.12F;
        }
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
