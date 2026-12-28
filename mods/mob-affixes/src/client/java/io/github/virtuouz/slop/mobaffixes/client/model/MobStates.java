package io.github.virtuouz.slop.mobaffixes.client.model;

import io.github.virtuouz.slop.mobaffixes.client.VisibleBosses;
import io.github.virtuouz.slop.mobaffixes.miniboss.BossPoses;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.monster.SpellcasterIllager;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.Animation;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.constant.DataTickets;

/** The animations for what the vanilla model would show, each only if the look has it. */
final class MobStates {
    private static final int BLEND_TICKS = 2;
    private static final String HOLDING = "holding_";
    private static final String PLAYING = "playing_";

    private MobStates() {}

    /** Whether one of the conditions that a look's parts can depend on is true. */
    static boolean is(Entity entity, String condition) {
        return switch (condition) {
            case "charged" -> entity instanceof Creeper creeper && creeper.isPowered();
            case "angry" ->
                    entity instanceof EnderMan enderman
                            ? enderman.isCreepy()
                            : entity instanceof Mob mob && mob.isAggressive();
            case "drawing" ->
                    entity instanceof LivingEntity living
                            && living.isUsingItem()
                            && living.getUseItem().getItem() instanceof BowItem;
            case "drinking" -> entity instanceof Witch witch && witch.isDrinkingPotion();
            case "casting" ->
                    entity instanceof SpellcasterIllager caster && caster.isCastingSpell();
            case "climbing" -> entity instanceof Spider spider && spider.isClimbing();
            case "carrying" ->
                    entity instanceof EnderMan enderman && enderman.getCarriedBlock() != null;
            case "baby" -> entity instanceof LivingEntity living && living.isBaby();
            case "burning" -> entity.isOnFire();
            default -> {
                if (condition.startsWith(HOLDING)) {
                    yield entity instanceof LivingEntity living
                            && (condition.equals(holding(living.getMainHandItem()))
                                    || condition.equals(holding(living.getOffhandItem())));
                }
                if (condition.startsWith(PLAYING)) {
                    yield playing(entity, condition.substring(PLAYING.length()));
                }
                yield VisibleBosses.marks(entity).contains(condition);
            }
        };
    }

    /** Whether the server plays or loops an animation whose name starts so. */
    private static boolean playing(Entity entity, String start) {
        BossPoses.Pose pose = VisibleBosses.pose(entity);
        return pose != null && (pose.move().startsWith(start) || pose.loop().startsWith(start));
    }

    /** The condition that is true while this is held, such as {@code holding_bow}. */
    static String holding(ItemStack stack) {
        ResourceLocation item = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return HOLDING
                + (item.getNamespace().equals(ResourceLocation.DEFAULT_NAMESPACE)
                        ? item.getPath()
                        : item.toString());
    }

    /** The animation for this: the look's own, or a stand-in, or null if it has neither. */
    @Nullable
    private static String pick(
            BossAnimations boss, LookSpec look, BossGeoModel model, String wanted) {
        if (model.has(boss, wanted)) {
            return wanted;
        }
        String standIn = look.standIns().get(wanted);
        return standIn != null && model.has(boss, standIn) ? standIn : null;
    }

    /** What replaces standing and walking, or null. */
    @Nullable
    static RawAnimation doing(
            @Nullable Entity entity,
            boolean walking,
            BossAnimations boss,
            LookSpec look,
            BossGeoModel model) {
        if (entity == null) {
            return null;
        }
        for (String state : List.of("drinking", "casting", "drawing", "climbing")) {
            // A witch drinks on the way, so her legs go on. See carry below.
            if (!is(entity, state) || walking && state.equals("drinking")) {
                continue;
            }
            String name =
                    pick(
                            boss,
                            look,
                            model,
                            switch (state) {
                                case "drinking" -> "drink";
                                case "casting" -> "cast";
                                case "drawing" -> "draw_bow";
                                default -> "climb";
                            });
            if (name != null) {
                return state.equals("drawing")
                        ? RawAnimation.begin().thenPlayAndHold(name)
                        : RawAnimation.begin().thenLoop(name);
            }
        }
        return null;
    }

    /** The arm swing, and the animations that play on top of the others. */
    static void register(
            AnimatableManager.ControllerRegistrar controllers,
            BossAnimations boss,
            LookSpec look,
            BossGeoModel model) {
        Swing swing = new Swing();
        controllers.add(
                new AnimationController<>(
                        boss, "attack", 0, state -> swing.play(state, boss, look, model)));
        controllers.add(
                new AnimationController<>(
                        boss, "mood", BLEND_TICKS, state -> mood(state, boss, look, model)));
        controllers.add(
                new AnimationController<>(
                        boss, "carry", BLEND_TICKS, state -> carry(state, boss, model)));
        controllers.add(new Fuse(boss, model));
        // Last, so that its legs win over those of the animations before it.
        controllers.add(
                new AnimationController<>(
                        boss, "seat", BLEND_TICKS, state -> seat(state, boss, model)));
    }

    /** Sitting on a spider or another mount, which the vanilla model shows with its legs. */
    private static PlayState seat(
            AnimationState<BossAnimations> state, BossAnimations boss, BossGeoModel model) {
        Entity entity = state.getData(DataTickets.ENTITY);
        return entity != null && entity.isPassenger() && model.has(boss, "ride")
                ? state.setAndContinue(RawAnimation.begin().thenLoop("ride"))
                : PlayState.STOP;
    }

    /** Follows the vanilla swing. It may run longer than the arm does in the normal game. */
    private static final class Swing {
        private int lastTime = -1;
        private boolean playing;

        PlayState play(
                AnimationState<BossAnimations> state,
                BossAnimations boss,
                LookSpec look,
                BossGeoModel model) {
            String name = pick(boss, look, model, "attack");
            Entity entity = state.getData(DataTickets.ENTITY);
            if (name == null
                    || !(entity instanceof LivingEntity living)
                    || living.isDeadOrDying()
                    || moving(living)) {
                playing = false;
                return PlayState.STOP;
            }
            int time = living.swinging ? living.swingTime : -1;
            boolean started = time >= 0 && (lastTime < 0 || time < lastTime);
            lastTime = time;
            if (started) {
                state.getController().forceAnimationReset();
                playing = true;
            } else if (state.getController().hasAnimationFinished()) {
                playing = false;
            }
            return playing
                    ? state.setAndContinue(RawAnimation.begin().thenPlay(name))
                    : PlayState.STOP;
        }
    }

    private static boolean moving(Entity entity) {
        BossPoses.Pose pose = VisibleBosses.pose(entity);
        return pose != null && !pose.move().isEmpty();
    }

    private static boolean dying(Entity entity) {
        return entity instanceof LivingEntity living && living.isDeadOrDying();
    }

    private static PlayState mood(
            AnimationState<BossAnimations> state,
            BossAnimations boss,
            LookSpec look,
            BossGeoModel model) {
        Entity entity = state.getData(DataTickets.ENTITY);
        // The death animation moves the same bones.
        // An enderman boss moves the same bones in its moves, and hides its face while sightless.
        BossPoses.Pose pose = entity == null ? null : VisibleBosses.pose(entity);
        boolean busy =
                entity instanceof EnderMan
                        && pose != null
                        && !pose.title().isEmpty()
                        && (moving(entity) || playing(entity, "sightless"));
        if (entity != null && !dying(entity) && !busy) {
            String angry = is(entity, "angry") ? pick(boss, look, model, "angry") : null;
            if (angry != null) {
                return state.setAndContinue(RawAnimation.begin().thenLoop(angry));
            }
            for (String mark : VisibleBosses.marks(entity)) {
                if (model.has(boss, mark)) {
                    return state.setAndContinue(RawAnimation.begin().thenLoop(mark));
                }
            }
        }
        return PlayState.STOP;
    }

    /** What the arms do while the legs walk on. */
    private static PlayState carry(
            AnimationState<BossAnimations> state, BossAnimations boss, BossGeoModel model) {
        Entity entity = state.getData(DataTickets.ENTITY);
        // An ability moves the arms itself.
        if (entity == null || moving(entity)) {
            return PlayState.STOP;
        }
        String name =
                is(entity, "carrying")
                        ? "carry"
                        : state.isMoving() && is(entity, "drinking") ? "drink" : null;
        return name != null && model.has(boss, name)
                ? state.setAndContinue(RawAnimation.begin().thenLoop(name))
                : PlayState.STOP;
    }

    /**
     * A creeper's swelling. Its time is how far the creeper has swelled, not a clock, so that the
     * body shrinks again when the fuse is called off.
     */
    private static final class Fuse extends AnimationController<BossAnimations> {
        // Where in the animation it is, in ticks.
        private double time;

        Fuse(BossAnimations boss, BossGeoModel model) {
            // No blending: the first frame is the body at rest.
            super(
                    boss,
                    "fuse",
                    0,
                    state -> ((Fuse) state.getController()).play(state, boss, model));
        }

        @Override
        protected double adjustTick(double tick) {
            shouldResetTick = false;
            return time;
        }

        private PlayState play(
                AnimationState<BossAnimations> state, BossAnimations boss, BossGeoModel model) {
            Entity entity = state.getData(DataTickets.ENTITY);
            if (entity instanceof Creeper creeper && !dying(creeper)) {
                float swelling = creeper.getSwelling(state.getPartialTick());
                Animation swell = swelling > 0 ? model.getAnimation(boss, "swell") : null;
                if (swell != null) {
                    // Short of the end, where GeckoLib would take it for finished.
                    time = Math.min(swelling * swell.length(), swell.length() - 0.001);
                    return state.setAndContinue(RawAnimation.begin().thenPlayAndHold("swell"));
                }
            }
            forceAnimationReset();
            return PlayState.STOP;
        }
    }
}
