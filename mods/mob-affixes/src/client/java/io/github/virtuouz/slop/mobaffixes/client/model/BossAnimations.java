package io.github.virtuouz.slop.mobaffixes.client.model;

import io.github.virtuouz.slop.mobaffixes.client.VisibleBosses;
import io.github.virtuouz.slop.mobaffixes.miniboss.BossPoses;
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
import software.bernie.geckolib.cache.GeckoLibCache;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.loading.object.BakedAnimations;
import software.bernie.geckolib.util.GeckoLibUtil;

/** Picks the animation from what the mob is doing. One instance serves every mob with a title. */
final class BossAnimations implements GeoReplacedEntity {
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("walk");
    private static final RawAnimation HURT = RawAnimation.begin().thenPlay("hurt");
    private static final RawAnimation DEATH = RawAnimation.begin().thenPlayAndHold("death");
    private static final float ENRAGED_SPEED = 1.6F;
    private static final int BLEND_TICKS = 2;

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final EntityType<?> type;
    private final BossModels.Look look;
    private final Map<String, RawAnimation> moves = new HashMap<>();
    private final Map<String, RawAnimation> loops = new HashMap<>();

    BossAnimations(EntityType<?> type, BossModels.Look look) {
        this.type = type;
        this.look = look;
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
        int[] lastSerial = {0};
        controllers.add(
                new AnimationController<>(
                        this, "body", BLEND_TICKS, state -> body(state, lastSerial)));
        controllers.add(new AnimationController<>(this, "hurt", BLEND_TICKS, this::hurt));
    }

    private PlayState body(AnimationState<BossAnimations> state, int[] lastSerial) {
        Entity entity = state.getData(DataTickets.ENTITY);
        BossPoses.Pose pose = entity == null ? null : VisibleBosses.pose(entity);
        state.setControllerSpeed(1);
        if (entity instanceof LivingEntity living && living.isDeadOrDying()) {
            return state.setAndContinue(DEATH);
        }
        RawAnimation move = pose == null ? null : moves.get(pose.move());
        if (move != null) {
            if (pose.serial() != lastSerial[0]) {
                lastSerial[0] = pose.serial();
                state.getController().forceAnimationReset();
            }
            // Changed wind-up times stretch the animation, so the strike still fits the damage.
            state.setControllerSpeed(
                    look.strikes().get(pose.move()) * 20 / Math.max(1, pose.strikeIn()));
            return state.setAndContinue(move);
        }
        String loop = pose == null ? "" : pose.loop();
        if (!loop.isEmpty() && has(loop)) {
            return state.setAndContinue(
                    loops.computeIfAbsent(loop, name -> RawAnimation.begin().thenLoop(name)));
        }
        if (pose != null && pose.enraged()) {
            state.setControllerSpeed(ENRAGED_SPEED);
        }
        return state.setAndContinue(state.isMoving() ? WALK : IDLE);
    }

    /** A model without the loop falls back to idle and walking. */
    private boolean has(String animation) {
        BakedAnimations baked =
                GeckoLibCache.getBakedAnimations().get(BossGeoModel.animationFile(look.title()));
        return baked != null && baked.getAnimation(animation) != null;
    }

    private PlayState hurt(AnimationState<BossAnimations> state) {
        Entity entity = state.getData(DataTickets.ENTITY);
        BossPoses.Pose pose = entity == null ? null : VisibleBosses.pose(entity);
        if (entity instanceof LivingEntity living
                && living.hurtTime > 0
                && !living.isDeadOrDying()
                && (pose == null || pose.move().isEmpty())) {
            return state.setAndContinue(HURT);
        }
        state.getController().forceAnimationReset();
        return PlayState.STOP;
    }
}
