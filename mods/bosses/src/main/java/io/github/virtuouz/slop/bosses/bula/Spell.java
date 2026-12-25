package io.github.virtuouz.slop.bosses.bula;

import io.github.virtuouz.slop.bosses.Parts;
import io.github.virtuouz.slop.bosses.entity.Boss;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * What players see of one of Bula's attacks: a spiral on the ground, a flying blade, a ring of
 * fire. It hurts nobody by itself, that is the {@link Attack}'s work. It is told once what it looks
 * like, and from then on each player's game draws it by its age, so that a whole ring costs no
 * messages. It is never saved, and goes with its boss.
 */
public final class Spell extends Entity {
    /** What it looks like. The numbers each needs are in its {@link #shape}. */
    public enum Kind {
        /** The ray of the eye. It is where the ray meets the ground. */
        GAZE,
        /** A spiral on the ground that turns faster, and bursts. */
        VORTEX
    }

    private static final EntityDataAccessor<Integer> KIND =
            SynchedEntityData.defineId(Spell.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> AGE =
            SynchedEntityData.defineId(Spell.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> BOSS =
            SynchedEntityData.defineId(Spell.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<CompoundTag> SHAPE =
            SynchedEntityData.defineId(Spell.class, EntityDataSerializers.COMPOUND_TAG);

    // A player's game is told the age again this often, for a server that falls behind.
    private static final int SYNC_TICKS = 20;
    private static final double SEEN_FROM = 160;

    @Nullable private Boss owner;
    private int age;
    private int life;

    /** Whatever drawing it has worked out once, such as the heights of the land. */
    @Nullable public Object drawing;

    @SuppressWarnings("this-escape") // as every entity of the game does
    public Spell(EntityType<? extends Spell> type, Level level) {
        super(type, level);
        noPhysics = true;
        // Most reach far beyond their own place.
        noCulling = true;
        setNoGravity(true);
    }

    void set(Boss boss, Kind kind, CompoundTag shape, int ticks) {
        owner = boss;
        life = ticks;
        entityData.set(KIND, kind.ordinal());
        entityData.set(BOSS, boss.getId());
        entityData.set(SHAPE, shape);
    }

    public Kind kind() {
        return Kind.values()[Math.clamp(entityData.get(KIND), 0, Kind.values().length - 1)];
    }

    public CompoundTag shape() {
        return entityData.get(SHAPE);
    }

    /** Whose it is, or null if a player's game doesn't have him. */
    @Nullable
    public Boss boss() {
        return level().getEntity(entityData.get(BOSS)) instanceof Boss boss ? boss : null;
    }

    /** Ticks since it was made. */
    public int age() {
        return age;
    }

    /** It goes after this long. */
    void endIn(int ticks) {
        life = Math.min(life, age + ticks);
    }

    @Override
    public void tick() {
        Parts.BULA.enter();
        try {
            super.tick();
            age++;
            if (level() instanceof ServerLevel) {
                if (owner == null || owner.isRemoved() || !owner.isAlive() || age >= life) {
                    discard();
                } else if (age % SYNC_TICKS == 0) {
                    entityData.set(AGE, age);
                }
            }
        } finally {
            Parts.BULA.exit();
        }
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        // One tick of difference is the message's own way here.
        if (AGE.equals(key) && level().isClientSide && Math.abs(age - entityData.get(AGE)) > 2) {
            age = entityData.get(AGE);
        }
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(KIND, 0);
        builder.define(AGE, 0);
        builder.define(BOSS, 0);
        builder.define(SHAPE, new CompoundTag());
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < SEEN_FROM * SEEN_FROM;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public boolean canUsePortal(boolean allowPassengers) {
        return false;
    }

    @Override
    public void thunderHit(ServerLevel level, LightningBolt bolt) {}

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}
}
