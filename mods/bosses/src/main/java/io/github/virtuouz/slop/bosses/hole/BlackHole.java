package io.github.virtuouz.slop.bosses.hole;

import com.mojang.serialization.Codec;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * A black hole in the world, its middle where the entity is. It is only seen: it pulls and hurts
 * nobody. Made with {@link BlackHoles#open}. It may be moved with {@code setPos}. It is not saved,
 * so whatever opened one opens it again when it needs it.
 */
public class BlackHole extends Entity {
    private static final EntityDataAccessor<CompoundTag> LOOK =
            SynchedEntityData.defineId(BlackHole.class, EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<Long> OPENED =
            SynchedEntityData.defineId(BlackHole.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Long> CLOSES =
            SynchedEntityData.defineId(BlackHole.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Integer> GROWTH =
            SynchedEntityData.defineId(BlackHole.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> WEAKENED =
            SynchedEntityData.defineId(BlackHole.class, EntityDataSerializers.LONG);
    private static final long NEVER = -1;
    private static final Codec<HoleLook> CODEC = HoleLook.CODEC;

    private CompoundTag readFrom;
    private HoleLook look = HoleLook.DOOM;

    @SuppressWarnings("this-escape") // as every entity of the game does
    public BlackHole(EntityType<? extends BlackHole> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    void begin(HoleLook with, int ticks) {
        setLook(with);
        entityData.set(OPENED, level().getGameTime());
        entityData.set(CLOSES, ticks <= 0 ? NEVER : level().getGameTime() + ticks);
    }

    public HoleLook look() {
        CompoundTag tag = entityData.get(LOOK);
        if (tag != readFrom) {
            readFrom = tag;
            look = CODEC.parse(NbtOps.INSTANCE, tag).result().orElse(HoleLook.DOOM);
        }
        return look;
    }

    public void setLook(HoleLook with) {
        Tag tag = CODEC.encodeStart(NbtOps.INSTANCE, with).getOrThrow();
        entityData.set(LOOK, (CompoundTag) tag);
    }

    /** A growing hole keeps its age even if the drawing had to be made anew. */
    public void grow(long since, int ticks, long weakened) {
        entityData.set(OPENED, since);
        entityData.set(GROWTH, ticks);
        entityData.set(WEAKENED, weakened);
    }

    /** Starts to collapse now, unless it already does. */
    public void collapse() {
        if (!isCollapsing()) {
            entityData.set(CLOSES, level().getGameTime());
        }
    }

    public boolean isCollapsing() {
        long closes = entityData.get(CLOSES);
        return closes != NEVER && level().getGameTime() >= closes;
    }

    /** What of it is there now. */
    public HolePhase phase(float partialTick) {
        float age = level().getGameTime() - entityData.get(OPENED) + partialTick;
        long closes = entityData.get(CLOSES);
        float closing = closes == NEVER ? -1 : level().getGameTime() - closes + partialTick;
        HolePhase phase = HolePhase.at(look(), age, closing);
        int growth = entityData.get(GROWTH);
        if (growth <= 0) {
            return phase;
        }
        long weakened = entityData.get(WEAKENED);
        float since = weakened == NEVER ? -1 : level().getGameTime() - weakened + partialTick;
        return phase.growing((age - Math.max(0, closing)) / growth, since);
    }

    /** Seconds since it opened, for the turning. */
    public double seconds(float partialTick) {
        return (level().getGameTime() - entityData.get(OPENED) + partialTick) / 20.0;
    }

    @Override
    public void tick() {
        super.tick();
        long closes = entityData.get(CLOSES);
        if (level() instanceof ServerLevel
                && closes != NEVER
                && level().getGameTime() >= closes + look().closeTicks() + HoleLook.GLOW_TICKS) {
            discard();
        }
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(LOOK, new CompoundTag());
        builder.define(OPENED, 0L);
        builder.define(CLOSES, NEVER);
        builder.define(GROWTH, 0);
        builder.define(WEAKENED, NEVER);
    }

    @Override
    public Vec3 getLightProbePosition(float partialTick) {
        return position();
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
