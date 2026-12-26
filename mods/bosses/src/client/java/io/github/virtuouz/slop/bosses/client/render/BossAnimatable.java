package io.github.virtuouz.slop.bosses.client.render;

import io.github.virtuouz.slop.bosses.entity.Animated;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.Look;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;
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
import software.bernie.geckolib.animation.keyframe.BoneAnimation;
import software.bernie.geckolib.animation.keyframe.Keyframe;
import software.bernie.geckolib.animation.keyframe.KeyframeStack;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.loading.math.MathValue;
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
        controllers.add(new Flinch(this));
    }

    /** With smooth joins, what an animation no longer moves is carried home by them. */
    @Override
    public double getBoneResetTime() {
        return model.joinsSmoothly() ? 0 : GeoReplacedEntity.super.getBoneResetTime();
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
        // How often it was told to begin anew.
        private int restarts;
        // What the joins of its pose were last made for.
        private SmoothJoins joins = new SmoothJoins();
        private String joined = "";
        private String joinedFlinch = "";
        private int joinedRestarts;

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
            if (entity instanceof Boss boss
                    && boss.stance() != null
                    && getAnimationState() == State.RUNNING
                    && getCurrentAnimation() != null) {
                super.adjustTick(tick);
                // At its very end GeckoLib would take it for over.
                double end = getCurrentAnimation().animation().length() - 0.01;
                return Math.min(boss.stance().second() * 20, end);
            }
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

    /** The controller for flinches, which the body goes on under. */
    private static final class Flinch extends AnimationController<BossAnimatable> {
        private int lastSerial;
        // What it plays, or nothing.
        private String shown = "";
        @Nullable private Boss boss;

        Flinch(BossAnimatable animatable) {
            super(
                    animatable,
                    "hurt",
                    Look.blendTicks("hurt"),
                    state -> animatable.hurt(state, (Flinch) state.getController()));
        }

        @Override
        protected double adjustTick(double tick) {
            double now = super.adjustTick(tick);
            return boss != null
                            && boss.stance() != null
                            && getAnimationState() == State.RUNNING
                            && now < 20
                    ? boss.stance().step(shown, now)
                    : now;
        }
    }

    /** Bends the pose of a boss whose model asks for it, wherever one animation follows another. */
    void smooth(long id, Collection<GeoBone> bones, double tick) {
        Map<String, ? extends AnimationController<?>> controllers =
                getAnimatableInstanceCache().getManagerForId(id).getAnimationControllers();
        AnimationController<?> first = controllers.get("body");
        AnimationController<?> second = controllers.get("hurt");
        if (!(first instanceof Body body) || !(second instanceof Flinch flinch)) {
            return;
        }
        var current = body.getCurrentAnimation();
        String now = current == null ? "" : current.animation().name();
        boolean other = !now.equals(body.joined) || body.restarts != body.joinedRestarts;
        if (other && now.startsWith("spawn")) {
            // She comes from elsewhere, not from where she was drawn last.
            body.joins = new SmoothJoins();
        }
        boolean flinched = !flinch.shown.equals(body.joinedFlinch);
        // Her lightning is made to join by itself: only what it leaves alone has to come home.
        Map<String, BoneAnimation> own = other && conducts(now) ? model.moved(this, now) : Map.of();
        Map<String, BoneAnimation> before = model.moved(this, body.joinedFlinch);
        Map<String, BoneAnimation> after = model.moved(this, flinch.shown);
        SmoothJoins.Joining joining =
                new SmoothJoins.Joining() {
                    @Override
                    public boolean turns(String bone) {
                        return joins(bone, BoneAnimation::rotationKeyFrames);
                    }

                    @Override
                    public boolean moves(String bone) {
                        return joins(bone, BoneAnimation::positionKeyFrames);
                    }

                    @Override
                    public boolean scales(String bone) {
                        return joins(bone, BoneAnimation::scaleKeyFrames);
                    }

                    private boolean joins(
                            String bone,
                            Function<BoneAnimation, KeyframeStack<Keyframe<MathValue>>> channel) {
                        return other && !has(own, bone, channel)
                                || flinched
                                        && (has(before, bone, channel)
                                                || has(after, bone, channel));
                    }
                };
        body.joins.apply(bones, tick, joining);
        body.joined = now;
        body.joinedRestarts = body.restarts;
        body.joinedFlinch = flinch.shown;
    }

    private static boolean has(
            Map<String, BoneAnimation> clip,
            String bone,
            Function<BoneAnimation, KeyframeStack<Keyframe<MathValue>>> channel) {
        BoneAnimation moved = clip.get(bone);
        return moved != null && !channel.apply(moved).xKeyframes().isEmpty();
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
        if (entity instanceof Boss boss && boss.stance() != null) {
            // Which moment of it shows is said by adjustTick, and nothing blends.
            String name = model.animation(this, boss.stance().clip(), stage);
            body.transitionLength(0);
            return name == null ? PlayState.STOP : state.setAndContinue(held(name));
        }
        if (shown.isDying()) {
            boolean farewell =
                    entity instanceof Boss boss
                            && boss.isFarewell()
                            && model.animation(this, "farewell", stage) != null;
            return hold(state, farewell ? "farewell" : "death", stage);
        }
        boolean over = isOver(shown.animation());
        if ((over || shown.animation().isEmpty())
                && shown.loop().startsWith("doom")
                && endsByItself(body.shown)
                && body.getAnimationState() == AnimationController.State.RUNNING) {
            // A hand that falls goes on falling when the other one is hit.
            return state.setAndContinue(held(body.shown));
        }
        if (!over && !shown.animation().isEmpty()) {
            String name = model.animation(this, shown.animation(), stage);
            if (name != null) {
                if (shown.animationSerial() != body.lastSerial) {
                    body.lastSerial = shown.animationSerial();
                    body.restarts++;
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

    /** Whether it is laid over what the body does: a shot at a hand that holds Doom. */
    private static boolean isOver(String animation) {
        return animation.startsWith("doom_hit_") || animation.startsWith("doom_last_hit_");
    }

    /** What Celophane finishes while Doom goes on, whatever else happens to her hands. */
    private static boolean endsByItself(String animation) {
        return animation.startsWith("doom_down_")
                || animation.startsWith("doom") && animation.endsWith("_beam_end");
    }

    private void blend(AnimationState<BossAnimatable> state, String name) {
        // Called every frame, and the length counts for as long as the blending goes on.
        Body body = (Body) state.getController();
        if (!body.shown.equals(name)) {
            body.transitionLength(
                    model.joinsSmoothly() && !conducts(name)
                            ? 0
                            : Look.blendTicks(body.shown, name));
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

    private PlayState hurt(AnimationState<BossAnimatable> state, Flinch flinch) {
        flinch.boss = state.getData(DataTickets.ENTITY) instanceof Boss boss ? boss : null;
        if (state.getData(DataTickets.ENTITY) instanceof Animated shown && !shown.isDying()) {
            if (isOver(shown.animation())) {
                String name = model.animation(this, shown.animation(), shown.stage());
                if (name != null) {
                    if (shown.animationSerial() != flinch.lastSerial) {
                        flinch.lastSerial = shown.animationSerial();
                        flinch.forceAnimationReset();
                    }
                    flinch.shown = name;
                    return state.setAndContinue(held(name));
                }
            }
            if (shown.animation().isEmpty() || conducts(shown.animation())) {
                String name = flinch(shown);
                // One with smooth joins turns back as slowly as she was made to.
                boolean goesOn =
                        model.joinsSmoothly()
                                && flinch.shown.equals(name)
                                && flinch.getAnimationState() == AnimationController.State.RUNNING;
                if (name != null && (shown.isFlinching() || goesOn)) {
                    flinch.shown = name;
                    return state.setAndContinue(held(name));
                }
            }
        }
        flinch.shown = "";
        flinch.forceAnimationReset();
        return PlayState.STOP;
    }

    /** Celophane's hands are up for long: she flinches meanwhile, but only with her head. */
    private static boolean conducts(String animation) {
        return animation.startsWith("lightning_");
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
        if (conducts(shown.animation())) {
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
