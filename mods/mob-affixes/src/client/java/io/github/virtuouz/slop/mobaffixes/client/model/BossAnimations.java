package io.github.virtuouz.slop.mobaffixes.client.model;

import io.github.virtuouz.slop.mobaffixes.behavior.Behaviors;
import io.github.virtuouz.slop.mobaffixes.client.Footsteps;
import io.github.virtuouz.slop.mobaffixes.client.VisibleBosses;
import io.github.virtuouz.slop.mobaffixes.miniboss.BossPoses;
import io.github.virtuouz.slop.mobaffixes.mob.HurtReaction;
import io.github.virtuouz.slop.mobaffixes.mob.Jolt;
import io.github.virtuouz.slop.mobaffixes.mob.MoveClock;
import io.github.virtuouz.slop.mobaffixes.mob.Pace;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import software.bernie.geckolib.animatable.GeoReplacedEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.AnimationProcessor;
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
    // Blocks a tick: less is standing, and more is a step through the world.
    private static final double STANDS = 0.02;
    private static final double STEPS = 1.5;

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final EntityType<?> type;
    private final LookSpec look;
    private final boolean skeletonBoss;
    private final BossGeoModel model;
    private final Map<String, RawAnimation> moves = new HashMap<>();
    private final Map<String, RawAnimation> loops = new HashMap<>();
    // Made with the first hit that needs it.
    private JoltedBones jolted;

    BossAnimations(EntityType<?> type, LookSpec look, BossGeoModel model) {
        this.type = type;
        this.look = look;
        skeletonBoss =
                look.model().equals(LookSpec.geo("look/skeleton/skeleton_netherite"))
                        || look.model().equals(LookSpec.geo("look/skeleton/skeleton_nether_star"));
        this.model = model;
        look.strikes()
                .keySet()
                .forEach(move -> moves.put(move, RawAnimation.begin().thenPlay(move)));
        // Its last frame is drawn until the game has stood the body up.
        moves.computeIfPresent("rise", (move, once) -> RawAnimation.begin().thenPlayAndHold(move));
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
        // One that plays to its end moves the whole body, so the body's controller has it.
        if (!look.motion().hurtToEnd()) {
            controllers.add(new AnimationController<>(this, "hurt", BLEND_TICKS, this::hurt));
        }
        MobStates.register(controllers, this, look, model);
    }

    /** The controller for the whole body, and what it remembers of its mob. */
    private static final class Body extends AnimationController<BossAnimations> {
        private final Pace pace = new Pace();
        private int lastSerial;
        private String move = "";
        // That move or a version of it. Kept, as what decides it can change on the way.
        private String playing = "";
        // Whether the speed follows the mob's, and so changes while the animation runs.
        private boolean paced;
        private double speedSoFar = 1;
        // Whether it was lying in a grave or getting up out of it.
        private boolean down;
        // Whether it plays a move, whose time comes from the server's and not from GeckoLib.
        private boolean moving;
        private boolean blended;
        private boolean skull;
        private final MoveClock clock = new MoveClock();
        private final HurtReaction reaction = new HurtReaction();
        private final Jolt jolt = new Jolt(BLEND_TICKS);
        private Entity walker;
        private double moveSpeed;
        // What turns GeckoLib's time into ticks since the move began.
        private double moveOffset;

        Body(BossAnimations boss) {
            super(
                    boss,
                    "body",
                    BLEND_TICKS,
                    state -> boss.body(state, (Body) state.getController()));
            // The only sounds an animation asks for so far are its footfalls.
            setSoundKeyframeHandler(event -> {
                if (walker != null) {
                    Footsteps.step(walker);
                }
            });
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
            // GeckoLib counts the blend itself, and starts again at 0 after it.
            boolean own = shouldResetTick || getAnimationState() == State.TRANSITIONING;
            double time = super.adjustTick(tick);
            return moving && !own ? clock.at((tick + moveOffset) * moveSpeed) : time;
        }

        /** Keeps the move's strike on the server's tick. */
        private void time(
                AnimationState<BossAnimations> state,
                Entity entity,
                LookSpec look,
                String move,
                boolean resized) {
            double strike = look.strikes().get(move) * 20;
            MoveClock.Timing timing =
                    MoveClock.timing(
                            VisibleBosses.passed(entity, state.getPartialTick()),
                            strike,
                            VisibleBosses.windUpTicks(entity),
                            look.motion().ownRecovery().contains(move));
            moveSpeed = timing.speed();
            moveOffset = timing.passed() - state.getAnimationTick();
            if (!moving) {
                blended =
                        !down
                                && !resized
                                && MoveClock.blends(
                                        timing.passed(), moveSpeed, strike, BLEND_TICKS);
                clock.start(strike, blended);
                moving = true;
            }
            transitionLength(blended ? BLEND_TICKS : 0);
            state.setControllerSpeed((float) moveSpeed);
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

    /** Adds the reaction to a hit to what the mob's legs do, once the animations are done. */
    void jolt(long id, AnimationProcessor<BossAnimations> bones) {
        AnimationController<BossAnimations> controller =
                cache.<BossAnimations>getManagerForId(id).getAnimationControllers().get("body");
        if (!(controller instanceof Body body) || body.jolt.share() == 0) {
            return;
        }
        if (jolted == null) {
            jolted =
                    new JoltedBones(
                            model.getAnimation(this, "hurt"),
                            bones.getRegisteredBones(),
                            look.motion());
        }
        jolted.add(bones::getBone, body.jolt.at(), body.jolt.share());
    }

    private PlayState body(AnimationState<BossAnimations> state, Body body) {
        Entity entity = state.getData(DataTickets.ENTITY);
        body.walker = entity;
        BossPoses.Pose pose = entity == null ? null : VisibleBosses.pose(entity);
        // What the server says arrives a tick before the game lays the body down or stands it up,
        // and these animations only look right on a body as the game has it.
        boolean lying = entity != null && entity.hasPose(Pose.SLEEPING);
        if (pose != null
                && (pose.loop().equals("buried")
                        ? !lying
                        : body.down && lying && pose.move().isEmpty())) {
            return PlayState.CONTINUE;
        }
        state.setControllerSpeed(1);
        body.paced = false;
        // The game lays a body down and stands it up at once, so no blend into or out of that.
        boolean down = pose != null && (pose.move().equals("rise") || pose.loop().equals("buried"));
        state.getController().transitionLength(down || body.down ? 0 : BLEND_TICKS);
        body.down = down;
        if (entity instanceof LivingEntity living && living.isDeadOrDying()) {
            body.moving = false;
            body.jolt.update(false, false, false, state.getAnimationTick(), 0);
            return state.setAndContinue(DEATH);
        }
        // Changing size takes one tick. Blending across it would briefly draw a giant skull.
        boolean skull = skeletonBoss && pose != null && pose.loop().startsWith("unstrung");
        boolean resized = skull != body.skull;
        // The pose packet can beat the scale attribute by a tick, in either direction.
        if (resized
                && entity instanceof LivingEntity living
                && skull != Behaviors.isSkull(living)) {
            return PlayState.CONTINUE;
        }
        body.skull = skull;
        if (resized) {
            body.transitionLength(0);
        }
        boolean ordered =
                pose != null && moves.containsKey(pose.move()) && model.has(this, pose.move());
        String loop = pose == null ? "" : pose.loop();
        boolean looping = !loop.isEmpty() && model.has(this, loop);
        // It needs its legs, so a reaction is only added to what they do.
        boolean walks = state.isMoving() || MobStates.is(entity, "climbing");
        boolean reacts =
                look.motion().hurtToEnd()
                        && entity instanceof LivingEntity hurt
                        && model.has(this, "hurt")
                        && body.reaction.plays(
                                hurt.hurtTime,
                                !ordered && (!looping || look.motion().hurtLoops().contains(loop)),
                                body.jolt.finished(state.getAnimationTick())
                                        || HURT.equals(body.getCurrentRawAnimation())
                                                && body.hasAnimationFinished());
        body.jolt.update(
                reacts,
                reacts && body.reaction.begins(),
                walks,
                state.getAnimationTick(),
                reacts ? model.getAnimation(this, "hurt").length() : 0);
        if (ordered) {
            // A command that changes the mob's data makes it count from 1 again.
            if (pose.serial() != body.lastSerial
                    || !pose.move().equals(body.move)
                    || look.creeperBoss()
                            && !moves.get(version(pose)).equals(body.getCurrentRawAnimation())) {
                body.lastSerial = pose.serial();
                body.move = pose.move();
                body.playing = version(pose);
                body.moving = false;
                state.getController().forceAnimationReset();
            }
            body.time(state, entity, look, body.playing, resized);
            return state.setAndContinue(moves.get(body.playing));
        }
        body.moving = false;
        if (reacts && !body.jolt.added()) {
            if (body.reaction.begins()) {
                body.forceAnimationReset();
            }
            return state.setAndContinue(HURT);
        }
        if (looping) {
            if (look.speeds().containsKey(loop) && moves(state, entity)) {
                body.follow(state, look, loop, entity);
            }
            // A spent creeper breathes in place until its feet have ground to cover.
            if (look.creeperBoss()
                    && loop.equals("burnout")
                    && entity != null
                    && model.has(this, "crawl")
                    && Math.hypot(entity.getX() - entity.xOld, entity.getZ() - entity.zOld)
                            > 0.005) {
                loop = "crawl";
                body.follow(state, look, loop, entity);
            }
            return state.setAndContinue(
                    loops.computeIfAbsent(loop, name -> RawAnimation.begin().thenLoop(name)));
        }
        RawAnimation doing = MobStates.doing(entity, moves(state, entity), this, look, model);
        if (doing != null) {
            if (entity != null && MobStates.is(entity, "climbing")) {
                body.follow(state, look, "climb", entity);
            }
            return state.setAndContinue(doing);
        }
        if (pose != null && pose.enraged()) {
            state.setControllerSpeed(ENRAGED_SPEED);
        }
        if (entity == null || !moves(state, entity)) {
            return state.setAndContinue(IDLE);
        }
        boolean run = model.has(this, "run") && MobStates.is(entity, "angry");
        body.follow(state, look, run ? "run" : "walk", entity);
        return state.setAndContinue(run ? RUN : WALK);
    }

    /**
     * Whether it goes anywhere. GeckoLib asks its velocity, which ends some ticks before the game
     * has brought the body to where it stopped, and it would glide there.
     */
    private static boolean moves(AnimationState<BossAnimations> state, Entity entity) {
        if (state.isMoving() || entity == null || entity.isPassenger()) {
            return state.isMoving();
        }
        double way = Math.hypot(entity.getX() - entity.xOld, entity.getZ() - entity.zOld);
        return way > STANDS && way < STEPS;
    }

    /** A move while enraged or sightless can have an animation of its own. */
    private String version(BossPoses.Pose pose) {
        String blind = "sightless_" + pose.move();
        if (pose.loop().startsWith("sightless") && moves.containsKey(blind)) {
            return blind;
        }
        String enraged = pose.move() + "_enraged";
        return pose.enraged() && moves.containsKey(enraged) ? enraged : pose.move();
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
