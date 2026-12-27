package io.github.virtuouz.slop.bosses.follower;

import io.github.virtuouz.slop.bosses.entity.Animated;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.fight.Fight;
import java.util.Comparator;
import java.util.Set;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * A creature that belongs to a boss. It moves, attacks and is hit on its own, and whatever has to
 * last is kept by its boss: it is never saved itself, and goes when its boss doesn't claim it. It
 * drops nothing and leaves no experience.
 */
public class Follower extends Monster implements Animated {
    private static final EntityDataAccessor<String> LOOK =
            SynchedEntityData.defineId(Follower.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> ANIMATION =
            SynchedEntityData.defineId(Follower.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> SERIAL =
            SynchedEntityData.defineId(Follower.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<String> LOOP =
            SynchedEntityData.defineId(Follower.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Boolean> DOWN =
            SynchedEntityData.defineId(Follower.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> SHIELDED =
            SynchedEntityData.defineId(Follower.class, EntityDataSerializers.BOOLEAN);

    private static final int LOOK_AROUND_TICKS = 10;
    private static final double SLOW = 0.5;

    private final FollowerKind kind;
    private final FollowerBehavior behavior;
    // Both null on a player's game, and until its boss has claimed it.
    @Nullable private Followers troop;
    @Nullable private Slot slot;
    private int animationLeft;

    @SuppressWarnings("this-escape") // as every entity of the game does
    public Follower(EntityType<? extends Follower> type, Level level) {
        super(type, level);
        kind = FollowerKinds.kind(type);
        behavior = kind.behavior().get();
        setPersistenceRequired();
    }

    static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 20)
                .add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.FOLLOW_RANGE, 64);
    }

    void belongTo(Followers troop, Slot slot) {
        this.troop = troop;
        this.slot = slot;
    }

    @Nullable
    Slot slot() {
        return slot;
    }

    public FollowerKind kind() {
        return kind;
    }

    public FollowerBehavior behavior() {
        return behavior;
    }

    /** Its boss's followers, or null on a player's game. */
    @Nullable
    public Followers troop() {
        return troop;
    }

    /** Null on a player's game. */
    @Nullable
    public Boss boss() {
        return troop == null ? null : troop.boss();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(LOOK, "");
        builder.define(ANIMATION, "");
        builder.define(SERIAL, 0);
        builder.define(LOOP, "");
        builder.define(DOWN, false);
        builder.define(SHIELDED, false);
    }

    // What players see

    @Override
    public String look() {
        return entityData.get(LOOK);
    }

    public void setLook(String look) {
        entityData.set(LOOK, look);
    }

    @Override
    public int stage() {
        return 0;
    }

    /** Plays an animation of its model once, which lasts this long. */
    public void play(String animation, int ticks) {
        entityData.set(ANIMATION, animation);
        entityData.set(SERIAL, entityData.get(SERIAL) + 1);
        animationLeft = Math.max(1, ticks);
    }

    @Override
    public String animation() {
        return entityData.get(ANIMATION);
    }

    @Override
    public int animationSerial() {
        return entityData.get(SERIAL);
    }

    /** An animation to repeat instead of idle and walking, or empty for none. */
    public void loop(String animation) {
        entityData.set(LOOP, animation);
    }

    @Override
    public String loop() {
        return entityData.get(LOOP);
    }

    @Override
    public Set<String> hiddenBones() {
        return Set.of();
    }

    @Override
    public boolean isDying() {
        return isDown();
    }

    @Override
    public boolean isFlinching() {
        return hurtTime > 0;
    }

    // States

    /** Defeated: its remains, or what is left to see before it is gone. */
    public boolean isDown() {
        return entityData.get(DOWN);
    }

    /** Arriving with its boss, or rising: nothing hurts it. */
    public boolean isShielded() {
        return entityData.get(SHIELDED);
    }

    void setShielded(boolean shielded) {
        entityData.set(SHIELDED, shielded);
    }

    void setDown(boolean down) {
        entityData.set(DOWN, down);
        if (down) {
            entityData.set(ANIMATION, "");
            entityData.set(LOOP, "");
            animationLeft = 0;
            setTarget(null);
            getNavigation().stop();
        }
    }

    // Each tick

    @Override
    public void tick() {
        // One that no boss claims: its boss was removed or unloaded, or it is a copy.
        if (!level().isClientSide
                && (troop == null
                        || slot == null
                        || slot.entity != this
                        || troop.boss().isRemoved())) {
            discard();
            return;
        }
        super.tick();
        if (!level().isClientSide && animationLeft > 0 && --animationLeft == 0) {
            entityData.set(ANIMATION, "");
        }
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (troop == null || isDown() || isShielded() || !troop.acting()) {
            return;
        }
        Boss boss = troop.boss();
        if (tickCount % LOOK_AROUND_TICKS == 0) {
            setTarget(nearestFighter(boss));
        }
        if (getTarget() != null) {
            getLookControl().setLookAt(getTarget(), 10, 40);
        }
        double across = position().subtract(boss.position()).horizontalDistance();
        if (!kind.fixed() && across > kind.near() * boss.getScale()) {
            if (tickCount % LOOK_AROUND_TICKS == 0) {
                getNavigation().moveTo(boss, troop.staying() ? SLOW : 1);
            }
            return;
        }
        behavior.tick(this);
    }

    @Nullable
    private ServerPlayer nearestFighter(Boss boss) {
        return boss.fight().picks(boss, boss.settings().calmRange(), Fight.Pick.ALL).stream()
                .min(Comparator.comparingDouble(this::distanceToSqr))
                .orElse(null);
    }

    // Damage and defeat

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return super.isInvulnerableTo(source);
        }
        Boss boss = boss();
        return super.isInvulnerableTo(source)
                || isDown()
                || isShielded()
                || boss != null && Followers.sameSide(boss, source.getEntity())
                || source.is(DamageTypes.IN_WALL)
                || source.is(DamageTypes.CRAMMING)
                || source.is(DamageTypes.DROWN);
    }

    /** Whoever hurts it is in the boss's fight. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        Boss boss = boss();
        Entity by = source.getEntity();
        if (by instanceof OwnableEntity pet) {
            by = pet.getOwner();
        }
        if (boss != null && by instanceof ServerPlayer player && !isInvulnerableTo(source)) {
            boss.fight().join(player.getUUID(), level().getGameTime());
            boss.fight().seen(level().getGameTime());
        }
        boolean hurt = super.hurt(source, amount);
        if (hurt && boss != null && by instanceof ServerPlayer player) {
            boss.fight().traded(player.getUUID(), level().getGameTime());
        }
        return hurt;
    }

    /** It never dies as the game means it: its boss keeps it, down or gone. */
    @Override
    public void die(DamageSource source) {
        if (level().isClientSide) {
            return;
        }
        setHealth(1);
        if (troop != null && slot != null) {
            troop.defeated(slot);
        }
    }

    @Override
    protected boolean shouldDropLoot() {
        return false;
    }

    @Override
    public boolean shouldDropExperience() {
        return false;
    }

    // Staying with its boss

    @Override
    public void checkDespawn() {
        // Never: not for distance, and not on peaceful.
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    protected boolean isImmobile() {
        return super.isImmobile() || isDown() || isShielded();
    }

    @Override
    public boolean canUsePortal(boolean allowPassengers) {
        return false;
    }

    @Override
    public boolean startRiding(Entity vehicle, boolean force) {
        return false;
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    @Override
    protected void onBelowWorld() {
        if (troop == null || slot == null) {
            super.onBelowWorld();
        } else {
            troop.putBeside(slot, this);
        }
    }

    @Override
    public boolean isAlliedTo(Entity other) {
        Boss boss = boss();
        return boss != null && Followers.sameSide(boss, other) || super.isAlliedTo(other);
    }

    @Override
    public boolean isPickable() {
        return !isDown() && super.isPickable();
    }

    @Override
    public boolean isPushable() {
        return !isDown() && !kind.fixed() && super.isPushable();
    }

    @Override
    public void push(Entity other) {
        if (!isDown() && !kind.fixed()) {
            super.push(other);
        }
    }

    // Nothing moves a fixed one but its boss's followers: no blow, blast, stream or fall.

    @Override
    public void push(double x, double y, double z) {
        if (!kind.fixed()) {
            super.push(x, y, z);
        }
    }

    @Override
    public void knockback(double strength, double x, double z) {
        if (!kind.fixed()) {
            super.knockback(strength, x, z);
        }
    }

    @Override
    public boolean isPushedByFluid() {
        return !kind.fixed() && super.isPushedByFluid();
    }

    @Override
    public void travel(Vec3 input) {
        if (kind.fixed()) {
            setDeltaMovement(Vec3.ZERO);
        } else {
            super.travel(input);
        }
    }

    @Override
    public boolean isAttackable() {
        return !isDown() && super.isAttackable();
    }

    @Override
    public boolean canBeSeenAsEnemy() {
        return !isDown() && super.canBeSeenAsEnemy();
    }

    @Override
    public boolean isAffectedByPotions() {
        return !isDown() && super.isAffectedByPotions();
    }
}
