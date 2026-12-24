package io.github.virtuouz.slop.mobaffixes.behavior;

import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.config.BoneShardSettings;
import io.github.virtuouz.slop.mobaffixes.miniboss.BossPoses;
import java.util.EnumSet;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * The bow goal without the bow: he walks up, circles and backs off as before, and where he drew the
 * bow he draws back his arm. What players see of that without this mod is the arms coming up, a
 * shard of bone gathering at the hand and the swing of the throw.
 */
public final class ThrowShardGoal extends Goal {
    // The swing starts this long before the shard leaves, so the arm comes over as it goes.
    private static final int SWING_LEAD = 4;
    // How long the arm stays out after the throw.
    private static final int FOLLOW_THROUGH = 8;

    private final AbstractSkeleton mob;
    private int attackTime = -1;
    private int seeTime;
    private boolean strafingClockwise;
    private boolean strafingBackwards;
    private int strafingTime = -1;
    // Ticks into the wind-up, or -1 while there is none.
    private int drawn = -1;
    private int windUp;
    private int followThrough;
    private int pose;
    private long lastTick;

    public ThrowShardGoal(AbstractSkeleton mob) {
        this.mob = mob;
        setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
    }

    private static BoneShardSettings settings() {
        return SlopMobAffixes.CONFIG.get().tiers().boneShard();
    }

    @Override
    public boolean canUse() {
        return mob.getTarget() != null;
    }

    @Override
    public boolean canContinueToUse() {
        return canUse() || !mob.getNavigation().isDone();
    }

    @Override
    public void stop() {
        rest();
        seeTime = 0;
        attackTime = -1;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        long now = mob.level().getGameTime();
        // An ability or a stagger stops all goals: what was being thrown is gone.
        if (now - lastTick > 1) {
            rest();
        }
        lastTick = now;
        LivingEntity target = mob.getTarget();
        if (target == null) {
            rest();
            return;
        }
        boolean sees = mob.getSensing().hasLineOfSight(target);
        if (sees != seeTime > 0) {
            seeTime = 0;
        }
        seeTime += sees ? 1 : -1;
        move(target);
        if (followThrough > 0 && --followThrough == 0) {
            rest();
        }
        if (drawn >= 0) {
            windUp(target, sees);
        } else if (--attackTime <= 0 && seeTime >= -60) {
            begin();
        }
    }

    /** As the bow goal moves. */
    private void move(LivingEntity target) {
        double distance = mob.distanceToSqr(target.getX(), target.getY(), target.getZ());
        double range = settings().range() * settings().range();
        if (distance <= range && seeTime >= 20) {
            mob.getNavigation().stop();
            strafingTime++;
        } else {
            mob.getNavigation().moveTo(target, 1);
            strafingTime = -1;
        }
        if (strafingTime >= 20) {
            if (mob.getRandom().nextFloat() < 0.3) {
                strafingClockwise = !strafingClockwise;
            }
            if (mob.getRandom().nextFloat() < 0.3) {
                strafingBackwards = !strafingBackwards;
            }
            strafingTime = 0;
        }
        if (strafingTime < 0) {
            mob.getLookControl().setLookAt(target, 30, 30);
            return;
        }
        if (distance > range * 0.75) {
            strafingBackwards = false;
        } else if (distance < range * 0.25) {
            strafingBackwards = true;
        }
        mob.getMoveControl()
                .strafe(strafingBackwards ? -0.5F : 0.5F, strafingClockwise ? 0.5F : -0.5F);
        if (mob.getControlledVehicle() instanceof Mob mount) {
            mount.lookAt(target, 30, 30);
        }
        mob.lookAt(target, 30, 30);
    }

    private void begin() {
        drawn = 0;
        followThrough = 0;
        windUp = Math.max(1, (int) Math.round(settings().windupSeconds() * 20));
        mob.setAggressive(true);
        pose = BossPoses.play(mob, BoneShards.THROW, windUp);
        // A bone snaps off.
        mob.playSound(SoundEvents.BONE_BLOCK_BREAK, 1, 0.7F);
    }

    private void windUp(LivingEntity target, boolean sees) {
        drawn++;
        if (!sees && seeTime < -60) {
            rest();
            return;
        }
        if (drawn == Math.max(1, windUp - SWING_LEAD)) {
            mob.swing(InteractionHand.MAIN_HAND);
        }
        gather();
        if (drawn >= windUp && sees) {
            release(target);
        }
    }

    /** The shard grows at his hand, with a dry creak that rises. */
    private void gather() {
        if (!(mob.level() instanceof ServerLevel level)) {
            return;
        }
        double side = mob.isLeftHanded() ? -0.4 : 0.4;
        Vec3 front = Vec3.directionFromRotation(0, mob.yBodyRot);
        Vec3 hand =
                mob.position()
                        .add(front.scale(0.45 * mob.getScale()))
                        .add(Fx.side(front).scale(side * mob.getScale()))
                        .add(0, mob.getBbHeight() * 0.8, 0);
        double length = 0.25 + 0.45 * Math.min(1, (double) drawn / windUp);
        // Not a constant: nothing made of particles may be made while abilities are listed.
        var bone = new DustParticleOptions(Vec3.fromRGB24(0xE8E0C8).toVector3f(), 0.6F);
        Fx.line(
                level,
                bone,
                hand.add(0, -length / 2, 0),
                hand.add(front.scale(0.15)).add(0, length / 2, 0),
                0.1);
        if (drawn % 4 == 1) {
            ItemStack chips = new ItemStack(Items.BONE);
            Fx.burst(level, new ItemParticleOption(ParticleTypes.ITEM, chips), hand, 2, 0.1, 0.02);
            float pitch = 0.8F + (float) drawn / windUp;
            mob.playSound(SoundEvents.BONE_BLOCK_HIT, 1, pitch);
        }
    }

    private void release(LivingEntity target) {
        drawn = -1;
        followThrough = FOLLOW_THROUGH;
        BoneShard.fling(mob, target, settings().damage(), settings().speed());
        mob.playSound(SoundEvents.TRIDENT_THROW.value(), 0.8F, 1.6F);
        mob.playSound(SoundEvents.SKELETON_HURT, 0.6F, 1.6F);
        double pause =
                mob.level().getDifficulty() == Difficulty.HARD
                        ? settings().hardPauseSeconds()
                        : settings().pauseSeconds();
        attackTime = (int) Math.round(pause * 20);
    }

    /** Lets the arm fall. */
    private void rest() {
        drawn = -1;
        followThrough = 0;
        mob.setAggressive(false);
        BossPoses.stop(mob, pose);
    }
}
