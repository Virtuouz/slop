package io.github.virtuouz.slop.bosses.morwenna;

import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.follower.Follower;
import io.github.virtuouz.slop.bosses.follower.FollowerBehavior;
import io.github.virtuouz.slop.bosses.follower.Followers;
import io.github.virtuouz.slop.bosses.pillar.PillarSpec;
import io.github.virtuouz.slop.bosses.pillar.Pillars;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** One of Morwenna's three kneeling nuns: she casts her one spell when it is her turn. */
public final class NunBehavior extends FollowerBehavior {
    /** Which of the three, and so what she casts. */
    public enum Spell {
        EMBER,
        CHAIN,
        VEIL
    }

    private static final String GRASP = "grasp";
    // The cast animation, and the moment in it at which the spell leaves her.
    private static final int CAST_TICKS = 24;
    private static final int RELEASE_TICK = 12;
    private static final int TURN_TICKS = 30;
    private static final int SLOW_LEVEL = 3;

    private final Spell spell;
    // Ticks into the cast, or -1.
    private int casting = -1;
    private long threadEnded = Long.MIN_VALUE;
    private VeilThread thread;

    public NunBehavior(Spell spell) {
        this.spell = spell;
    }

    @Override
    public void tick(Follower follower) {
        Boss boss = follower.boss();
        Followers troop = follower.troop();
        if (boss == null || troop == null || !(boss.behavior() instanceof MorwennaBehavior hers)) {
            return;
        }
        NunSettings settings = MorwennaBehavior.nuns(boss);
        long now = follower.level().getGameTime();
        if (thread != null && thread.isRemoved()) {
            thread = null;
            threadEnded = now;
        }
        LivingEntity target = follower.getTarget();
        if (casting >= 0) {
            // Her turn was taken from her: the boss does something great, or she fell meanwhile.
            if (!troop.hasTurn(follower) || target == null) {
                casting = -1;
                return;
            }
            follower.getLookControl().setLookAt(target, 30, 40);
            if (++casting == RELEASE_TICK) {
                release(follower, boss, hers, settings, target);
            }
            if (casting >= CAST_TICKS) {
                casting = -1;
            }
            return;
        }
        if (target == null
                || follower.distanceTo(target) > settings.spellRange()
                || !follower.hasLineOfSight(target)
                || !wants(hers, settings, target, now)) {
            return;
        }
        if (troop.takeTurn(follower, TURN_TICKS)) {
            casting = 0;
            face(follower, target.position());
            follower.play("cast", CAST_TICKS);
            sound(follower, SoundEvents.EVOKER_PREPARE_ATTACK, 0.7F, 1.4F);
        }
    }

    /** Whether there is any use in her spell now: one who waits doesn't hold up the others. */
    private boolean wants(
            MorwennaBehavior hers, NunSettings settings, LivingEntity target, long now) {
        return switch (spell) {
            case EMBER -> true;
            case CHAIN -> hers.canSlow(target, now);
            case VEIL ->
                    thread == null
                            && (threadEnded == Long.MIN_VALUE
                                    || now - threadEnded >= settings.veilRestSeconds() * 20);
        };
    }

    private void release(
            Follower follower,
            Boss boss,
            MorwennaBehavior hers,
            NunSettings settings,
            LivingEntity target) {
        switch (spell) {
            case EMBER -> {
                Vec3 from = muzzle(follower, 0.7, 0.55);
                Vec3 at = target.position().add(0, target.getBbHeight() / 2, 0);
                EmberBall.cast(follower, from, at.subtract(from), settings);
                sound(follower, SoundEvents.BLAZE_SHOOT, 0.8F, 0.8F);
            }
            case CHAIN -> grasp(follower, boss, hers, settings, target);
            case VEIL -> {
                thread = VeilThread.cast(follower, boss, muzzle(follower, 0.95, 0.4), settings);
                hers.veiled(thread);
                sound(follower, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.2F, 0.7F);
            }
        }
    }

    private void grasp(
            Follower follower,
            Boss boss,
            MorwennaBehavior hers,
            NunSettings settings,
            LivingEntity target) {
        PillarSpec circle =
                new PillarSpec(
                        GRASP,
                        settings.chainRadius() * 2,
                        0.01,
                        settings.chainWarnSeconds(),
                        0,
                        0.2,
                        0.2,
                        0,
                        1,
                        0,
                        1);
        var mark = Pillars.call(boss, target.position(), circle);
        if (mark == null) {
            return;
        }
        double radius = settings.chainRadius();
        int slow = (int) Math.round(settings.chainSlowSeconds() * 20);
        long rest = slow + Math.round(settings.chainRestSeconds() * 20);
        mark.onBurn(() -> {
            Vec3 middle = mark.position();
            hers.hands(boss, middle, radius, slow);
            AABB reach = new AABB(middle, middle).inflate(radius, 1, radius).move(0, 1, 0);
            for (ServerPlayer player :
                    follower.level().getEntitiesOfClass(ServerPlayer.class, reach)) {
                long now = follower.level().getGameTime();
                if (player.position().subtract(middle).horizontalDistance() <= radius
                        && !player.isSpectator()
                        && !player.isCreative()
                        && hers.canSlow(player, now)) {
                    player.addEffect(
                            new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, slow, SLOW_LEVEL));
                    hers.slowed(player, now + rest);
                }
            }
        });
    }

    /** About where her hands or her light are: this high, and this far before her. */
    private static Vec3 muzzle(Follower follower, double up, double ahead) {
        double scale = follower.getScale();
        Vec3 front = Vec3.directionFromRotation(0, follower.yBodyRot);
        return follower.position().add(front.scale(ahead * scale)).add(0, up * scale, 0);
    }

    private static void face(Follower follower, Vec3 at) {
        float yaw =
                (float) Math.toDegrees(Math.atan2(follower.getX() - at.x, at.z - follower.getZ()));
        follower.setYRot(yaw);
        follower.setYBodyRot(yaw);
        follower.setYHeadRot(yaw);
    }

    private static void sound(
            Follower follower, net.minecraft.sounds.SoundEvent sound, float volume, float pitch) {
        follower.level()
                .playSound(
                        null,
                        follower.getX(),
                        follower.getY(),
                        follower.getZ(),
                        sound,
                        SoundSource.HOSTILE,
                        volume,
                        pitch);
    }
}
