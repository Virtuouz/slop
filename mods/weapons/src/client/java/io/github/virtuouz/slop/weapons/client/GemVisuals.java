package io.github.virtuouz.slop.weapons.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.virtuouz.slop.weapons.SlopWeapons;
import io.github.virtuouz.slop.weapons.impl.gem.GemItem;
import io.github.virtuouz.slop.weapons.impl.gem.GemParticles;
import net.fabricmc.fabric.api.client.particle.v1.FabricSpriteProvider;
import net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.resources.ResourceLocation;

/** The gem item's looks and the gems' particles. */
final class GemVisuals {
    // The camera inside a figure of this size would see nothing else.
    private static final double TOO_CLOSE = 1.4;

    private GemVisuals() {}

    static void register() {
        ItemProperties.register(
                GemItem.ITEM,
                ResourceLocation.fromNamespaceAndPath(SlopWeapons.MOD_ID, "gem"),
                (stack, level, entity, seed) -> {
                    ClientLevel world =
                            level != null
                                    ? level
                                    : net.minecraft.client.Minecraft.getInstance().level;
                    return world == null
                            ? 0
                            : GemItem.data(world.registryAccess(), stack)
                                    .map(gem -> gem.model() / 100.0F)
                                    .orElse(0.0F);
                });
        // Blood runs down, a payment rises, the shade's wisps drift.
        particle(GemParticles.DEBT_DRIP, 0.09F, 14, 0.6F, false);
        particle(GemParticles.DEBT_PAID, 0.13F, 16, -0.08F, false);
        particle(GemParticles.SHADE_WISP, 0.14F, 20, -0.04F, false);
        particle(GemParticles.SHADE, 1.0F, 12, 0, true);
    }

    private static void particle(
            SimpleParticleType type, float size, int life, float gravity, boolean figure) {
        ParticleFactoryRegistry.getInstance()
                .register(
                        type,
                        (FabricSpriteProvider sprites) ->
                                (options, level, x, y, z, vx, vy, vz) -> {
                                    Mote mote = new Mote(level, x, y, z, size, life, figure);
                                    mote.fall(gravity);
                                    mote.setParticleSpeed(vx, vy, vz);
                                    mote.pickSprite(sprites);
                                    return mote;
                                });
    }

    private static final class Mote extends TextureSheetParticle {
        private final boolean figure;

        private Mote(
                ClientLevel level,
                double x,
                double y,
                double z,
                float size,
                int life,
                boolean figure) {
            super(level, x, y, z);
            this.figure = figure;
            quadSize = size;
            lifetime = figure ? life : life + random.nextInt(6);
            hasPhysics = false;
            xd = 0;
            yd = 0;
            zd = 0;
        }

        private void fall(float strength) {
            gravity = strength;
        }

        @Override
        public void render(VertexConsumer buffer, Camera camera, float delta) {
            double dx = camera.getPosition().x - x;
            double dz = camera.getPosition().z - z;
            if (!figure || dx * dx + dz * dz > TOO_CLOSE * TOO_CLOSE) {
                super.render(buffer, camera, delta);
            }
        }

        @Override
        public int getLightColor(float delta) {
            // Readable at night.
            return figure ? super.getLightColor(delta) : 0xF000F0;
        }

        @Override
        public ParticleRenderType getRenderType() {
            return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
        }
    }
}
