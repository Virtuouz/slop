package io.github.virtuouz.slop.mobaffixes.behavior;

import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

/**
 * Lesser abilities that only tests have, two for each tier, all of the endermite. It sits in the
 * engine's package to reach it. What they do is written down for each mob.
 */
public final class TestAbilities {
    private static final Map<Mob, List<Event>> SEEN = new WeakHashMap<>();
    private static final int HELD_TICKS = 80;

    /** What happened, and the game time it did. */
    public record Event(String what, long time) {}

    static {
        // The cooldowns of the first two outlast a use and the pause, so they have to take turns.
        Abilities.add(
                Ability.active(Tier.IRON, "endermite", new Poke("test_jab", 4), 1, 6)
                        .value("damage", 4)
                        .value("range", 12)
                        .testedAt(3)
                        .build());
        Abilities.add(
                Ability.active(Tier.IRON, "endermite", new Poke("test_burst", 2), 0.5, 6)
                        .value("damage", 3)
                        .value("range", 12)
                        .build());
        Abilities.add(
                Ability.active(Tier.DIAMOND, "endermite", new Poke("test_quake", 4), 1.5, 10)
                        .value("damage", 6)
                        .value("range", 12)
                        .build());
        Abilities.add(
                Ability.passive(Tier.DIAMOND, "endermite", "test_ward", new Ward())
                        .value("bite_multiplier", 2)
                        .build());
    }

    private TestAbilities() {}

    /** Loading the class adds them. */
    public static void register() {}

    public static List<Event> seen(Mob mob) {
        return SEEN.computeIfAbsent(mob, ignored -> new ArrayList<>());
    }

    public static boolean isHeld(Mob mob) {
        return AbilityMoves.isHeld(mob);
    }

    private static void note(Mob mob, String what) {
        seen(mob).add(new Event(what, mob.level().getGameTime()));
    }

    /** Hurts its target from anywhere in range. */
    private static final class Poke extends Move {
        private Poke(String name, int recovery) {
            super(name, recovery);
        }

        @Override
        boolean suits(Mob mob, LivingEntity target, Values values) {
            return mob.distanceTo(target) <= values.get(name() + "_range");
        }

        @Override
        void begin(Attack attack) {
            note(attack.mob, "begin " + name());
        }

        @Override
        void strike(Attack attack) {
            note(attack.mob, "strike " + name());
            if (attack.reachable()) {
                Foes.hurt(attack.mob, attack.target, attack.get("damage"), true);
            }
        }

        @Override
        void end(Attack attack) {
            note(attack.mob, "end " + name());
        }
    }

    /** Survives once, held for a while, and bites the slowed harder. */
    private static final class Ward implements Behavior {
        @Override
        public boolean preventDeath(Mob mob, DamageSource source, Values values) {
            if (Tally.add(mob, "test_ward") > 1) {
                return false;
            }
            mob.setHealth(5);
            AbilityMoves.hold(mob, HELD_TICKS);
            return true;
        }

        @Override
        public void onHurt(Mob mob, DamageSource source, float damage, Values values) {
            note(mob, "hurt " + Math.round(damage));
        }

        @Override
        public void onSplash(Mob mob, LivingEntity victim, Values values) {
            note(mob, "splash");
        }

        @Override
        public double outgoingDamageMultiplier(
                Mob mob, LivingEntity victim, DamageSource source, Values values) {
            return victim.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)
                    ? values.get("bite_multiplier")
                    : 1;
        }
    }
}
