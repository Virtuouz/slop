package io.github.virtuouz.slop.bosses.pillar;

import io.github.virtuouz.slop.bosses.Parts;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.follower.Followers;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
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
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * A warning circle and then a pillar, as its {@link PillarSpec} says. It is made with {@link
 * Pillars#call}, places no blocks and is never saved. It goes with whoever called it.
 */
public class Pillar extends Entity {
    // Said once each in the log.
    private static final Set<String> UNKNOWN_LOOKS = new HashSet<>();
    private static final EntityDataAccessor<String> LOOK =
            SynchedEntityData.defineId(Pillar.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> AGE =
            SynchedEntityData.defineId(Pillar.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> WARN =
            SynchedEntityData.defineId(Pillar.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> RISE =
            SynchedEntityData.defineId(Pillar.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> BURN =
            SynchedEntityData.defineId(Pillar.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> FADE =
            SynchedEntityData.defineId(Pillar.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> WIDTH =
            SynchedEntityData.defineId(Pillar.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> HEIGHT =
            SynchedEntityData.defineId(Pillar.class, EntityDataSerializers.FLOAT);

    // The server's.
    @Nullable private LivingEntity owner;
    @Nullable private PillarSpec spec;
    @Nullable private Runnable onBurn;
    private final Map<UUID, Integer> hitAgain = new HashMap<>();

    @SuppressWarnings("this-escape") // as every entity of the game does
    public Pillar(EntityType<? extends Pillar> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    void set(LivingEntity caller, PillarSpec pillar) {
        owner = caller;
        spec = pillar;
        entityData.set(LOOK, pillar.look());
        entityData.set(WARN, ticks(pillar.warnSeconds()));
        entityData.set(RISE, ticks(pillar.riseSeconds()));
        entityData.set(BURN, ticks(pillar.burnSeconds()));
        entityData.set(FADE, ticks(pillar.fadeSeconds()));
        entityData.set(WIDTH, (float) pillar.width());
        entityData.set(HEIGHT, (float) pillar.height());
        refreshDimensions();
    }

    /** Run once, when it starts to burn. */
    public void onBurn(Runnable then) {
        onBurn = then;
    }

    private static int ticks(double seconds) {
        return (int) Math.round(seconds * 20);
    }

    public String look() {
        return entityData.get(LOOK);
    }

    /** Ticks since it was called. */
    public int age() {
        return entityData.get(AGE);
    }

    public int warnTicks() {
        return entityData.get(WARN);
    }

    public int riseTicks() {
        return entityData.get(RISE);
    }

    public int burnTicks() {
        return entityData.get(BURN);
    }

    public int fadeTicks() {
        return entityData.get(FADE);
    }

    public float width() {
        return entityData.get(WIDTH);
    }

    public float height() {
        return entityData.get(HEIGHT);
    }

    /** Whether it hurts now. */
    public boolean isBurning() {
        int since = age() - warnTicks() - riseTicks();
        return since >= 0 && since < burnTicks();
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) {
            return;
        }
        Parts.PILLARS.enter();
        try {
            tickMeasured(level);
        } finally {
            Parts.PILLARS.exit();
        }
    }

    private void tickMeasured(ServerLevel level) {
        if (owner == null || spec == null || owner.isRemoved() || !owner.isAlive()) {
            discard();
            return;
        }
        int age = age() + 1;
        entityData.set(AGE, age);
        if (age == warnTicks()) {
            level.playSound(
                    null,
                    getX(),
                    getY(),
                    getZ(),
                    SoundEvents.BLAZE_SHOOT,
                    SoundSource.HOSTILE,
                    0.8F,
                    0.5F);
        }
        if (isBurning()) {
            if (onBurn != null) {
                onBurn.run();
                onBurn = null;
            }
            // One that only marks a place hurts nobody.
            if (spec.damage() > 0) {
                burn(level);
            }
        }
        if (age >= warnTicks() + riseTicks() + burnTicks() + fadeTicks()) {
            discard();
        }
    }

    private void burn(ServerLevel level) {
        double reach = width() / 2;
        for (LivingEntity victim :
                level.getEntitiesOfClass(
                        LivingEntity.class, getBoundingBox(), LivingEntity::isAlive)) {
            // A circle, not the square of the box.
            double x = Math.max(Math.abs(victim.getX() - getX()) - victim.getBbWidth() / 2, 0);
            double z = Math.max(Math.abs(victim.getZ() - getZ()) - victim.getBbWidth() / 2, 0);
            if (x * x + z * z > reach * reach
                    || spares(victim)
                    || age() < hitAgain.getOrDefault(victim.getUUID(), 0)) {
                continue;
            }
            float amount = (float) spec.damage();
            if (victim.hasEffect(MobEffects.FIRE_RESISTANCE)) {
                amount *= (float) spec.fireResistantShare();
            }
            if (victim.hurt(source(level), amount)) {
                hitAgain.put(victim.getUUID(), age() + ticks(spec.hitSeconds()));
                victim.igniteForSeconds((float) spec.fireSeconds());
            }
        }
    }

    private boolean spares(LivingEntity entity) {
        return entity == owner || owner instanceof Boss boss && Followers.sameSide(boss, entity);
    }

    // A look without a damage type of its own, a mistyped one, hurts as black flame.
    private DamageSource source(ServerLevel level) {
        Registry<DamageType> types = level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE);
        Holder<DamageType> type =
                types.getHolder(damageType(look()))
                        .<Holder<DamageType>>map(found -> found)
                        .orElseGet(() -> {
                            if (UNKNOWN_LOOKS.add(look())) {
                                SlopBosses.LOGGER.warn(
                                        "No damage type slop_bosses:{}, using black_flame", look());
                            }
                            return types.getHolderOrThrow(damageType("black_flame"));
                        });
        return new DamageSource(type, this, owner);
    }

    private static ResourceKey<DamageType> damageType(String name) {
        return ResourceKey.create(Registries.DAMAGE_TYPE, SlopBosses.id(name));
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return EntityDimensions.fixed(width(), height());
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
        builder.define(LOOK, "");
        builder.define(AGE, 0);
        builder.define(WARN, 0);
        builder.define(RISE, 0);
        builder.define(BURN, 0);
        builder.define(FADE, 0);
        builder.define(WIDTH, 2F);
        builder.define(HEIGHT, 6F);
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
