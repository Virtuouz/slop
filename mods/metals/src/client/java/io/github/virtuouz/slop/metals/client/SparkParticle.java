package io.github.virtuouz.slop.metals.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;

/** A bit of hot metal that flies off, bounces and goes dark. */
final class SparkParticle extends TextureSheetParticle {
    private static final int BRIGHT = 0xF0;

    private SparkParticle(
            ClientLevel level, double x, double y, double z, double vx, double vy, double vz) {
        super(level, x, y, z);
        xd = vx;
        yd = vy;
        zd = vz;
        gravity = 0.7F;
        friction = 0.96F;
        lifetime = 7 + random.nextInt(12);
        quadSize = 0.018F + 0.022F * random.nextFloat();
        cool();
    }

    @Override
    public void tick() {
        double before = yd;
        super.tick();
        if (onGround && before < -0.05) {
            onGround = false;
            yd = -0.45 * before;
        }
        cool();
    }

    // From white through orange to a dark red.
    private void cool() {
        float left = 1 - (float) age / lifetime;
        rCol = Math.min(1, 0.35F + 1.1F * left);
        gCol = Math.clamp(1.25F * left - 0.12F, 0, 1);
        bCol = Math.clamp(1.8F * left - 1.05F, 0, 1);
    }

    @Override
    protected int getLightColor(float partial) {
        return super.getLightColor(partial) & 0xFF0000 | BRIGHT;
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_OPAQUE;
    }

    record Provider(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(
                SimpleParticleType type,
                ClientLevel level,
                double x,
                double y,
                double z,
                double vx,
                double vy,
                double vz) {
            SparkParticle spark = new SparkParticle(level, x, y, z, vx, vy, vz);
            spark.pickSprite(sprites);
            return spark;
        }
    }
}
