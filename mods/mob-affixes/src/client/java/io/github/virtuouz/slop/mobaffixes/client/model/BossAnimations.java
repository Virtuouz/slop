package io.github.virtuouz.slop.mobaffixes.client.model;

import io.github.virtuouz.slop.mobaffixes.client.VisibleBosses;
import io.github.virtuouz.slop.mobaffixes.miniboss.BossPoses;
import io.github.virtuouz.slop.mobaffixes.mob.Pace;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import software.bernie.geckolib.animatable.GeoReplacedEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.util.GeckoLibUtil;

/** Picks the animation from what the mob is doing. One instance serves every mob with a title. */
final class BossAnimations implements GeoReplacedEntity {
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("walk");
    private static final RawAnimation RUN = RawAnimation.begin().thenLoop("run");
    private static final RawAnimation HURT = RawAnimation.begin().thenPlay("hurt");
    private static final RawAnimation DEATH = RawAnimation.begin().thenPlayAndHold("death");
    private static final float ENRAGED_SPEED = 1.6F;
    private static final int BLEND_TICKS = 2;

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final EntityType<?> type;
    private final LookSpec look;
    private final BossGeoModel model;
    private final Map<String, RawAnimation> moves = new HashMap<>();
    private final Map<String, RawAnimation> loops = new HashMap<>();

    BossAnimations(EntityType<?> type, LookSpec look, BossGeoModel model) {
        this.type = type;
        this.look = look;
        this.model = model;
        look.strikes()
                .keySet()
                .forEach(move -> moves.put(move, RawAnimation.begin().thenPlay(move)));
    }

    @Override
    public EntityType<?> getReplacingEntityType() {
        return type;
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }

    /** GeckoLib calls this once for each mob, so the controllers may remember things. */
    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new Body(this));
        controllers.add(new AnimationController<>(this, "hurt", BLEND_TICKS, this::hurt));
        MobStates.register(controllers, this, look, model);
    }

    /** The controller for the whole body, and what it remembers of its mob. */
    private static final class Body extends AnimationController<BossAnimations> {
        private final Pace pace = new Pace();
        private int lastSerial;
        // Whether the speed follows the mob's, and so changes while the animation runs.
        private boolean paced;
        private double speedSoFar = 1;
        // Whether it was lying in a grave or getting up out of it.
        private boolean down;

        Body(BossAnimations boss) {
            super(
                    boss,
                    "body",
                    BLEND_TICKS,
                    state -> boss.body(state, (Body) state.getController()));
        }

        /**
         * GeckoLib plays at the time since the start times the speed, so a new speed would jump to
         * another moment of the animation. This moves the start so that it goes on from where it
         * is.
         */
        @Override
        protected double adjustTick(double tick) {
            double speed = getAnimationSpeed();
            if (paced && !shouldResetTick && speed != speedSoFar) {
                tickOffset = tick - Math.max(tick - tickOffset, 0) * speedSoFar / speed;
            }
            speedSoFar = speed;
            return super.adjustTick(tick);
        }

        /** Sets the speed by how fast the mob really goes, if the look says what the speed is. */
        private void follow(
                AnimationState<BossAnimations> state, LookSpec look, String gait, Entity entity) {
            Float madeFor = look.speeds().get(gait);
            if (madeFor == null || !(entity instanceof LivingEntity living)) {
                return;
            }
            double x = entity.getX() - entity.xOld;
            double y = gait.equals("climb") ? entity.getY() - entity.yOld : 0;
            double z = entity.getZ() - entity.zOld;
            // As large as it is drawn: a larger mob covers more ground with each step.
            float drawn = living.getScale() / look.size() * (living.isBaby() ? 0.5F : 1);
            state.setControllerSpeed(
                    (float)
                            pace.rate(
                                    Math.sqrt(x * x + y * y + z * z) * 20,
                                    madeFor * drawn,
                                    entity.tickCount + state.getPartialTick()));
            paced = true;
        }
    }

    private PlayState body(AnimationState<BossAnimations> state, Body body) {
        Entity entity = state.getData(DataTickets.ENTITY);
        BossPoses.Pose pose = entity == null ? null : VisibleBosses.pose(entity);
        state.setControllerSpeed(1);
        body.paced = false;
        // The game lays a body down and stands it up at once, so no blend into or out of that.
        boolean down = pose != null && (pose.move().equals("rise") || pose.loop().equals("buried"));
        state.getController().transitionLength(down || body.down ? 0 : BLEND_TICKS);
        body.down = down;
        if (entity instanceof LivingEntity living && living.isDeadOrDying()) {
            return state.setAndContinue(DEATH);
        }
        RawAnimation move = pose == null ? null : moves.get(pose.move());
        if (move != null && model.has(this, pose.move())) {
            if (pose.serial() != body.lastSerial) {
                body.lastSerial = pose.serial();
                state.getController().forceAnimationReset();
            }
            // Changed wind-up times stretch the animation, so the strike still fits the damage.
            state.setControllerSpeed(
                    look.strikes().get(pose.move()) * 20 / Math.max(1, pose.strikeIn()));
            return state.setAndContinue(move);
        }
        String loop = pose == null ? "" : pose.loop();
        if (!loop.isEmpty() && model.has(this, loop)) {
            return state.setAndContinue(
                    loops.computeIfAbsent(loop, name -> RawAnimation.begin().thenLoop(name)));
        }
        RawAnimation doing = MobStates.doing(entity, this, look, model);
        if (doing != null) {
            if (entity != null && MobStates.is(entity, "climbing")) {
                body.follow(state, look, "climb", entity);
            }
            return state.setAndContinue(doing);
        }
        if (pose != null && pose.enraged()) {
            state.setControllerSpeed(ENRAGED_SPEED);
        }
        if (!state.isMoving() || entity == null) {
            return state.setAndContinue(IDLE);
        }
        boolean run = model.has(this, "run") && MobStates.is(entity, "angry");
        body.follow(state, look, run ? "run" : "walk", entity);
        return state.setAndContinue(run ? RUN : WALK);
    }

    private PlayState hurt(AnimationState<BossAnimations> state) {
        Entity entity = state.getData(DataTickets.ENTITY);
        BossPoses.Pose pose = entity == null ? null : VisibleBosses.pose(entity);
        if (entity instanceof LivingEntity living
                && living.hurtTime > 0
                && !living.isDeadOrDying()
                && model.has(this, "hurt")
                && (pose == null || pose.move().isEmpty())) {
            return state.setAndContinue(HURT);
        }
        state.getController().forceAnimationReset();
        return PlayState.STOP;
    }
}
