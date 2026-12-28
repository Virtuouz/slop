package io.github.virtuouz.slop.bosses.client.aveline;

import io.github.virtuouz.slop.bosses.aveline.AvelineParticles;
import net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.util.Mth;

/**
 * Draws {@link AvelineParticles}. Both are never still: sparks flicker out, ash turns as it falls.
 */
public final class AvelineMotes {
    private AvelineMotes() {}

    public static void register() {
        ParticleFactoryRegistry registry = ParticleFactoryRegistry.getInstance();
        registry.register(
                AvelineParticles.SPARK,
                sprites ->
                        (options, level, x, y, z, vx, vy, vz) ->
                                new Spark(level, x, y, z, vx, vy, vz, sprites));
        registry.register(
                AvelineParticles.ASH,
                sprites ->
                        (options, level, x, y, z, vx, vy, vz) ->
                                new Ash(level, x, y, z, vx, vy, vz, sprites));
    }

    private abstract static class Mote extends TextureSheetParticle {
        final float size;
        float spin;

        Mote(
                ClientLevel level,
                double x,
                double y,
                double z,
                double vx,
                double vy,
                double vz,
                SpriteSet sprites,
                float size) {
            super(level, x, y, z);
            // The game's own start adds a push of its own.
            setParticleSpeed(vx, vy, vz);
            pickSprite(sprites);
            this.size = size * (0.7F + 0.6F * random.nextFloat());
            quadSize = this.size;
            roll = random.nextFloat() * Mth.TWO_PI;
            oRoll = roll;
        }

        @Override
        public void tick() {
            super.tick();
            oRoll = roll;
            roll += spin;
        }

        @Override
        public ParticleRenderType getRenderType() {
            return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
        }
    }

    private static final class Spark extends Mote {
        Spark(
                ClientLevel level,
                double x,
                double y,
                double z,
                double vx,
                double vy,
                double vz,
                SpriteSet sprites) {
            super(level, x, y, z, vx, vy, vz, sprites, 0.15F);
            lifetime = 14 + random.nextInt(14);
            friction = 0.9F;
            gravity = -0.03F;
            spin = (random.nextFloat() - 0.5F) * 0.25F;
        }

        @Override
        public void tick() {
            super.tick();
            // From her light to the dark green of its edge.
            float old = (float) age / lifetime;
            setColor(1 - 0.55F * old, 1 - 0.3F * old, 1 - 0.25F * old);
        }

        @Override
        public float getQuadSize(float delta) {
            float old = Math.min(1, (age + delta) / lifetime);
            return size
                    * (1 - old * old)
                    * (0.8F + 0.2F * Mth.sin((age + delta) * 1.7F + size * 90));
        }

        @Override
        public int getLightColor(float delta) {
            return 0xF000F0;
        }
    }

    private static final class Ash extends Mote {
        Ash(
                ClientLevel level,
                double x,
                double y,
                double z,
                double vx,
                double vy,
                double vz,
                SpriteSet sprites) {
            super(level, x, y, z, vx, vy, vz, sprites, 0.1F);
            lifetime = 28 + random.nextInt(30);
            friction = 0.92F;
            gravity = 0.22F;
            spin = (random.nextFloat() - 0.5F) * 0.3F;
        }

        @Override
        public void tick() {
            super.tick();
            if (onGround) {
                spin = 0;
            } else {
                xd += (random.nextDouble() - 0.5) * 0.008;
                zd += (random.nextDouble() - 0.5) * 0.008;
            }
            alpha = Mth.clamp(3 * (1 - (float) age / lifetime), 0, 1);
        }
    }
}
