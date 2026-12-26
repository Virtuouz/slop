package io.github.virtuouz.slop.bosses.bolt;

import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.follower.Followers;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

/**
 * A warning ring and then one strike, as its {@link BoltSpec} says. It is made with {@link
 * Bolts#call}. It isn't the game's lightning: no fire, no block changes, no charged creepers, and
 * rods don't draw it. It is never saved and goes with whoever called it.
 */
public class Bolt extends Entity {
    /** How long something of it can still be seen after it struck, in ticks. */
    public static final int SHOWN_TICKS = 20;

    // How high above the ground it still hits: someone who jumps is not safe.
    private static final double REACH_UP = 3;

    private static final EntityDataAccessor<String> LOOK =
            SynchedEntityData.defineId(Bolt.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> WARN =
            SynchedEntityData.defineId(Bolt.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> WIDTH =
            SynchedEntityData.defineId(Bolt.class, EntityDataSerializers.FLOAT);

    // The server's.
    @Nullable private LivingEntity owner;
    private double damage;

    @SuppressWarnings("this-escape") // as every entity of the game does
    public Bolt(EntityType<? extends Bolt> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    void set(LivingEntity caller, BoltSpec spec) {
        owner = caller;
        damage = spec.damage();
        entityData.set(LOOK, spec.look());
        entityData.set(WARN, (int) Math.max(1, Math.round(spec.warnSeconds() * 20)));
        entityData.set(WIDTH, (float) spec.width());
    }

    public String look() {
        return entityData.get(LOOK);
    }

    /** The tick of its life in which it strikes. */
    public int warnTicks() {
        return entityData.get(WARN);
    }

    public float width() {
        return entityData.get(WIDTH);
    }

    public boolean struck() {
        return tickCount >= warnTicks();
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) {
            return;
        }
        if (owner == null || owner.isRemoved() || !owner.isAlive()) {
            discard();
        } else if (tickCount == warnTicks()) {
            strike(level);
        } else if (tickCount >= warnTicks() + SHOWN_TICKS) {
            discard();
        }
    }

    private void strike(ServerLevel level) {
        level.playSound(
                null,
                getX(),
                getY(),
                getZ(),
                SoundEvents.LIGHTNING_BOLT_IMPACT,
                SoundSource.HOSTILE,
                1.2F,
                1.3F);
        double reach = width() / 2;
        DamageSource source =
                new DamageSource(
                        level.registryAccess()
                                .registryOrThrow(Registries.DAMAGE_TYPE)
                                .getHolderOrThrow(
                                        ResourceKey.create(
                                                Registries.DAMAGE_TYPE, SlopBosses.id(look()))),
                        this,
                        owner);
        AABB around =
                new AABB(
                        getX() - reach,
                        getY() - 0.5,
                        getZ() - reach,
                        getX() + reach,
                        getY() + REACH_UP,
                        getZ() + reach);
        for (LivingEntity victim :
                level.getEntitiesOfClass(LivingEntity.class, around, LivingEntity::isAlive)) {
            // A circle, not the square of the box.
            double x = Math.max(Math.abs(victim.getX() - getX()) - victim.getBbWidth() / 2, 0);
            double z = Math.max(Math.abs(victim.getZ() - getZ()) - victim.getBbWidth() / 2, 0);
            if (x * x + z * z <= reach * reach && !spares(victim)) {
                victim.hurt(source, (float) damage);
            }
        }
    }

    private boolean spares(LivingEntity entity) {
        return entity == owner || owner instanceof Boss boss && Followers.sameSide(boss, entity);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(LOOK, "");
        builder.define(WARN, 1);
        builder.define(WIDTH, 2F);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 128 * 128;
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
