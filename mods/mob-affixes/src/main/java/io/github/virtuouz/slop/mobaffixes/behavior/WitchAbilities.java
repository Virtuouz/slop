package io.github.virtuouz.slop.mobaffixes.behavior;

import io.github.virtuouz.slop.mobaffixes.mob.MobLooks;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.phys.Vec3;

/**
 * The witch's lesser abilities (#19), smaller and quieter forms of what {@link HexmotherMoves}
 * does. See {@link Ability} for how to add one.
 */
final class WitchAbilities {
    /** How large their particles are and how loud they are, next to the boss's. */
    private static final double SIZE = 0.6;

    // Any thinner and the tether is lost against the ground.
    private static final double CORD = 0.85;

    private WitchAbilities() {}

    static List<Ability> list() {
        return List.of(
                Ability.passive(Tier.IRON, "witch", "curse_touch", new CurseTouch())
                        .value("curse_max", 2)
                        .value("curse_mark_seconds", 8)
                        .value("curse_damage_per_mark", 0.15)
                        .build(),
                Ability.active(Tier.IRON, "witch", new LesserHex(), 1.5, 12)
                        .value("damage", 3)
                        .value("range", 12)
                        .value("radius", 2.5)
                        .value("effect_seconds", 4)
                        .build(),
                Ability.active(Tier.DIAMOND, "witch", new LanternThread(), 1.5, 16)
                        .value("damage", 1.5)
                        .value("range", 8)
                        .value("seconds", 2)
                        .value("interval_seconds", 0.5)
                        .value("curse_max", 3)
                        .value("curse_mark_seconds", 8)
                        .value("curse_damage_per_mark", 0.15)
                        .with(new Runes("lantern_thread_"))
                        .build(),
                Ability.active(Tier.DIAMOND, "witch", new AshStep(), 0.5, 10)
                        .value("range", 3)
                        .value("distance", 5)
                        .harmless()
                        // Two ways of slipping off would leave no time to strike her.
                        .clashes("blinking")
                        .keepsTarget()
                        .build());
    }

    /** Runes circle those who carry her curses. */
    private static class Runes implements Behavior {
        private static final double RANGE = 20;
        private final String prefix;

        private Runes(String prefix) {
            this.prefix = prefix;
        }

        @Override
        public void tick(Mob mob, Values values) {
            ServerLevel level = (ServerLevel) mob.level();
            if (level.getGameTime() % HexmotherMoves.Curse.SHOW_TICKS != 0) {
                return;
            }
            int most = values.whole(prefix + "curse_max");
            int each = values.ticks(prefix + "curse_mark_seconds");
            for (LivingEntity victim : Foes.in(mob, mob.getBoundingBox().inflate(RANGE))) {
                int marks = HexmotherMoves.Curse.marks(victim, most, each);
                if (marks > 0) {
                    HexmotherMoves.Curse.runes(level, victim, marks, most);
                }
            }
        }
    }

    /** Her thrown potions lay a curse too, and the cursed take more from her. */
    private static final class CurseTouch extends Runes {
        private CurseTouch() {
            super("");
        }

        @Override
        public void tick(Mob mob, Values values) {
            super.tick(mob, values);
            // Lights the skulls on her look.
            MobLooks.mark(mob, "curse_touch", true);
            ServerLevel level = (ServerLevel) mob.level();
            // Her potions trail green, to show that these ones curse.
            for (ThrownPotion potion :
                    level.getEntitiesOfClass(
                            ThrownPotion.class,
                            mob.getBoundingBox().inflate(16),
                            thrown -> thrown.getOwner() == mob)) {
                Vec3 at = potion.position();
                Fx.burst(level, Fx.TOXIC.dust(1.3), at, 3, 0.1, 0);
                Fx.dot(level, ParticleTypes.WITCH, at);
                if (potion.tickCount == 1) {
                    Fx.sound(level, at, SoundEvents.AMETHYST_BLOCK_CHIME, 1.2, 0.6);
                }
            }
        }

        @Override
        public void onSplash(Mob mob, LivingEntity victim, Values values) {
            // Her potions also heal raiders, and one already in the air outlives her.
            if (mob.isAlive() && Foes.isFoe(mob, victim) && !(victim instanceof Raider)) {
                HexmotherMoves.Curse.add(
                        mob,
                        victim,
                        values.whole("curse_max"),
                        values.ticks("curse_mark_seconds"),
                        SIZE);
            }
        }

        @Override
        public double outgoingDamageMultiplier(
                Mob mob, LivingEntity victim, DamageSource source, Values values) {
            int marks =
                    HexmotherMoves.Curse.marks(
                            victim, values.whole("curse_max"), values.ticks("curse_mark_seconds"));
            return 1 + marks * values.get("curse_damage_per_mark");
        }
    }

    /** One small marked circle that weakens. */
    private static final class LesserHex extends Move {
        // Longer than it takes to walk out from the middle.
        private static final int LOCK_TICKS = 20;
        private static final double HEIGHT = 3;

        private LesserHex() {
            super("lesser_hex", 12);
        }

        @Override
        boolean suits(Mob mob, LivingEntity target, Values values) {
            return AreaAttacks.fromBody(mob, target) <= values.get("lesser_hex_range");
        }

        private static void mark(Attack attack) {
            if (attack.reachable()) {
                attack.spot = attack.target.position();
            }
            attack.spot = Aim.ground(attack.mob, attack.spot);
        }

        @Override
        void begin(Attack attack) {
            mark(attack);
            Fx.sound(attack.level(), attack.spot, SoundEvents.EVOKER_PREPARE_WOLOLO, 1.2, 0.7);
            attack.mob.playSound(SoundEvents.WITCH_AMBIENT, 1.2F, 0.6F);
        }

        @Override
        void warn(Attack attack, int tick) {
            if (tick <= attack.windUp - LOCK_TICKS) {
                mark(attack);
            }
            ServerLevel level = attack.level();
            double radius = attack.get("radius");
            Mob mob = attack.mob;
            // A wisp of light circles over her.
            Vec3 over = mob.position().add(0, mob.getBbHeight() + 0.6, 0);
            if (tick % 2 == 0) {
                Fx.dot(level, Fx.TOXIC.dust(0.8), Fx.around(over, 0.5, tick * 0.5));
            }
            if (tick % 4 == 1) {
                double turn = tick * 0.06;
                Vec3 mark = attack.spot.add(0, 0.15, 0);
                Fx.ring(level, Fx.TOXIC.dust(1.1), mark, radius, (int) (radius * 7), turn);
                Fx.star(level, HexmotherMoves.WEAK.dust(0.8), mark, radius, 3, 1, 0.6, turn);
                Fx.burst(level, ParticleTypes.WITCH, mark, 2, radius / 2, 0);
            }
            if (tick % 8 == 0) {
                Fx.sound(
                        level,
                        attack.spot,
                        SoundEvents.AMETHYST_BLOCK_CHIME,
                        1.2,
                        0.6 + (double) tick / attack.windUp);
            }
        }

        @Override
        void strike(Attack attack) {
            ServerLevel level = attack.level();
            Mob mob = attack.mob;
            double radius = attack.get("radius");
            Vec3 spot = attack.spot;
            Fx.sound(level, spot, SoundEvents.ILLUSIONER_CAST_SPELL, 1.2, 0.7);
            Fx.column(level, HexmotherMoves.WEAK.fading(1.6), spot, 2, radius, 30, 0);
            Fx.ring(level, Fx.TOXIC.fading(1.3), spot.add(0, 0.3, 0), radius, 20, 0);
            Fx.burst(level, ParticleTypes.WITCH, spot.add(0, 0.8, 0), 18, radius / 2, 0);
            for (LivingEntity victim : Foes.within(mob, spot, radius, HEIGHT)) {
                if (Foes.hurt(mob, victim, attack.get("damage"), true)) {
                    Effects.give(
                            victim, MobEffects.WEAKNESS, attack.ticks("effect_seconds"), 1, mob);
                }
            }
        }
    }

    /**
     * The boss's tether, shorter and without the healing. It can't be sidestepped: only getting out
     * of its reach or out of her sight breaks it.
     */
    private static final class LanternThread extends Move {
        private static final int TAIL = 12;

        private LanternThread() {
            super("lantern_thread", TAIL);
        }

        /** By her raised hand. */
        private static Vec3 hand(Mob mob) {
            return HexmotherMoves.reach(
                    mob, mob.getBbWidth() / 2 + 0.3, mob.getBbHeight() * 0.75, 0.1);
        }

        private static boolean reaches(Attack attack) {
            return attack.reachable()
                    && AreaAttacks.fromBody(attack.mob, attack.target) <= attack.get("range")
                    && attack.mob.hasLineOfSight(attack.target);
        }

        /** Once it snaps, the spots hold the tick it did, to end the move from there. */
        private static boolean latched(Attack attack) {
            return attack.hurt.contains(attack.target) && attack.spots.isEmpty();
        }

        @Override
        boolean suits(Mob mob, LivingEntity target, Values values) {
            // Not at the very edge of its reach, where one step would break it.
            return AreaAttacks.fromBody(mob, target) <= values.get("lantern_thread_range") * 0.8;
        }

        @Override
        void begin(Attack attack) {
            attack.mob.playSound(SoundEvents.BEACON_ACTIVATE, 1.2F, 0.7F);
            attack.mob.playSound(SoundEvents.WITCH_AMBIENT, 1.2F, 0.6F);
        }

        @Override
        void warn(Attack attack, int tick) {
            ServerLevel level = attack.level();
            Vec3 hand = hand(attack.mob);
            Fx.gather(level, ParticleTypes.SNEEZE, hand, 0.9, 2);
            Fx.burst(level, Fx.TOXIC.dust(0.4 + 1.1 * tick / attack.windUp), hand, 2, 0.08, 0);
            if (tick % 3 == 1 && reaches(attack)) {
                // A thread feels for the victim, and a ring closes around their feet.
                Vec3 feet = attack.target.position().add(0, 0.15, 0);
                Fx.line(level, Fx.TOXIC.dust(0.4), hand, attack.target.getEyePosition(), 0.8);
                double closing = 1.8 - 1.2 * tick / attack.windUp;
                Fx.ring(level, Fx.TOXIC.dust(0.8), feet, closing, 12, tick * 0.2);
            }
            if (tick == attack.windUp - 10) {
                attack.mob.playSound(SoundEvents.WARDEN_SONIC_CHARGE, 1.2F, 1.1F);
            }
        }

        @Override
        void strike(Attack attack) {
            if (!reaches(attack)) {
                snap(attack, 0);
                return;
            }
            attack.hurt.add(attack.target);
            attack.mob.playSound(SoundEvents.ELDER_GUARDIAN_CURSE, 0.8F, 1.7F);
            drain(attack);
            HexmotherMoves.cord(attack.level(), hand(attack.mob), attack.target, 0, CORD);
        }

        @Override
        boolean facesTarget(Attack attack, int tick) {
            return tick < attack.windUp || latched(attack);
        }

        @Override
        int recovery(Attack attack) {
            int held =
                    attack.spots.isEmpty() ? attack.ticks("seconds") : (int) attack.spots.get(0).x;
            return held + TAIL;
        }

        @Override
        void follow(Attack attack, int tick) {
            if (!latched(attack) || tick >= attack.ticks("seconds")) {
                return;
            }
            if (!reaches(attack)) {
                snap(attack, tick);
                return;
            }
            // Any quicker and the hits would fall into the moment after the last one.
            if (tick % Math.max(10, attack.ticks("interval_seconds")) == 0) {
                drain(attack);
            }
            HexmotherMoves.cord(attack.level(), hand(attack.mob), attack.target, tick, CORD);
        }

        private static void snap(Attack attack, int tick) {
            attack.spots.add(new Vec3(tick, 0, 0));
            ServerLevel level = attack.level();
            Vec3 hand = hand(attack.mob);
            Fx.burst(level, ParticleTypes.SMOKE, hand, 8, 0.15, 0.03);
            Fx.burst(level, Fx.TOXIC.fading(1), hand, 10, 0.3, 0);
            Fx.sound(level, hand, SoundEvents.ITEM_BREAK, 1.2, 0.7);
            Fx.sound(level, hand, SoundEvents.FIRE_EXTINGUISH, 0.8, 0.9);
        }

        /** Hurts more for each curse already there, and lays one more. */
        private static void drain(Attack attack) {
            Mob mob = attack.mob;
            LivingEntity victim = attack.target;
            int most = attack.whole("curse_max");
            int each = attack.ticks("curse_mark_seconds");
            int marks = HexmotherMoves.Curse.marks(victim, most, each);
            double worse = 1 + marks * attack.get("curse_damage_per_mark");
            if (!Foes.hurt(mob, victim, attack.get("damage") * worse, false)) {
                return;
            }
            HexmotherMoves.Curse.add(mob, victim, most, each, SIZE);
            ServerLevel level = attack.level();
            Vec3 middle = victim.getBoundingBox().getCenter();
            Fx.burst(level, ParticleTypes.DAMAGE_INDICATOR, middle, 2, 0.2, 0.1);
            Fx.sound(level, middle, SoundEvents.SOUL_ESCAPE.value(), 1.2, 0.8);
        }
    }

    /** The boss's smoke step: shorter, and with no cloud left behind. */
    private static final class AshStep extends Move {
        private AshStep() {
            super("ash_step", 10);
        }

        @Override
        boolean suits(Mob mob, LivingEntity target, Values values) {
            return !mob.isPassenger()
                    && AreaAttacks.fromBody(mob, target) <= values.get("ash_step_range")
                    && HexmotherMoves.away(mob, target.position(), values.get("ash_step_distance"))
                            .isPresent();
        }

        @Override
        void begin(Attack attack) {
            attack.mob.playSound(SoundEvents.FIRE_EXTINGUISH, 1, 0.7F);
        }

        @Override
        void warn(Attack attack, int tick) {
            Mob mob = attack.mob;
            Vec3 foot = mob.position();
            Fx.gather(attack.level(), ParticleTypes.SMOKE, foot.add(0, 0.6, 0), 1.1, 4);
            if (tick % 3 == 1) {
                Fx.ring(
                        attack.level(),
                        HexmotherMoves.SOOT.dust(1),
                        foot.add(0, 0.15, 0),
                        mob.getBbWidth() / 2 + 0.5,
                        12,
                        tick);
            }
        }

        @Override
        void strike(Attack attack) {
            Mob mob = attack.mob;
            // A potion at its lips is the moment to strike her, so she stays for it.
            if (!attack.reachable()
                    || mob.isPassenger()
                    || mob instanceof Witch witch && witch.isDrinkingPotion()) {
                return;
            }
            Optional<Vec3> spot =
                    HexmotherMoves.away(mob, attack.target.position(), attack.get("distance"));
            if (spot.isEmpty()) {
                return;
            }
            Vec3 from = mob.position();
            mob.getNavigation().stop();
            mob.teleportTo(spot.get().x, spot.get().y, spot.get().z);
            mob.lookAt(attack.target, 180, 30);
            mob.setYHeadRot(mob.getYRot());
            mob.setYBodyRot(mob.getYRot());
            puff(attack.level(), from);
            puff(attack.level(), spot.get());
        }

        private static void puff(ServerLevel level, Vec3 foot) {
            Fx.column(level, ParticleTypes.LARGE_SMOKE, foot, 2, 0.8, 18, 0.02);
            Fx.column(level, ParticleTypes.WITCH, foot, 2, 0.8, 8, 0);
            Fx.sound(level, foot, SoundEvents.ILLUSIONER_MIRROR_MOVE, 1.2, 0.8);
        }
    }
}
