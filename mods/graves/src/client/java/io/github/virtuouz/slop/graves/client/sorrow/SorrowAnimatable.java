package io.github.virtuouz.slop.graves.client.sorrow;

import io.github.virtuouz.slop.graves.client.SeenSorrows;
import io.github.virtuouz.slop.graves.client.SeenSorrows.Shown;
import io.github.virtuouz.slop.graves.impl.Clip;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import software.bernie.geckolib.animatable.GeoReplacedEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.util.GeckoLibUtil;

/** Plays the clip the server names, and always the fire of the lamp. One serves them all. */
final class SorrowAnimatable implements GeoReplacedEntity {
    private static final RawAnimation LAMP = RawAnimation.begin().thenLoop("lamp");

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final Map<Clip, RawAnimation> clips = new EnumMap<>(Clip.class);

    SorrowAnimatable() {
        for (Clip clip : Clip.values()) {
            RawAnimation one = RawAnimation.begin();
            clips.put(
                    clip, clip.loops() ? one.thenLoop(clip.id()) : one.thenPlayAndHold(clip.id()));
        }
    }

    @Override
    public EntityType<?> getReplacingEntityType() {
        return EntityType.HORSE;
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(
                new AnimationController<>(this, "lamp", 0, state -> state.setAndContinue(LAMP)));
        controllers.add(new Body(this));
    }

    private PlayState play(AnimationState<SorrowAnimatable> state, Body body) {
        Entity entity = state.getData(DataTickets.ENTITY);
        Shown shown = entity == null ? null : SeenSorrows.get(entity);
        if (shown == null) {
            return PlayState.STOP;
        }
        double elapsed = shown.elapsed(state.getPartialTick());
        body.at = shown.clip().loops() ? -1 : Math.max(0, elapsed - shown.clip().blend());
        if (shown.serial() != body.serial) {
            body.serial = shown.serial();
            // Somebody who comes later sees the rest of it, not all of it from the start.
            boolean late = elapsed > Clip.BLEND;
            body.transitionLength(late ? 0 : shown.clip().blend());
            body.forceAnimationReset();
        }
        return state.setAndContinue(clips.get(shown.clip()));
    }

    private static final class Body extends AnimationController<SorrowAnimatable> {
        private int serial;
        // Where in its clip it is by the server's time, in ticks, or less than 0 for a loop.
        private double at;

        Body(SorrowAnimatable sorrow) {
            super(sorrow, "body", 0, state -> sorrow.play(state, (Body) state.getController()));
        }

        @Override
        protected double adjustTick(double tick) {
            double own = super.adjustTick(tick);
            return at < 0 || getAnimationState() == State.TRANSITIONING ? own : at;
        }
    }
}
