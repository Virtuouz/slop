package io.github.virtuouz.slop.vigils.client.fire;

import io.github.virtuouz.slop.vigils.fire.EmberItem;
import net.fabricmc.fabric.api.client.particle.v1.FabricSpriteProvider;
import net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.TextureSheetParticle;

/** A spark of an ember: it flies as it was thrown, swaying, and cools down to ash. */
final class Spark extends TextureSheetParticle {
    // From fresh to cold.
    private static final int[] HEAT = {0xFFD98A, 0xFF9A3C, 0xE0561A, 0x8F2611, 0x4A4442};
    private static final float SIZE = 0.017F;

    private final float sway = random.nextFloat() * 6;

    private Spark(ClientLevel level, double x, double y, double z) {
        super(level, x, y, z);
        lifetime = 14 + random.nextInt(12);
        friction = 0.94F;
        hasPhysics = false;
        quadSize = SIZE * (0.7F + random.nextFloat() * 0.7F);
    }

    static void register() {
        ParticleFactoryRegistry.getInstance()
                .register(
                        EmberItem.SPARK,
                        (FabricSpriteProvider sprites) ->
                                (options, level, x, y, z, vx, vy, vz) -> {
                                    Spark spark = new Spark(level, x, y, z);
                                    spark.setParticleSpeed(vx, vy, vz);
                                    spark.pickSprite(sprites);
                                    spark.cool();
                                    return spark;
                                });
    }

    @Override
    public void tick() {
        super.tick();
        xd += Math.sin(age * 0.6 + sway) * 0.002;
        zd += Math.cos(age * 0.5 + sway) * 0.002;
        yd += 0.001;
        cool();
    }

    private void cool() {
        int color = HEAT[Math.min(HEAT.length - 1, age * HEAT.length / lifetime)];
        setColor((color >> 16 & 255) / 255F, (color >> 8 & 255) / 255F, (color & 255) / 255F);
    }

    @Override
    public float getQuadSize(float partialTick) {
        float done = (age + partialTick) / lifetime;
        return quadSize * (1 - done * done * 0.7F);
    }

    @Override
    public int getLightColor(float partialTick) {
        return 0xF000F0;
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_OPAQUE;
    }
}
