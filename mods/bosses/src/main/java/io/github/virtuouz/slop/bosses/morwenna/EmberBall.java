package io.github.virtuouz.slop.bosses.morwenna;

import io.github.virtuouz.slop.bosses.Parts;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.follower.Follower;
import io.github.virtuouz.slop.bosses.follower.Followers;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.jetbrains.annotations.Nullable;

/**
 * The slow ball of fire of the nun of the ember. It flies straight at where its target was, so that
 * a step aside is enough. It leaves the blocks alone.
 */
public class EmberBall extends Entity {
    private static final ResourceKey<DamageType> DAMAGE =
            ResourceKey.create(Registries.DAMAGE_TYPE, SlopBosses.id("nun_ember"));
    private static final int LIFE_TICKS = 80;
    // Added around a victim's box: the ball's own size.
    private static final double GIRTH = 0.25;

    // The server's.
    @Nullable private Follower caster;
    private float damage;
    private float fireSeconds;
    private int life = LIFE_TICKS;

    @SuppressWarnings("this-escape") // as every entity of the game does
    public EmberBall(EntityType<? extends EmberBall> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    static void cast(Follower caster, Vec3 from, Vec3 toward, NunSettings settings) {
        EmberBall ball = Spells.ember().create(caster.level());
        ball.caster = caster;
        ball.damage = (float) settings.emberDamage();
        ball.fireSeconds = (float) settings.emberFireSeconds();
        ball.moveTo(from.x, from.y, from.z, 0, 0);
        ball.setDeltaMovement(toward.normalize().scale(settings.emberSpeed() / 20));
        caster.level().addFreshEntity(ball);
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
        Vec3 from = position();
        Vec3 to = from.add(getDeltaMovement());
        if (level() instanceof ServerLevel level) {
            if (caster == null || caster.boss() == null || --life <= 0) {
                discard();
                return;
            }
            HitResult wall =
                    level.clip(
                            new ClipContext(
                                    from,
                                    to,
                                    ClipContext.Block.COLLIDER,
                                    ClipContext.Fluid.NONE,
                                    CollisionContext.empty()));
            Vec3 end = wall.getType() == HitResult.Type.MISS ? to : wall.getLocation();
            LivingEntity victim = struck(level, from, end);
            if (victim != null || wall.getType() != HitResult.Type.MISS) {
                // Low on who it hits: at their middle the flames would fill their sight.
                burst(level, victim == null ? end : victim.position().add(0, 0.2, 0), victim);
                return;
            }
            level.sendParticles(ParticleTypes.SMOKE, getX(), getY() + 0.1, getZ(), 1, 0, 0, 0, 0);
        }
        // Both sides move it: no need to send every step.
        setPos(to);
    }

    @Nullable
    private LivingEntity struck(ServerLevel level, Vec3 from, Vec3 to) {
        AABB way = new AABB(from, to).inflate(1);
        for (LivingEntity each :
                level.getEntitiesOfClass(LivingEntity.class, way, LivingEntity::isAlive)) {
            AABB box = each.getBoundingBox().inflate(GIRTH);
            if (!each.isSpectator()
                    && !Followers.sameSide(caster.boss(), each)
                    && (box.contains(from) || box.clip(from, to).isPresent())) {
                return each;
            }
        }
        return null;
    }

    private void burst(ServerLevel level, Vec3 at, @Nullable LivingEntity victim) {
        level.sendParticles(ParticleTypes.FLAME, at.x, at.y, at.z, 12, 0.2, 0.2, 0.2, 0.02);
        level.playSound(
                null,
                at.x,
                at.y,
                at.z,
                SoundEvents.FIRECHARGE_USE,
                SoundSource.HOSTILE,
                0.6F,
                1.2F);
        DamageSource source =
                new DamageSource(
                        level.registryAccess()
                                .registryOrThrow(Registries.DAMAGE_TYPE)
                                .getHolderOrThrow(DAMAGE),
                        this,
                        caster);
        if (victim != null && victim.hurt(source, damage)) {
            victim.igniteForSeconds(fireSeconds);
        }
        discard();
    }

    @Override
    public void recreateFromPacket(
            net.minecraft.network.protocol.game.ClientboundAddEntityPacket packet) {
        super.recreateFromPacket(packet);
        setDeltaMovement(packet.getXa(), packet.getYa(), packet.getZa());
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {}

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}
}
