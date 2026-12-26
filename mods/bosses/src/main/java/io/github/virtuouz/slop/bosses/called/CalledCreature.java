package io.github.virtuouz.slop.bosses.called;

import io.github.virtuouz.slop.bosses.follower.Followers;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * One of those a boss called. It goes to a player with its {@link Move} and does its {@link Act}
 * there. Both are named in its file, a {@link CreatureType}.
 */
public final class CalledCreature extends CalledMob {
    /** About to strike or to burst. */
    public static final int WARNS = 3;

    /** It holds on to a player. */
    public static final int HOLDS = 4;

    private static final int GO_TICKS = 10;
    private static final int CHOOSE_TICKS = 10;

    @Nullable private Move.Steps steps;
    @Nullable private Act.Doing doing;
    @Nullable private ServerPlayer prey;
    private int patience;
    private int idle;

    public CalledCreature(EntityType<? extends CalledCreature> type, Level level) {
        super(type, level);
    }

    /**
     * @param comes how long it takes to appear
     */
    void begin(Call call, CreatureType kind, int comes) {
        belongTo(call, kind.id(), kind.rim(), kind.width(), kind.height(), kind.health());
        steps = kind.moves().start(this);
        doing = kind.does().start(this);
        patience = (int) Math.round(kind.givesUpSeconds() * 20);
        setStage(COMES, Math.max(1, comes));
    }

    /** Whom it is after. */
    @Nullable
    public ServerPlayer prey() {
        return prey;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (steps == null || doing == null || !isActing()) {
            return;
        }
        if (stage() == COMES) {
            if (stageOver()) {
                setStage(READY, 0);
            }
            return;
        }
        // Not all in the same tick.
        if (prey == null || (tickCount + getId()) % CHOOSE_TICKS == 0 || !prey.isAlive()) {
            turnTo(calls().choose(this));
        }
        if (prey != null && doing.tick(prey)) {
            idle = 0;
            steps.stop();
            return;
        }
        if (isGoing()) {
            return;
        }
        if (patience > 0 && ++idle > patience) {
            go(GO_TICKS);
        } else if (prey == null) {
            steps.stop();
        } else {
            getLookControl().setLookAt(prey, 30, 40);
            steps.towards(prey);
        }
    }

    private void turnTo(@Nullable ServerPlayer next) {
        if (next != prey) {
            doing.stopped();
            prey = next;
            setTarget(next);
        }
    }

    @Override
    protected void go(int ticks) {
        if (!isGoing() && doing != null) {
            doing.stopped();
        }
        super.go(ticks);
    }

    /** It is gone in a moment. */
    public void go() {
        go(GO_TICKS);
    }

    @Override
    protected void beaten() {
        go(GO_TICKS);
    }

    // For its act, which may be another mod's

    /** What players see it do from now on, for about so long. */
    public void show(int stage, int ticks) {
        setStage(stage, ticks);
    }

    /** Whether its box is this near to the player's. */
    public boolean reaches(LivingEntity one, double distance) {
        return getBoundingBox().inflate(distance).intersects(one.getBoundingBox());
    }

    /**
     * @param type has its own death message
     */
    public boolean strike(LivingEntity victim, ResourceLocation type, double amount) {
        var holder =
                level().registryAccess()
                        .registryOrThrow(Registries.DAMAGE_TYPE)
                        .getHolderOrThrow(ResourceKey.create(Registries.DAMAGE_TYPE, type));
        return victim.hurt(new DamageSource(holder, this), (float) amount);
    }

    /** All that a boss's side may hurt around it: no boss, and nobody of its own side. */
    public List<LivingEntity> victims(double radius) {
        AABB box = getBoundingBox().inflate(radius);
        return level().getEntitiesOfClass(
                        LivingEntity.class,
                        box,
                        each ->
                                each.isAlive()
                                        && !each.isSpectator()
                                        && !(each
                                                instanceof
                                                io.github.virtuouz.slop.bosses.entity.Boss)
                                        && !Followers.sameSide(boss(), each)
                                        && getBoundingBox()
                                                        .getCenter()
                                                        .distanceTo(
                                                                each.getBoundingBox().getCenter())
                                                <= radius + (getBbWidth() + each.getBbWidth()) / 2);
    }

    public boolean isHolding() {
        return stage() == HOLDS;
    }

    // While it holds on to someone it goes where they go, and nowhere by itself

    @Override
    public void travel(Vec3 input) {
        if (!isThere() || isHolding()) {
            setDeltaMovement(Vec3.ZERO);
        } else if (isNoGravity()) {
            // Without the game's drag, which would leave a flyer half as fast as its file says.
            move(MoverType.SELF, getDeltaMovement());
            calculateEntityAnimation(true);
        } else {
            super.travel(input);
        }
    }

    @Override
    public boolean isPushable() {
        return !isHolding() && super.isPushable();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.ENDERMITE_HURT;
    }
}
