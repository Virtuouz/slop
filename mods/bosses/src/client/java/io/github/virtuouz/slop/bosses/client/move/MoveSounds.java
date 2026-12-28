package io.github.virtuouz.slop.bosses.client.move;

import io.github.virtuouz.slop.bosses.client.Shake;
import io.github.virtuouz.slop.bosses.entity.Boss;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;

/** What is heard of a boss's moves, at the moment it is seen. */
public final class MoveSounds {
    private static final double SHAKES = 14;

    private MoveSounds() {}

    /** Once a tick, also for a boss that is not in the picture. */
    public static void tick(ClientLevel level) {
        BossMoves.all()
                .forEach(
                        (boss, moves) -> {
                            if (boss.level() == level && !boss.isRemoved()) {
                                moves.look(boss, 1);
                                moves.played().forEach(one -> hear(boss, one));
                            }
                        });
    }

    private static void hear(Boss boss, Played one) {
        double now = Math.min(BossMoves.clock(boss, 1), one.end) - one.start;
        for (MoveScene.Sound sound : one.scene.sounds()) {
            if (sound.at() > one.heard && sound.at() <= now) {
                play(boss, sound.sound());
            }
        }
        one.heard = Math.max(one.heard, now);
    }

    private static void play(Boss boss, String sound) {
        switch (sound) {
            case "swing" -> {
                play(boss, SoundEvents.PLAYER_ATTACK_SWEEP, 1.6F, 0.55F);
                play(boss, SoundEvents.TRIDENT_THROW.value(), 0.9F, 0.7F);
            }
            case "land" -> {
                play(boss, SoundEvents.MACE_SMASH_GROUND_HEAVY, 2.2F, 0.75F);
                play(boss, SoundEvents.ANVIL_LAND, 0.7F, 0.6F);
                shake(boss);
            }
            case "free" -> {
                play(boss, SoundEvents.STONE_BREAK, 1.6F, 0.7F);
                play(boss, SoundEvents.TRIDENT_RIPTIDE_1.value(), 0.6F, 0.8F);
            }
            default -> {}
        }
    }

    private static void play(Boss boss, SoundEvent sound, float volume, float pitch) {
        float other = 0.95F + 0.1F * boss.getRandom().nextFloat();
        boss.level()
                .playLocalSound(
                        boss.getX(),
                        boss.getY() + 1,
                        boss.getZ(),
                        sound,
                        SoundSource.HOSTILE,
                        volume,
                        pitch * other,
                        false);
    }

    private static void shake(Boss boss) {
        var player = Minecraft.getInstance().player;
        if (player != null) {
            float near = 1 - (float) (player.distanceTo(boss) / SHAKES);
            Shake.start(0.6F * Mth.clamp(near, 0, 1), 9);
        }
    }
}
