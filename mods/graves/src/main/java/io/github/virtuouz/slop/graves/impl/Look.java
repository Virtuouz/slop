package io.github.virtuouz.slop.graves.impl;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/** How a grave looks in games without the mod, and how it sounds. The others draw it themselves. */
final class Look {
    private static final int EVERY = 3;

    private Look() {}

    /**
     * @param left the part of its time it still has. The less, the more restless it is
     */
    static void burn(ServerLevel level, Vec3 pos, double left, int tick) {
        if (tick % EVERY != 0) {
            return;
        }
        RandomSource random = level.getRandom();
        double wild = 1 - left;
        double turn = tick * (0.15 + 0.25 * wild);
        double wide = 0.12 + 0.2 * wild * random.nextDouble();
        // Without a count, the numbers after it are the way it flies.
        send(
                level,
                ParticleTypes.SOUL_FIRE_FLAME,
                pos.x + Math.cos(turn) * wide,
                pos.y + 0.25,
                pos.z + Math.sin(turn) * wide,
                0,
                random.nextGaussian() * 0.01 * (1 + 3 * wild),
                0.035 + 0.04 * random.nextDouble(),
                random.nextGaussian() * 0.01 * (1 + 3 * wild),
                1);
        if (random.nextInt(8) == 0) {
            send(level, ParticleTypes.SOUL, pos.x, pos.y + 0.5, pos.z, 0, 0, 0.05, 0, 1);
        }
    }

    static void pop(ServerLevel level, Vec3 pos) {
        send(
                level,
                ParticleTypes.SOUL_FIRE_FLAME,
                pos.x,
                pos.y + 0.5,
                pos.z,
                40,
                0.2,
                0.3,
                0.2,
                0.08);
        send(level, ParticleTypes.SOUL, pos.x, pos.y + 0.5, pos.z, 12, 0.3, 0.3, 0.3, 0.04);
        level.playSound(
                null,
                pos.x,
                pos.y,
                pos.z,
                SoundEvents.SOUL_ESCAPE.value(),
                SoundSource.PLAYERS,
                2,
                0.6F);
    }

    private static void send(
            ServerLevel level,
            ParticleOptions particle,
            double x,
            double y,
            double z,
            int count,
            double dx,
            double dy,
            double dz,
            double speed) {
        for (ServerPlayer player : level.players()) {
            if (!Messages.draws(player)) {
                level.sendParticles(player, particle, false, x, y, z, count, dx, dy, dz, speed);
            }
        }
    }
}
