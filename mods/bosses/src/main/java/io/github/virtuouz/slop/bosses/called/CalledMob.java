package io.github.virtuouz.slop.bosses.called;

import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.follower.Followers;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * What the creatures and their portals have in common: they are on their boss's side, whoever
 * strikes them is in its fight, and they leave nothing. They are monsters to the game, so that
 * every weapon and arrow knows them.
 *
 * <p>It is never saved, and goes by itself once its boss is no longer there.
 */
public abstract class CalledMob extends Monster {
    /** Nothing special. */
    public static final int READY = 0;

    /** It appears. Nothing hits it yet. */
    public static final int COMES = 1;

    /** Beaten, or no longer needed, and gone in a moment. */
    public static final int GOES = 2;

    private static final EntityDataAccessor<String> KIND =
            SynchedEntityData.defineId(CalledMob.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> RIM =
            SynchedEntityData.defineId(CalledMob.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> WIDTH =
            SynchedEntityData.defineId(CalledMob.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> HEIGHT =
            SynchedEntityData.defineId(CalledMob.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> STAGE_TICKS =
            SynchedEntityData.defineId(CalledMob.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> STAGE =
            SynchedEntityData.defineId(CalledMob.class, EntityDataSerializers.INT);

    // Null on a player's game, and for one that no boss called.
    @Nullable private Calls calls;
    @Nullable private Call call;
    private int stageAge;

    @SuppressWarnings("this-escape") // as every entity of the game does
    protected CalledMob(EntityType<? extends CalledMob> type, Level level) {
        super(type, level);
        // Or it would count among the monsters that the game spawns.
        setPersistenceRequired();
    }

    static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.STEP_HEIGHT, 1)
                // How far it looks for a way.
                .add(Attributes.FOLLOW_RANGE, 32);
    }

    /**
     * @param kind the id of its file, for its name
     */
    final void belongTo(
            Call call, ResourceLocation kind, int rim, float width, float height, double health) {
        this.call = call;
        calls = call.calls();
        entityData.set(KIND, kind.toString());
        entityData.set(RIM, rim);
        entityData.set(WIDTH, width);
        entityData.set(HEIGHT, height);
        refreshDimensions();
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);
        setHealth(getMaxHealth());
    }

    @Nullable
    final Calls calls() {
        return calls;
    }

    @Nullable
    final Call call() {
        return call;
    }

    /** Null on a player's game. */
    @Nullable
    public final Boss boss() {
        return calls == null ? null : calls.boss();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(KIND, "");
        builder.define(RIM, 0);
        builder.define(WIDTH, 0F);
        builder.define(HEIGHT, 0F);
        builder.define(STAGE_TICKS, 0);
        builder.define(STAGE, READY);
    }

    // What players see

    /** The color of its outline. */
    public final int rim() {
        return entityData.get(RIM);
    }

    /** What it is doing, one of the numbers here and in the classes below. */
    public final int stage() {
        return entityData.get(STAGE);
    }

    /** How far that has come, from 0 to 1. */
    public final float stageShare(float partialTick) {
        return Math.clamp(
                (stageAge + partialTick) / Math.max(1, entityData.get(STAGE_TICKS)), 0, 1);
    }

    /** The same in ticks since it began. */
    public final int stageAge() {
        return stageAge;
    }

    /**
     * @param ticks how long it is expected to last
     */
    protected final void setStage(int stage, int ticks) {
        entityData.set(STAGE_TICKS, ticks);
        entityData.set(STAGE, stage);
        stageAge = 0;
    }

    /** The stage has lasted as long as it was meant to. */
    public final boolean stageOver() {
        return stageAge >= entityData.get(STAGE_TICKS);
    }

    @Override
    protected Component getTypeName() {
        ResourceLocation kind = ResourceLocation.tryParse(entityData.get(KIND));
        return kind == null || kind.getPath().isEmpty()
                ? super.getTypeName()
                : Component.translatableWithFallback(
                        kind.toLanguageKey("creature"), kind.getPath().replace('_', ' '));
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (WIDTH.equals(key) || HEIGHT.equals(key)) {
            refreshDimensions();
        }
        if (STAGE.equals(key) && level().isClientSide) {
            stageAge = 0;
        }
    }

    @Override
    protected EntityDimensions getDefaultDimensions(Pose pose) {
        float width = entityData.get(WIDTH);
        return width <= 0
                ? super.getDefaultDimensions(pose)
                : EntityDimensions.scalable(width, entityData.get(HEIGHT));
    }

    // Each tick, and its end

    @Override
    public void tick() {
        if (!level().isClientSide && (calls == null || calls.boss().isRemoved())) {
            discard();
            return;
        }
        super.tick();
        stageAge++;
        if (!level().isClientSide && stage() == GOES && stageOver()) {
            discard();
        }
    }

    /** Whether it does anything now: it is there, and its boss is in the world and lives. */
    protected final boolean isActing() {
        return calls != null && calls.isActing() && stage() != GOES;
    }

    public final boolean isGoing() {
        return stage() == GOES;
    }

    /** It shows how it goes, and is gone. */
    protected void go(int ticks) {
        if (!isGoing()) {
            setStage(GOES, ticks);
            getNavigation().stop();
            setTarget(null);
        }
    }

    /** It was struck down, by whatever. */
    protected abstract void beaten();

    /**
     * It never dies as the game means it. So nothing that waits for a kill hears of it, ours or
     * another mod's: no drops, no experience, no statistics, no effects of weapons and armor.
     */
    @Override
    public void die(DamageSource source) {
        if (level().isClientSide) {
            return;
        }
        setHealth(1);
        if (!isGoing()) {
            beaten();
        }
    }

    // Damage

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return super.isInvulnerableTo(source);
        }
        Boss boss = boss();
        return super.isInvulnerableTo(source)
                || !isThere()
                || boss != null && Followers.sameSide(boss, source.getEntity())
                || source.is(DamageTypeTags.IS_FALL)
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
        if (boss == null || !(by instanceof ServerPlayer player) || isInvulnerableTo(source)) {
            return super.hurt(source, amount);
        }
        long now = level().getGameTime();
        boss.fight().join(player.getUUID(), now);
        boss.fight().seen(now);
        boolean hurt = super.hurt(source, amount);
        if (hurt) {
            boss.fight().traded(player.getUUID(), now);
        }
        return hurt;
    }

    @Override
    protected boolean shouldDropLoot() {
        return false;
    }

    @Override
    public boolean shouldDropExperience() {
        return false;
    }

    @Override
    public boolean isAlliedTo(Entity other) {
        Boss boss = boss();
        return boss != null && Followers.sameSide(boss, other) || super.isAlliedTo(other);
    }

    // Only while it is wholly there

    /** It has come and doesn't go yet, so that it can be hit. */
    public final boolean isThere() {
        return stage() != COMES && stage() != GOES;
    }

    @Override
    public boolean isPickable() {
        return isThere() && super.isPickable();
    }

    @Override
    public boolean isPushable() {
        return isThere() && super.isPushable();
    }

    @Override
    public boolean isAttackable() {
        return isThere() && super.isAttackable();
    }

    @Override
    public boolean canBeSeenAsEnemy() {
        return isThere() && super.canBeSeenAsEnemy();
    }

    @Override
    public boolean isAffectedByPotions() {
        return isThere() && super.isAffectedByPotions();
    }

    // Staying where it was called

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public void checkDespawn() {
        // Its boss decides, also on peaceful.
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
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
}
