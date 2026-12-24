package io.github.virtuouz.slop.mobaffixes.client;

import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;

/** A large boss's footfall, on the frame of its walk that sets a foot down. */
public final class Footsteps {
    private static final double SHAKE_DISTANCE = 12;
    private static final int SHAKE_TICKS = 6;

    /** The scale that gives a step of full strength. */
    private static final float FULL_SCALE = 3.5F;

    private static float strength;
    private static long until;

    private Footsteps() {}

    public static void step(Entity entity) {
        if (!(entity.level() instanceof net.minecraft.client.multiplayer.ClientLevel level)
                || !entity.onGround()) {
            return;
        }
        float scale = entity instanceof LivingEntity living ? living.getScale() : 1;
        float weight = Math.min(scale / FULL_SCALE, 1);
        level.playLocalSound(
                entity.getX(),
                entity.getY(),
                entity.getZ(),
                SoundEvents.RAVAGER_STEP,
                SoundSource.HOSTILE,
                0.4F + weight,
                0.8F - weight * 0.3F,
                false);
        dust(level, entity);
        var player = Minecraft.getInstance().player;
        if (player == null || !ClientSettings.get().cameraShake()) {
            return;
        }
        double near = 1 - player.distanceTo(entity) / SHAKE_DISTANCE;
        if (near > 0 && player.onGround()) {
            strength = (float) (weight * near);
            until = level.getGameTime() + SHAKE_TICKS;
        }
    }

    private static void dust(net.minecraft.client.multiplayer.ClientLevel level, Entity entity) {
        BlockState ground = level.getBlockState(entity.getOnPos());
        if (ground.getRenderShape() == RenderShape.INVISIBLE) {
            return;
        }
        BlockParticleOption dust = new BlockParticleOption(ParticleTypes.BLOCK, ground);
        RandomSource random = level.getRandom();
        // Its hitbox here is the vanilla one grown, narrower than the body.
        float scale = entity instanceof LivingEntity living ? living.getScale() : 1;
        double half = scale * 0.6;
        for (int i = 0; i < scale * 8; i++) {
            level.addParticle(
                    dust,
                    entity.getX() + (random.nextDouble() * 2 - 1) * half,
                    entity.getY() + 0.1,
                    entity.getZ() + (random.nextDouble() * 2 - 1) * half,
                    0,
                    0.1,
                    0);
        }
    }

    /** How far the view is pitched by the last step, in degrees. */
    public static float shake(float partialTick) {
        var level = Minecraft.getInstance().level;
        if (level == null) {
            return 0;
        }
        float left = until - level.getGameTime() - partialTick;
        if (left <= 0 || left > SHAKE_TICKS) {
            return 0;
        }
        return strength * left / SHAKE_TICKS * (float) Math.sin(left * 2.6F);
    }
}
