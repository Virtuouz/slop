package io.github.virtuouz.slop.bosses.morwenna;

import io.github.virtuouz.slop.bosses.Parts;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.follower.Follower;
import io.github.virtuouz.slop.core.api.combat.Downed;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * The thread of light from the nun of the veil to Morwenna, which takes away part of what she
 * suffers. Whoever steps into it breaks it, and so does the nun's fall. It starts at this entity
 * and reaches as far as {@link #reach()}.
 */
public class VeilThread extends Entity {
    private static final EntityDataAccessor<Vector3f> REACH =
            SynchedEntityData.defineId(VeilThread.class, EntityDataSerializers.VECTOR3);
    // How high on Morwenna it ends, at scale 1, and how near it a player breaks it.
    private static final double CHEST = 3.6;
    private static final double GIRTH = 0.1;

    // The server's.
    @Nullable private Follower nun;
    @Nullable private Boss boss;
    private float share;
    private int left;

    @SuppressWarnings("this-escape") // as every entity of the game does
    public VeilThread(EntityType<? extends VeilThread> type, Level level) {
        super(type, level);
        noPhysics = true;
        noCulling = true;
        setNoGravity(true);
    }

    static VeilThread cast(Follower nun, Boss boss, Vec3 from, NunSettings settings) {
        VeilThread thread = Spells.thread().create(nun.level());
        thread.nun = nun;
        thread.boss = boss;
        thread.share = (float) settings.veilShare();
        thread.left = (int) Math.round(settings.veilSeconds() * 20);
        thread.moveTo(from.x, from.y, from.z, 0, 0);
        thread.aim();
        nun.level().addFreshEntity(thread);
        nun.loop("cast_hold");
        return thread;
    }

    /** From its own place to where it ends. */
    public Vec3 reach() {
        return new Vec3(entityData.get(REACH));
    }

    /** The share of the damage that it takes away. */
    float share() {
        return share;
    }

    private void aim() {
        Vec3 to = boss.position().add(0, CHEST * boss.getScale(), 0);
        entityData.set(REACH, to.subtract(position()).toVector3f());
    }

    @Override
    public void tick() {
        Parts.SPELLS.enter();
        try {
            tickMeasured();
        } finally {
            Parts.SPELLS.exit();
        }
    }

    private void tickMeasured() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) {
            return;
        }
        if (nun == null
                || boss == null
                || nun.isRemoved()
                || nun.isDown()
                || !boss.isAlive()
                || boss.isRemoved()
                || boss.isGone()
                || --left <= 0) {
            end();
            return;
        }
        aim();
        if (broken(level)) {
            level.playSound(
                    null,
                    getX(),
                    getY(),
                    getZ(),
                    SoundEvents.GLASS_BREAK,
                    SoundSource.HOSTILE,
                    1,
                    1.3F);
            end();
        }
    }

    private boolean broken(ServerLevel level) {
        Vec3 from = position();
        Vec3 to = from.add(reach());
        AABB way = new AABB(from, to).inflate(1);
        for (ServerPlayer player : level.getEntitiesOfClass(ServerPlayer.class, way)) {
            AABB box = player.getBoundingBox().inflate(GIRTH);
            if (player.isAlive()
                    && !Downed.is(player)
                    && !player.isSpectator()
                    && !player.isCreative()
                    && (box.contains(from) || box.clip(from, to).isPresent())) {
                return true;
            }
        }
        return false;
    }

    private void end() {
        if (nun != null && !nun.isRemoved() && !nun.isDown()) {
            nun.loop("");
        }
        discard();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(REACH, new Vector3f());
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}
}
