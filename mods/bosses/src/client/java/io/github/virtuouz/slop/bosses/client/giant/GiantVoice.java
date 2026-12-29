package io.github.virtuouz.slop.bosses.client.giant;

import io.github.virtuouz.slop.bosses.client.Shake;
import io.github.virtuouz.slop.bosses.giant.GiantBody;
import io.github.virtuouz.slop.bosses.giant.GiantMotion;
import io.github.virtuouz.slop.bosses.giant.GiantMove;
import io.github.virtuouz.slop.bosses.giant.GiantMoves;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** What is heard of her, and how the ground answers. Each at its moment of a move. */
final class GiantVoice {
    // How far off the ground still shakes, in blocks.
    private static final double SHAKES = 256;

    private GiantVoice() {}

    static void tick(Minecraft game, ClientGiant giant, GiantMotion before, GiantMotion now) {
        if (before.move() != now.move()) {
            return;
        }
        Vec3 face = giant.middle.add(0, 70, 120);
        // From where the arm is. With both it comes from before her, or from each fist.
        float to = now.side() == 0 ? GiantMoves.STRIP : -GiantMoves.STRIP;
        boolean both = now.move() == GiantMove.SHATTER;
        Vec3 side = giant.middle.add(both ? 0 : to, 30, 10);
        switch (now.move()) {
            case RISE -> {
                if (passes(before, now, 1)) {
                    play(game, SoundEvents.BEACON_ACTIVATE, face, 0.5F);
                    play(game, SoundEvents.WARDEN_HEARTBEAT, face, 0.5F);
                }
                if (passes(before, now, now.begins(1))) {
                    play(game, SoundEvents.AMETHYST_BLOCK_RESONATE, face, 0.5F);
                }
                if (passes(before, now, now.begins(1) + 24)) {
                    play(game, SoundEvents.END_PORTAL_SPAWN, face, 0.6F);
                }
            }
            case RAISE, SLAM, SHATTER -> {
                if (passes(before, now, 1)) {
                    play(game, SoundEvents.BEACON_ACTIVATE, side, 0.6F);
                }
                if (passes(before, now, now.begins(1) * 0.55F)) {
                    play(game, SoundEvents.RESPAWN_ANCHOR_CHARGE, side, 0.5F);
                }
                if (now.move().slams()) {
                    if (both) {
                        charge(game, giant, before, now);
                    }
                    if (passes(before, now, now.begins(2))) {
                        play(game, SoundEvents.TRIDENT_RIPTIDE_3.value(), side, 0.5F);
                    }
                    if (passes(before, now, now.begins(3))) {
                        for (int arm = 0; arm < 2; arm++) {
                            if (now.strikes(arm)) {
                                lands(game, giant, now, arm);
                            }
                        }
                    }
                }
            }
            case SWEEP -> {
                if (passes(before, now, 1)) {
                    play(game, SoundEvents.AMETHYST_BLOCK_RESONATE, side, 0.6F);
                }
                if (passes(before, now, now.begins(2))) {
                    play(game, SoundEvents.TRIDENT_RIPTIDE_2.value(), side, 0.5F);
                }
                if (now.part() == GiantMove.SWEEP.part("sweep")) {
                    furrow(giant, now);
                }
            }
            case WEAK -> {
                if (passes(before, now, 1)) {
                    play(game, SoundEvents.BEACON_DEACTIVATE, face, 0.5F);
                }
                if (passes(before, now, now.begins(1))) {
                    play(game, SoundEvents.GENERIC_EXPLODE.value(), side, 0.6F);
                }
            }
            case DEATH -> {
                if (passes(before, now, 1)) {
                    play(game, SoundEvents.GLASS_BREAK, face, 0.5F);
                    play(game, SoundEvents.AMETHYST_CLUSTER_BREAK, face, 0.5F);
                }
                if (passes(before, now, now.begins(1))) {
                    play(game, SoundEvents.AMETHYST_BLOCK_RESONATE, face, 0.5F);
                }
                if (passes(before, now, now.begins(2) + 10)) {
                    play(game, SoundEvents.BEACON_DEACTIVATE, face, 0.5F);
                    play(game, SoundEvents.AMETHYST_BLOCK_CHIME, face, 0.5F);
                }
            }
            case IDLE -> {}
        }
    }

    private static void lands(Minecraft game, ClientGiant giant, GiantMotion now, int arm) {
        Vec3 at =
                giant.middle.add(
                        arm == 0 ? GiantMoves.FIST_MIDDLE_X : -GiantMoves.FIST_MIDDLE_X,
                        now.floors()[arm],
                        GiantMoves.FIST_MIDDLE_Z);
        play(game, SoundEvents.GENERIC_EXPLODE.value(), at, 0.5F);
        play(game, SoundEvents.LIGHTNING_BOLT_IMPACT, at, 0.5F);
        play(game, SoundEvents.AMETHYST_BLOCK_BREAK, at, 0.5F);
        burst(giant, arm);
        shake(game, at);
    }

    /** While both fists hang, her heart is heard, ever faster, until they fall. */
    private static void charge(
            Minecraft game, ClientGiant giant, GiantMotion before, GiantMotion now) {
        float left = now.begins(2) - now.age();
        if (now.part() != 1) {
            return;
        }
        int every = left > 100 ? 40 : left > 40 ? 20 : 10;
        if (Math.ceil(left / every) < Math.ceil((now.begins(2) - before.age()) / every)) {
            float near = 1 - left / Math.max(1, now.begins(2) - now.begins(1));
            Vec3 heart = giant.middle.add(0, 60, 120);
            play(game, SoundEvents.WARDEN_HEARTBEAT, heart, 0.5F + 0.3F * near);
        }
    }

    private static boolean passes(GiantMotion before, GiantMotion now, float age) {
        return before.age() < age && now.age() >= age;
    }

    private static void play(Minecraft game, SoundEvent sound, Vec3 at, float pitch) {
        // Loud enough for the whole island.
        game.getSoundManager()
                .play(
                        new SimpleSoundInstance(
                                sound,
                                SoundSource.HOSTILE,
                                14,
                                pitch,
                                RandomSource.create(),
                                at.x,
                                at.y,
                                at.z));
    }

    /**
     * By the same clock as all that is seen and heard. Told by the server, it would come later than
     * the blow by all of the player's delay.
     */
    private static void shake(Minecraft game, Vec3 at) {
        if (game.player == null) {
            return;
        }
        double near = 1 - game.player.position().distanceTo(at) / SHAKES;
        if (near > 0) {
            Shake.start((float) near, 34);
        }
    }

    /** Dust and pieces of ground fly up along her fist and her arm. */
    private static void burst(ClientGiant giant, int arm) {
        ClientLevel level = giant.level;
        RandomSource random = level.getRandom();
        double x = arm == 0 ? GiantMoves.STRIP : -GiantMoves.STRIP;
        for (int i = 0; i < 420; i++) {
            double dx = (random.nextDouble() - 0.5) * 30;
            double z = GiantMark.FIST_FROM + random.nextDouble() * 64;
            Vec3 at = ground(giant, x + dx, z);
            if (at == null) {
                continue;
            }
            double out = Math.signum(dx) * (0.1 + random.nextDouble() * 0.5);
            double up = 0.15 + random.nextDouble() * 0.7;
            BlockState state = level.getBlockState(BlockPos.containing(at.add(0, -0.5, 0)));
            if (i % 3 == 0) {
                level.addAlwaysVisibleParticle(
                        ParticleTypes.CAMPFIRE_COSY_SMOKE,
                        true,
                        at.x,
                        at.y + 0.3,
                        at.z,
                        out * 0.4,
                        up * 0.16,
                        0);
            } else if (i % 3 == 1 && !state.isAir()) {
                level.addAlwaysVisibleParticle(
                        new BlockParticleOption(ParticleTypes.BLOCK, state),
                        true,
                        at.x,
                        at.y + 0.5,
                        at.z,
                        out * 14,
                        up * 14,
                        0);
            } else {
                level.addAlwaysVisibleParticle(
                        ParticleTypes.END_ROD, true, at.x, at.y + 0.5, at.z, out, up * 0.6, 0);
            }
        }
    }

    /** The ground tears open behind her fingers. */
    private static void furrow(ClientGiant giant, GiantMotion motion) {
        GiantBody body = new GiantBody(GiantMoves.at(motion, 0));
        RandomSource random = giant.level.getRandom();
        for (int i = 0; i < 26; i++) {
            float across = (random.nextInt(4) - 1.5F) * 6.2F + random.nextFloat() - 0.5F;
            var tip = body.onHand(motion.side(), across, 48, 14);
            Vec3 at = ground(giant, tip.x, tip.z);
            if (at == null || tip.y + giant.middle.y > at.y + 6) {
                continue;
            }
            BlockState state = giant.level.getBlockState(BlockPos.containing(at.add(0, -0.5, 0)));
            if (i % 2 == 0 && !state.isAir()) {
                giant.level.addAlwaysVisibleParticle(
                        new BlockParticleOption(ParticleTypes.BLOCK, state),
                        true,
                        at.x,
                        at.y + 0.4,
                        at.z,
                        (random.nextDouble() - 0.5) * 6,
                        6 + random.nextDouble() * 5,
                        4);
            } else {
                giant.level.addAlwaysVisibleParticle(
                        ParticleTypes.END_ROD,
                        true,
                        at.x,
                        at.y + 0.4,
                        at.z,
                        0,
                        0.1 + random.nextDouble() * 0.2,
                        0.1);
            }
        }
    }

    /** The top of the ground there, or null where there is none. */
    @Nullable
    static Vec3 ground(ClientGiant giant, double x, double z) {
        int bx = Mth.floor(giant.middle.x + x);
        int bz = Mth.floor(giant.middle.z + z);
        if (!giant.level.hasChunk(bx >> 4, bz >> 4)) {
            return null;
        }
        int y = giant.level.getHeight(Heightmap.Types.MOTION_BLOCKING, bx, bz);
        return Math.abs(y - giant.middle.y) > GiantMark.DEEP
                ? null
                : new Vec3(giant.middle.x + x, y, giant.middle.z + z);
    }
}
