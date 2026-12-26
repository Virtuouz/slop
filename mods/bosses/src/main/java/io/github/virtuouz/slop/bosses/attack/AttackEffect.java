package io.github.virtuouz.slop.bosses.attack;

import io.github.virtuouz.slop.bosses.Parts;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.follower.Followers;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * What players see of an attack: a spiral on the ground, a flying blade, a ring of fire. It hurts
 * nobody by itself, that is the {@link Attack}'s work. It is told once what it looks like, and from
 * then on each player's game draws it by its age, so that a whole ring costs no messages. It is
 * never saved, and goes with its boss.
 *
 * <p>Its kind is a name. Whoever uses a new one registers a painter for it in the players' games.
 *
 * <p>With a {@link #hittable hitbox} players can strike it, with a blow or an arrow.
 */
public final class AttackEffect extends Entity {
    /** Somebody struck it. */
    @FunctionalInterface
    public interface Struck {
        /**
         * @return whether it counts, as for {@link Entity#hurt}
         */
        boolean hit(AttackEffect effect, DamageSource source, float amount);
    }

    private static final EntityDataAccessor<String> KIND =
            SynchedEntityData.defineId(AttackEffect.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> AGE =
            SynchedEntityData.defineId(AttackEffect.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> BOSS =
            SynchedEntityData.defineId(AttackEffect.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<CompoundTag> SHAPE =
            SynchedEntityData.defineId(AttackEffect.class, EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<Integer> STAGE =
            SynchedEntityData.defineId(AttackEffect.class, EntityDataSerializers.INT);
    // Of its hitbox; 0 for none.
    private static final EntityDataAccessor<Float> WIDTH =
            SynchedEntityData.defineId(AttackEffect.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> HEIGHT =
            SynchedEntityData.defineId(AttackEffect.class, EntityDataSerializers.FLOAT);

    // A player's game is told the age again this often, for a server that falls behind.
    private static final int SYNC_TICKS = 20;
    private static final double SEEN_FROM = 160;

    @Nullable private Boss owner;
    // It stays for its time, whatever becomes of its boss.
    private boolean lasts;
    private int age;
    private int life;
    private int stageSince;
    @Nullable private Struck struck;

    /** Whatever drawing it has worked out once, such as the heights of the land. */
    @Nullable public Object drawing;

    @SuppressWarnings("this-escape") // as every entity of the game does
    public AttackEffect(EntityType<? extends AttackEffect> type, Level level) {
        super(type, level);
        noPhysics = true;
        // Most reach far beyond their own place.
        noCulling = true;
        setNoGravity(true);
    }

    void set(@Nullable Boss boss, ResourceLocation kind, CompoundTag shape, int ticks) {
        owner = boss;
        lasts = boss == null;
        life = ticks;
        entityData.set(KIND, kind.toString());
        entityData.set(BOSS, boss == null ? -1 : boss.getId());
        entityData.set(SHAPE, shape);
    }

    /**
     * Gives it a hitbox, standing on its place, which blows and arrows hit. Those of the boss and
     * its side do nothing.
     */
    public AttackEffect hittable(float width, float height, Struck then) {
        struck = then;
        entityData.set(WIDTH, width);
        entityData.set(HEIGHT, height);
        refreshDimensions();
        return this;
    }

    /** It ends in its own time, also if its boss dies or goes. Nothing strikes it from then on. */
    public AttackEffect outlivesItsBoss() {
        lasts = true;
        return this;
    }

    /** What it looks like. The numbers its painter needs are in {@link #shape}. */
    public String kind() {
        return entityData.get(KIND);
    }

    public boolean isKind(ResourceLocation kind) {
        return kind().equals(kind.toString());
    }

    /**
     * The first effect of a kind whose hitbox is in the way from one place to another, such as a
     * fallen stone that gives shelter from a ray.
     *
     * @return where the way meets it, or null
     */
    @Nullable
    public static Vec3 between(Level level, Vec3 from, Vec3 to, ResourceLocation kind) {
        Vec3 nearest = null;
        for (AttackEffect effect :
                level.getEntitiesOfClass(
                        AttackEffect.class,
                        new AABB(from, to),
                        one -> one.isPickable() && one.isKind(kind))) {
            Vec3 at =
                    effect.getBoundingBox().contains(from)
                            ? from
                            : effect.getBoundingBox().clip(from, to).orElse(null);
            if (at != null
                    && (nearest == null || at.distanceToSqr(from) < nearest.distanceToSqr(from))) {
                nearest = at;
            }
        }
        return nearest;
    }

    public CompoundTag shape() {
        return entityData.get(SHAPE);
    }

    /** Whose it is, or null if a player's game doesn't have him. */
    @Nullable
    public Boss boss() {
        return level().getEntity(entityData.get(BOSS)) instanceof Boss boss ? boss : null;
    }

    /** Changes the numbers it is drawn by. */
    public void reshape(CompoundTag shape) {
        // A changed one would look like the same to the game, and not be sent.
        entityData.set(SHAPE, shape.copy());
    }

    /**
     * Something happened to it: a flower closes, a skull breaks. What each stage is, the attack and
     * its painter agree on; it begins with 0.
     */
    public void stage(int next) {
        entityData.set(STAGE, next);
        stageSince = age;
    }

    public int stage() {
        return entityData.get(STAGE);
    }

    /** Ticks since its stage began, in a player's game too. */
    public int stageAge() {
        return age - stageSince;
    }

    /**
     * It is broken: nothing strikes it any more, its painter shows this stage, and it is gone after
     * so many ticks.
     */
    public void breakUp(int last, int ticks) {
        struck = null;
        entityData.set(WIDTH, 0F);
        stage(last);
        endIn(ticks);
    }

    /** Ticks since it was made. */
    public int age() {
        return age;
    }

    /** It goes after this long. */
    public void endIn(int ticks) {
        life = Math.min(life, age + ticks);
    }

    @Override
    public void tick() {
        Parts.ATTACKS.enter();
        try {
            super.tick();
            age++;
            if (level() instanceof ServerLevel) {
                if (age >= life
                        || !lasts && (owner == null || owner.isRemoved() || !owner.isAlive())) {
                    discard();
                } else if (age % SYNC_TICKS == 0) {
                    entityData.set(AGE, age);
                }
            }
        } finally {
            Parts.ATTACKS.exit();
        }
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        // One tick of difference is the message's own way here.
        if (AGE.equals(key) && level().isClientSide && Math.abs(age - entityData.get(AGE)) > 2) {
            age = entityData.get(AGE);
        }
        if (STAGE.equals(key) && level().isClientSide) {
            stageSince = age;
        }
        if (WIDTH.equals(key) || HEIGHT.equals(key)) {
            refreshDimensions();
        }
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(KIND, "");
        builder.define(AGE, 0);
        builder.define(BOSS, 0);
        builder.define(SHAPE, new CompoundTag());
        builder.define(STAGE, 0);
        builder.define(WIDTH, 0F);
        builder.define(HEIGHT, 0F);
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
    public EntityDimensions getDimensions(Pose pose) {
        return isPickable()
                ? EntityDimensions.fixed(entityData.get(WIDTH), entityData.get(HEIGHT))
                : super.getDimensions(pose);
    }

    @Override
    public boolean isPickable() {
        return entityData.get(WIDTH) > 0;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide) {
            // A player's game only asks whether it was a hit.
            return isPickable();
        }
        if (struck == null || owner == null || !owner.isAlive() || isRemoved()) {
            return false;
        }
        Entity from = source.getEntity();
        if (from == owner || from instanceof LivingEntity one && Followers.sameSide(owner, one)) {
            return false;
        }
        return struck.hit(this, source, amount);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}
}
