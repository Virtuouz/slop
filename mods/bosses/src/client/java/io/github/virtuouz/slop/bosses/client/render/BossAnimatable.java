package io.github.virtuouz.slop.bosses.client.render;

import io.github.virtuouz.slop.bosses.entity.Animated;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.Look;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoReplacedEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * Picks the animation from what the boss is doing: its death, else what the server told it to play
 * once, else what it told it to repeat or its weak state, else walking or standing. A further one
 * flinches when it is hurt. One object serves every boss of a look.
 */
final class BossAnimatable implements GeoReplacedEntity {
    private static final double SLOWEST = 0.35;
    private static final double FASTEST = 2.5;

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final EntityType<?> type;
    private final Look look;
    private final BossModel model;
    private final Map<String, RawAnimation> once = new HashMap<>();
    private final Map<String, RawAnimation> loops = new HashMap<>();

    BossAnimatable(EntityType<?> type, Look look, BossModel model) {
        this.type = type;
        this.look = look;
        this.model = model;
    }

    @Override
    public EntityType<?> getReplacingEntityType() {
        return type;
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }

    /** GeckoLib calls this once for each boss, so the controllers may remember things. */
    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        // First, so that whatever else moves the same bones has the last word.
        controllers.add(new AnimationController<>(this, "always", 0, this::always));
        controllers.add(new Body(this));
        controllers.add(
                new AnimationController<>(this, "hurt", Look.blendTicks("hurt"), this::hurt));
    }

    /** What never stops, whatever the body does, if the model has it: such as things in orbit. */
    private PlayState always(AnimationState<BossAnimatable> state) {
        return model.animation(this, "always", 0) == null
                ? PlayState.STOP
                : state.setAndContinue(
                        loops.computeIfAbsent("always", RawAnimation.begin()::thenLoop));
    }

    /** The controller for the whole body, and what it remembers of its boss. */
    private static final class Body extends AnimationController<BossAnimatable> {
        @Nullable private Entity entity;
        private int lastSerial;
        // Whether the speed follows the boss's, and so changes while the animation runs.
        private boolean paced;
        private double speedSoFar = 1;
        private double pace = 1;
        // What the body was told to play last.
        private String shown = "";

        Body(BossAnimatable animatable) {
            super(
                    animatable,
                    "body",
                    Look.blendTicks("idle"),
                    state -> animatable.body(state, (Body) state.getController()));
            // The only sounds an animation asks for so far are its footfalls.
            setSoundKeyframeHandler(event -> step());
        }

        private void step() {
            if (entity != null && entity.onGround()) {
                float size = entity.getBbHeight() / 2;
                entity.level()
                        .playLocalSound(
                                entity.getX(),
                                entity.getY(),
                                entity.getZ(),
                                SoundEvents.RAVAGER_STEP,
                                SoundSource.HOSTILE,
                                Math.min(0.2F + 0.2F * size, 1.5F),
                                Math.max(1.2F - 0.15F * size, 0.5F),
                                false);
            }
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

        /** How fast to play a gait made for a speed, smoothed over the game's uneven moves. */
        private float follow(double blocksPerSecond, double madeFor) {
            double wanted = Math.clamp(blocksPerSecond / madeFor, SLOWEST, FASTEST);
            pace += (wanted - pace) * 0.1;
            paced = true;
            return (float) pace;
        }
    }

    private PlayState body(AnimationState<BossAnimatable> state, Body body) {
        Entity entity = state.getData(DataTickets.ENTITY);
        if (!(entity instanceof Animated shown)) {
            return PlayState.STOP;
        }
        body.entity = entity;
        body.paced = false;
        state.setControllerSpeed(1);
        int stage = shown.stage();
        if (shown.isDying()) {
            boolean farewell =
                    entity instanceof Boss boss
                            && boss.isFarewell()
                            && model.animation(this, "farewell", stage) != null;
            return hold(state, farewell ? "farewell" : "death", stage);
        }
        if (!shown.animation().isEmpty()) {
            String name = model.animation(this, shown.animation(), stage);
            if (name != null) {
                if (shown.animationSerial() != body.lastSerial) {
                    body.lastSerial = shown.animationSerial();
                    state.getController().forceAnimationReset();
                }
                blend(state, shown.animation());
                state.setControllerSpeed(shown.animationPace());
                return state.setAndContinue(held(name));
            }
        }
        String loop = shown.loop().isEmpty() && shown.isWeak() ? "weak" : shown.loop();
        if (!loop.isEmpty() && model.animation(this, loop, stage) != null) {
            return loop.equals("weak") ? weaken(state, stage) : repeat(state, loop, stage);
        }
        if (!state.isMoving() || !(entity instanceof LivingEntity living)) {
            return repeat(state, shown.idleAnimation(), stage);
        }
        String gait = shown.walkAnimation();
        // Speeds are only known for walking and running, not for what a fight puts in their place.
        if (!gait.equals("walk")) {
            return repeat(state, gait, stage);
        }
        double x = entity.getX() - entity.xOld;
        double z = entity.getZ() - entity.zOld;
        double speed = Math.sqrt(x * x + z * z) * 20;
        float scale = living.getScale();
        double walk = Look.speed(look.walkSpeeds(), stage) * scale;
        double run = Look.speed(look.runSpeeds(), stage) * scale;
        boolean running =
                run > 0 && speed > (walk + run) / 2 && model.animation(this, "run", stage) != null;
        double madeFor = running ? run : walk;
        if (madeFor > 0) {
            state.setControllerSpeed(body.follow(speed, madeFor));
        }
        return repeat(state, running ? "run" : "walk", stage);
    }

    private RawAnimation held(String name) {
        return once.computeIfAbsent(name, key -> RawAnimation.begin().thenPlayAndHold(key));
    }

    private static void blend(AnimationState<BossAnimatable> state, String name) {
        // Called every frame, and the length counts for as long as the blending goes on.
        Body body = (Body) state.getController();
        if (!body.shown.equals(name)) {
            body.transitionLength(Look.blendTicks(body.shown, name));
            body.shown = name;
        }
    }

    private PlayState hold(AnimationState<BossAnimatable> state, String name, int stage) {
        String found = model.animation(this, name, stage);
        if (found == null) {
            return PlayState.STOP;
        }
        blend(state, name);
        return state.setAndContinue(held(found));
    }

    private PlayState repeat(AnimationState<BossAnimatable> state, String name, int stage) {
        String found = model.animation(this, name, stage);
        blend(state, name);
        return found == null
                ? PlayState.STOP
                : state.setAndContinue(
                        loops.computeIfAbsent(found, key -> RawAnimation.begin().thenLoop(key)));
    }

    /** With a {@code weak_start}, that once and then the loop. */
    private PlayState weaken(AnimationState<BossAnimatable> state, int stage) {
        String start = model.animation(this, "weak_start", stage);
        String loop = model.animation(this, "weak", stage);
        if (start != null) {
            blend(state, "weak");
        }
        return start == null
                ? repeat(state, "weak", stage)
                : state.setAndContinue(
                        once.computeIfAbsent(
                                start + " " + loop,
                                key -> RawAnimation.begin().thenPlay(start).thenLoop(loop)));
    }

    private PlayState hurt(AnimationState<BossAnimatable> state) {
        if (state.getData(DataTickets.ENTITY) instanceof Animated shown
                && shown.isFlinching()
                && !shown.isDying()
                && (shown.animation().isEmpty() || conducts(shown))) {
            String name = flinch(shown);
            if (name != null) {
                return state.setAndContinue(held(name));
            }
        }
        state.getController().forceAnimationReset();
        return PlayState.STOP;
    }

    /** Celophane's hands are up for long: she flinches meanwhile, but only with her head. */
    private static boolean conducts(Animated shown) {
        return shown.animation().startsWith("lightning_");
    }

    /**
     * How it flinches now. In its weak state that is {@code weak_hurt}, or else {@code hurt} if
     * that moves nothing the weak pose holds: a kneeling boss stays down.
     */
    @Nullable
    private String flinch(Animated shown) {
        int stage = shown.stage();
        // A cast holds the arms, which a usual flinch would let drop: only one made for it.
        if (shown.loop().startsWith("doom")) {
            return model.animation(this, "doom_hurt", stage);
        }
        if (conducts(shown)) {
            return model.animation(this, "lightning_hurt", stage);
        }
        if (!shown.isWeak()) {
            return model.animation(this, "hurt", stage);
        }
        String own = model.animation(this, "weak_hurt", stage);
        if (own != null) {
            return own;
        }
        String hurt = model.animation(this, "hurt", stage);
        String weak = model.animation(this, "weak", stage);
        return hurt == null || weak != null && model.shareBones(this, hurt, weak) ? null : hurt;
    }
}
