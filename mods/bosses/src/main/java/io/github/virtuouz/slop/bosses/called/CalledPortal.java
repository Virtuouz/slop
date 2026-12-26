package io.github.virtuouz.slop.bosses.called;

import io.github.virtuouz.slop.bosses.follower.Followers;
import io.github.virtuouz.slop.bosses.mixin.ProjectileHits;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Where called creatures come from. It stands where it was opened, whatever becomes of the attack
 * that opened it, until it has done its waves or players destroy it. Its health is that of any mob,
 * which the game tells every player.
 */
public final class CalledPortal extends CalledMob {

    private static final int CLOSE_TICKS = 20;
    private static final int BREAK_TICKS = 24;

    private boolean broken;

    @SuppressWarnings("this-escape") // as every entity of the game does
    public CalledPortal(EntityType<? extends CalledPortal> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    void open(int ticks) {
        setStage(COMES, Math.max(1, ticks));
        playSound(SoundEvents.PORTAL_TRIGGER, 1.5F, 0.5F);
    }

    /** Creatures can come out of it. */
    public boolean isOpen() {
        return stage() == READY;
    }

    /** Players destroyed it. */
    boolean isBroken() {
        return broken;
    }

    void close() {
        go(CLOSE_TICKS);
    }

    @Override
    protected void customServerAiStep() {
        // Nothing of a mob's: it only opens.
        if (stage() == COMES && stageOver() && isActing()) {
            setStage(READY, 0);
        }
        if (isThere()) {
            hitByShotsFromWithin();
        }
    }

    /**
     * Nothing keeps players from standing in it, and the game finds what an arrow hits by where the
     * arrow enters a box. One that starts inside would never hit.
     */
    private void hitByShotsFromWithin() {
        // As much wider as the game takes everything for arrows.
        AABB box = getBoundingBox().inflate(0.3);
        // Entities tick in the order in which they came, so a new arrow hasn't moved yet.
        for (AbstractArrow shot :
                level().getEntitiesOfClass(
                                AbstractArrow.class,
                                box,
                                one -> one.tickCount == 0 && box.contains(one.position()))) {
            ProjectileHits hits = (ProjectileHits) shot;
            if (hits.slop_bosses$canHit(this) && !Followers.sameSide(boss(), shot.getOwner())) {
                hits.slop_bosses$hit(new EntityHitResult(this, shot.position()));
            }
        }
    }

    @Override
    protected void beaten() {
        broken = true;
        playSound(SoundEvents.GLASS_BREAK, 2, 0.5F);
        playSound(SoundEvents.WITHER_DEATH, 0.6F, 1.6F);
        go(BREAK_TICKS);
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.AMETHYST_BLOCK_HIT;
    }

    // Nothing moves it

    @Override
    public void travel(Vec3 input) {
        setDeltaMovement(Vec3.ZERO);
    }

    @Override
    public void knockback(double strength, double x, double z) {}

    @Override
    public void push(double x, double y, double z) {}

    @Override
    public void push(Entity other) {}

    @Override
    protected void pushEntities() {}

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }
}
