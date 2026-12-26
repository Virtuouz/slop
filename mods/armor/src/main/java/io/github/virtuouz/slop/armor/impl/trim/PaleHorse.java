package io.github.virtuouz.slop.armor.impl.trim;

import io.github.virtuouz.slop.armor.api.trim.Trims;
import io.github.virtuouz.slop.core.api.combat.MayMove;
import io.github.virtuouz.slop.core.api.effect.Effects;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.joml.Vector3f;

/** The horse of one player. It carries nothing, leaves nothing, and is never saved. */
public final class PaleHorse extends AbstractHorse {
    private static final EntityDataAccessor<Boolean> OVER_WATER =
            SynchedEntityData.defineId(PaleHorse.class, EntityDataSerializers.BOOLEAN);

    /** So long it waits for its rider. */
    private static final int WAITS = 200;

    private static final int WARNS = 100;
    private static final DustParticleOptions PALE =
            new DustParticleOptions(new Vector3f(0.88F, 0.88F, 0.84F), 1.3F);
    private static final DustParticleOptions GOLD =
            new DustParticleOptions(new Vector3f(0.90F, 0.72F, 0.30F), 0.8F);

    // Ticks that are left, or -1 for as long as it is ridden.
    private int left = -1;
    private int waited;
    private boolean ridden;

    public PaleHorse(EntityType<? extends PaleHorse> type, Level level) {
        super(type, level);
    }

    static AttributeSupplier.Builder attributes() {
        return createBaseHorseAttributes()
                .add(Attributes.MAX_HEALTH, 20)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.JUMP_STRENGTH, 0.75);
    }

    void comes(ServerPlayer owner, double seconds) {
        setOwnerUUID(owner.getUUID());
        setTamed(true);
        left = seconds > 0 ? (int) Math.round(seconds * 20) : -1;
        level().addFreshEntity(this);
        mist(30);
        playSound(SoundEvents.SKELETON_HORSE_AMBIENT, 0.8F, 0.7F);
        standIfPossible();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(OVER_WATER, false);
    }

    @Override
    protected void registerGoals() {}

    @Override
    public void tick() {
        super.tick();
        if (level() instanceof ServerLevel level) {
            stay(level);
        }
        rise();
    }

    private void stay(ServerLevel level) {
        if (isRemoved() || !isAlive()) {
            return;
        }
        ServerPlayer owner =
                getOwnerUUID() == null
                        ? null
                        : level.getServer().getPlayerList().getPlayer(getOwnerUUID());
        var rule = owner == null ? null : Trims.rule(owner, CallHorse.class).orElse(null);
        boolean carries = owner != null && hasPassenger(owner);
        ridden |= carries;
        if (rule == null
                || !owner.isAlive()
                || left == 0
                || ridden && !carries
                || !ridden && ++waited > WAITS
                // Not into a boss's fight either.
                || tickCount % 10 == 0 && !carried(owner)) {
            leave();
            return;
        }
        Marks.set(owner, CallHorse.ID);
        entityData.set(OVER_WATER, rule.step() >= rule.rule().water());
        if (left > 0) {
            left--;
            if (left == WARNS) {
                playSound(SoundEvents.SKELETON_HORSE_AMBIENT, 0.7F, 1.1F);
            }
            if (left < WARNS && left % 5 == 0) {
                mist(4);
            }
        }
        if (getKnownMovement().horizontalDistanceSqr() > 0.01 && tickCount % 2 == 0) {
            Effects.cloud(
                    level, PALE, position().add(0, 0.15, 0), 2, new Vec3(0.35, 0.05, 0.35), 0);
        }
    }

    private static boolean carried(ServerPlayer owner) {
        return MayMove.refusal(CallHorse.request(owner)).isEmpty();
    }

    private void leave() {
        if (level() instanceof ServerLevel) {
            mist(30);
            playSound(SoundEvents.SKELETON_HORSE_DEATH, 0.5F, 0.6F);
        }
        ejectPassengers();
        discard();
    }

    private void mist(int count) {
        ServerLevel level = (ServerLevel) level();
        Vec3 middle = position().add(0, 0.8, 0);
        Effects.cloud(level, PALE, middle, count, new Vec3(0.6, 0.5, 0.6), 0);
        Effects.cloud(level, GOLD, middle, count / 4, new Vec3(0.6, 0.6, 0.6), 0);
        Effects.cloud(
                level, ParticleTypes.CLOUD, position(), count / 4, new Vec3(0.5, 0.1, 0.5), 0);
    }

    // Over water

    @Override
    public boolean canStandOnFluid(FluidState fluid) {
        return entityData.get(OVER_WATER) && fluid.is(FluidTags.WATER);
    }

    /** Comes up if it fell in, as a strider does in lava. */
    private void rise() {
        if (!isInWater() || !entityData.get(OVER_WATER) || !isControlledByLocalInstance()) {
            return;
        }
        if (CollisionContext.of(this).isAbove(LiquidBlock.STABLE_SHAPE, blockPosition(), true)
                && !level().getFluidState(blockPosition().above()).is(FluidTags.WATER)) {
            setOnGround(true);
        } else {
            setDeltaMovement(getDeltaMovement().scale(0.5).add(0, 0.05, 0));
        }
    }

    // Nobody else's, and nothing but a mount

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (level().isClientSide) {
            // Only the server knows whose it is.
            return InteractionResult.CONSUME;
        }
        if (isVehicle()
                || player.isSecondaryUseActive()
                || !player.getUUID().equals(getOwnerUUID())) {
            return InteractionResult.PASS;
        }
        // Otherwise getting on would turn the rider to where the horse looks.
        setYRot(player.getYRot());
        doPlayerRide(player);
        return InteractionResult.SUCCESS;
    }

    @Override
    public void openCustomInventoryScreen(Player player) {}

    @Override
    public boolean isSaddled() {
        return true;
    }

    @Override
    public boolean isSaddleable() {
        return false;
    }

    @Override
    public boolean isFood(ItemStack stack) {
        return false;
    }

    @Override
    public boolean canMate(Animal other) {
        return false;
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    @Override
    public boolean canEatGrass() {
        return false;
    }

    @Override
    public void die(DamageSource source) {
        leave();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.SKELETON_HORSE_HURT;
    }

    // Through a portal it is made anew from this

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Left", left);
        tag.putBoolean("Ridden", ridden);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        left = tag.getInt("Left");
        ridden = tag.getBoolean("Ridden");
    }
}
