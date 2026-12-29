package io.github.virtuouz.slop.bosses.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * A further hitbox of a boss. It is nothing by itself: every hit on it is a hit on its boss, which
 * places it each tick. It is never saved, and goes when its boss does.
 */
public class BossPart extends Entity {
    private static final EntityDataAccessor<Integer> OWNER =
            SynchedEntityData.defineId(BossPart.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> WIDTH =
            SynchedEntityData.defineId(BossPart.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> HEIGHT =
            SynchedEntityData.defineId(BossPart.class, EntityDataSerializers.FLOAT);

    // The server's. A player's game finds it by its number.
    @Nullable private Boss owner;
    private String name = "";

    @SuppressWarnings("this-escape") // as every entity of the game does
    public BossPart(EntityType<? extends BossPart> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    void belongTo(Boss boss, String partName) {
        owner = boss;
        name = partName;
        entityData.set(OWNER, boss.getId());
    }

    /** Its name in the boss's layout. Only the server knows it. */
    public String partName() {
        return name;
    }

    void size(float width, float height) {
        entityData.set(WIDTH, width);
        entityData.set(HEIGHT, height);
    }

    @Nullable
    public Boss boss() {
        if (!level().isClientSide) {
            return owner;
        }
        return level().getEntity(entityData.get(OWNER)) instanceof Boss boss ? boss : null;
    }

    @Override
    public void tick() {
        super.tick();
        if (level() instanceof ServerLevel
                && (owner == null || owner.isRemoved() || !owner.has(this))) {
            discard();
        }
    }

    /**
     * Its boss feels water and lava, not each of its hitboxes. The game would look at every block
     * inside them, twice a tick, which takes half a millisecond for a large one.
     */
    @Override
    protected boolean updateInWaterStateAndDoFluidPushing() {
        return false;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        Boss boss = boss();
        if (boss == null || isRemoved()) {
            return false;
        }
        // A player's game only asks whether it was a hit.
        return level().isClientSide || boss.struck(this, () -> boss.hurt(source, amount));
    }

    /** A player's blow is passed on whole, with enchantments, critical hits and all. */
    @Override
    public boolean skipAttackInteraction(Entity attacker) {
        Boss boss = boss();
        if (boss != null && attacker instanceof Player player && !level().isClientSide) {
            boss.struck(
                    this,
                    () -> {
                        player.attack(boss);
                        return true;
                    });
        }
        return true;
    }

    /** The middle button picks what it picks on the boss itself. */
    @Override
    @Nullable
    public ItemStack getPickResult() {
        Boss boss = boss();
        return boss == null ? null : boss.getPickResult();
    }

    @Override
    public boolean isPickable() {
        return !isRemoved();
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return EntityDimensions.fixed(entityData.get(WIDTH), entityData.get(HEIGHT));
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (WIDTH.equals(key) || HEIGHT.equals(key)) {
            refreshDimensions();
        }
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(OWNER, -1);
        builder.define(WIDTH, 1F);
        builder.define(HEIGHT, 1F);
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
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}
}
