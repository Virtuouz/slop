package io.github.virtuouz.slop.bosses.entity;

import java.util.Set;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

/**
 * A further model in a boss's arena, such as a hand that reaches out of the ground or a copy of the
 * boss. It is only seen: it has no hitbox. The boss's fight makes it with {@link Boss#addProp},
 * moves it and tells it what to play.
 *
 * <p>It is not saved, so a fight makes its props again when it needs them. It goes when its boss is
 * unloaded or gives up, and a while after its dead boss's body, so that it can finish.
 */
public class BossProp extends Entity implements Animated {
    private static final EntityDataAccessor<String> KIND = string();
    private static final EntityDataAccessor<String> LOOK = string();
    private static final EntityDataAccessor<String> ANIMATION = string();
    private static final EntityDataAccessor<String> LOOP = string();
    private static final EntityDataAccessor<String> HIDDEN = string();
    private static final EntityDataAccessor<Integer> SERIAL =
            SynchedEntityData.defineId(BossProp.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> STAGE =
            SynchedEntityData.defineId(BossProp.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> SIZE =
            SynchedEntityData.defineId(BossProp.class, EntityDataSerializers.FLOAT);

    // A second and a half.
    private static final int LINGER_TICKS = 30;
    private static final double DRAWN_FROM = 512;

    @Nullable private Boss owner;
    private boolean ownerDied;
    private int linger = LINGER_TICKS;
    private int left = -1;
    private int animationLeft;
    private int delay;
    private String next = "";
    private int nextTicks;

    @SuppressWarnings("this-escape") // as every entity of the game does
    public BossProp(EntityType<? extends BossProp> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    private static EntityDataAccessor<String> string() {
        return SynchedEntityData.defineId(BossProp.class, EntityDataSerializers.STRING);
    }

    void belongTo(Boss boss, String look) {
        owner = boss;
        entityData.set(KIND, boss.kind().name());
        entityData.set(LOOK, look);
        entityData.set(SIZE, boss.getScale());
    }

    /** The name of its boss's kind, which has its looks. */
    public String kindName() {
        return entityData.get(KIND);
    }

    public float size() {
        return entityData.get(SIZE);
    }

    /** Draws it at this share of its boss's size. */
    public void shrink(float share) {
        if (owner != null) {
            entityData.set(SIZE, owner.getScale() * share);
        }
    }

    /** Plays an animation of its model once, which lasts this long. */
    public void play(String animation, int ticks) {
        delay = 0;
        entityData.set(ANIMATION, animation);
        entityData.set(SERIAL, entityData.get(SERIAL) + 1);
        animationLeft = Math.max(1, ticks);
    }

    /** The same, but only after a while, as for a copy that does what its boss did. */
    public void play(String animation, int ticks, int after) {
        if (after <= 0) {
            play(animation, ticks);
            return;
        }
        next = animation;
        nextTicks = ticks;
        delay = after;
    }

    /** An animation to repeat instead of {@code idle}, or empty. */
    public void loop(String animation) {
        entityData.set(LOOP, animation);
    }

    public void hideBone(String bone, boolean hidden) {
        entityData.set(
                HIDDEN,
                Bones.with(
                        entityData.get(HIDDEN), bone, hidden != bone.startsWith(Look.EXTRA_BONES)));
    }

    public void setStage(int stage) {
        entityData.set(STAGE, Math.clamp(stage, 0, 16));
    }

    /** Goes after this long. */
    public void removeAfter(int ticks) {
        left = Math.max(1, ticks);
    }

    /** How long it stays once its boss's body is gone. */
    public void setLinger(int ticks) {
        linger = ticks;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel)) {
            return;
        }
        if (owner != null && owner.isDeadOrDying()) {
            ownerDied = true;
        }
        if (owner == null || owner.isRemoved() && !ownerDied) {
            discard();
            return;
        }
        if (ownerDied && owner.isRemoved() && linger-- <= 0 || left > 0 && --left == 0) {
            discard();
            return;
        }
        if (delay > 0 && --delay == 0) {
            play(next, nextTicks);
        } else if (animationLeft > 0 && --animationLeft == 0) {
            entityData.set(ANIMATION, "");
        }
    }

    @Override
    public String look() {
        return entityData.get(LOOK);
    }

    @Override
    public int stage() {
        return entityData.get(STAGE);
    }

    @Override
    public String animation() {
        return entityData.get(ANIMATION);
    }

    @Override
    public int animationSerial() {
        return entityData.get(SERIAL);
    }

    @Override
    public String loop() {
        return entityData.get(LOOP);
    }

    @Override
    public Set<String> hiddenBones() {
        return Bones.read(entityData.get(HIDDEN));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(KIND, "");
        builder.define(LOOK, "");
        builder.define(ANIMATION, "");
        builder.define(LOOP, "");
        builder.define(HIDDEN, "");
        builder.define(SERIAL, 0);
        builder.define(STAGE, 0);
        builder.define(SIZE, 1F);
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        BossKind kind = Bosses.kind(kindName());
        if (kind == null) {
            return super.getBoundingBoxForCulling();
        }
        double half = kind.drawnWidth() * size() / 2;
        return new AABB(
                getX() - half,
                getY() - 1,
                getZ() - half,
                getX() + half,
                getY() + kind.drawnHeight() * size(),
                getZ() + half);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < DRAWN_FROM * DRAWN_FROM;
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
