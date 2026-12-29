package io.github.virtuouz.slop.occupations.client.clip;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.AbstractIllager;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Puts together what a mob's body does now: it stands or walks, gets ready when it has an enemy,
 * and strikes, loads or shoots when the game says so. Only for looks. A strike's blade is down when
 * the game has already hurt, two ticks after it began.
 */
public final class Motion {
    /** How fast one thing goes over into another, a tick. */
    private static final float EASE = 0.2F;

    /** The end of a blow or shot goes over into standing ready. */
    private static final float SETTLE = 4;

    /** A step of the game's own legs, so that feet and ground go together. */
    private static final float STEP = 0.6662F / Mth.TWO_PI;

    private static final Map<LivingEntity, State> STATES = new WeakHashMap<>();

    private Motion() {}

    /** What is remembered of a mob between two pictures. Times are its age in ticks. */
    private static final class State {
        private float seen = Float.NaN;
        private float ready;
        private float aims;
        private float loads;
        private float sits;
        private float struck = Float.NEGATIVE_INFINITY;
        private int blows;
        private boolean loaded;
        private float shot = Float.NEGATIVE_INFINITY;
    }

    private enum Doing {
        NOTHING,
        READY,
        LOADS,
        AIMS,
        CHEERS,
        DANCES,
        ADMIRES
    }

    private static Doing doing(Mob mob, boolean crossbow, boolean loaded) {
        if (mob instanceof AbstractPiglin piglin) {
            return switch (piglin.getArmPose()) {
                case DANCING -> Doing.DANCES;
                case ADMIRING_ITEM -> Doing.ADMIRES;
                case ATTACKING_WITH_MELEE_WEAPON -> Doing.READY;
                case CROSSBOW_CHARGE -> Doing.LOADS;
                case CROSSBOW_HOLD -> Doing.AIMS;
                case DEFAULT -> Doing.NOTHING;
            };
        }
        if (mob instanceof AbstractIllager illager) {
            return switch (illager.getArmPose()) {
                case CELEBRATING -> Doing.CHEERS;
                case ATTACKING -> Doing.READY;
                case CROSSBOW_CHARGE -> Doing.LOADS;
                // A pillager holds it up at all times. One with nobody to shoot at lowers it.
                case CROSSBOW_HOLD -> loaded ? Doing.AIMS : Doing.NOTHING;
                default -> Doing.NOTHING;
            };
        }
        return mob.isAggressive() ? crossbow ? Doing.AIMS : Doing.READY : Doing.NOTHING;
    }

    /**
     * @param walked how far the game's legs have walked
     * @param speed how fast, from 0 to about 1
     * @param age in ticks, with the part of the next
     */
    public static Stance of(Mob mob, float walked, float speed, float age, boolean sitting) {
        State state = STATES.computeIfAbsent(mob, any -> new State());
        ItemStack weapon = mob.getMainHandItem();
        boolean crossbow = weapon.getItem() instanceof CrossbowItem;
        boolean loaded = crossbow && CrossbowItem.isCharged(weapon);
        Doing doing = doing(mob, crossbow, loaded);
        remember(mob, state, doing, loaded, sitting, age);

        Stance stance = new Stance();
        String style = crossbow ? "marksman" : weapon.isEmpty() ? "" : "guard";
        // Not all in step.
        float own = age + mob.getId() * 37 % 200;
        Clips.get(style.isEmpty() ? "stand" : style + "_stand").onto(stance, own, 1);
        // Walking takes the legs, and of the arms what the weapon leaves free.
        float walks = Mth.clamp(speed * 1.6F, 0, 1) * (1 - state.sits);
        Clips.get("walk").onto(stance, walked * STEP, walks, style.isEmpty() ? walks : walks / 4);
        float feet = 1 - walks;
        if (crossbow) {
            // Who aims while walking keeps the legs of the walk.
            ready(stance, "marksman_aim", own, state.aims, feet);
            float draw =
                    mob.isUsingItem()
                            ? (mob.getTicksUsingItem() + age - mob.tickCount)
                                    / Math.max(1, CrossbowItem.getChargeDuration(weapon, mob))
                            : 1;
            ready(stance, "marksman_load", Mth.clamp(draw, 0, 1), state.loads, feet);
            once(stance, "marksman_shot", age - state.shot, feet);
        } else {
            ready(stance, "guard_ready", own, state.ready, feet);
            String blow = state.blows % 2 == 1 ? "guard_strike_down" : "guard_strike_across";
            once(stance, blow, age - state.struck, feet);
        }
        // Bring the horn up in the main hand with the existing offhand pose.
        if (mob.getUseItem().is(Items.GOAT_HORN)) {
            stance.mirror();
            Clips.get("admire").onto(stance, own, Mth.clamp(mob.getTicksUsingItem() * EASE, 0, 1));
            stance.mirror();
        }
        switch (doing) {
            case CHEERS -> Clips.get("cheer").onto(stance, own, 1);
            case DANCES -> Clips.get("dance").onto(stance, own, 1);
            case ADMIRES -> Clips.get("admire").onto(stance, own, 1);
            default -> {}
        }
        Clips.get("sit").onto(stance, 0, state.sits, 0);
        if (mob.getMainArm() == HumanoidArm.LEFT) {
            stance.mirror();
        }
        return stance;
    }

    private static void ready(Stance stance, String clip, float time, float weight, float feet) {
        legs(stance, Clips.get(clip), time, weight, weight * feet);
    }

    private static void once(Stance stance, String name, float time, float feet) {
        Clip clip = Clips.get(name);
        if (time < 0 || time >= clip.length()) {
            return;
        }
        float weight = Math.min(1, (clip.length() - time) / SETTLE);
        legs(stance, clip, time, weight, weight * feet);
    }

    /** The legs have a weight of their own, as somebody may fight while walking. */
    private static void legs(Stance stance, Clip clip, float time, float weight, float feet) {
        int first = Stance.FIRST[Stance.Channel.RIGHT_LEG.ordinal()];
        float[] before = stance.angles.clone();
        clip.onto(stance, time, weight);
        float part = weight <= 0 ? 0 : feet / weight;
        for (int i = first; i < Stance.SIZE; i++) {
            stance.angles[i] = before[i] + (stance.angles[i] - before[i]) * part;
        }
    }

    private static void remember(
            Mob mob, State state, Doing doing, boolean loaded, boolean sitting, float age) {
        // The first picture shows it as it is, and so does one after a long time out of sight.
        float passed = age - state.seen;
        float step = passed >= 0 && passed < 20 ? passed * EASE : 1;
        // In the inventory and in a second view it is drawn more than once at the same age.
        state.seen = age;
        state.ready = ease(state.ready, doing == Doing.READY, step);
        state.aims = ease(state.aims, doing == Doing.AIMS, step);
        state.loads = ease(state.loads, doing == Doing.LOADS, step);
        state.sits = ease(state.sits, sitting, 1);
        if (mob.swinging) {
            float began = mob.tickCount - Math.max(0, mob.swingTime);
            // While a swing runs, its beginning stays the same.
            if (Math.abs(began - state.struck) > 2) {
                state.struck = began;
                state.blows++;
            }
        }
        if (state.loaded && !loaded) {
            state.shot = age;
        }
        state.loaded = loaded;
    }

    private static float ease(float now, boolean wanted, float step) {
        return Mth.approach(now, wanted ? 1 : 0, step);
    }
}
