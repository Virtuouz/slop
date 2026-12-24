package io.github.virtuouz.slop.mobaffixes.behavior;

import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.mixin.CreeperAccessor;
import io.github.virtuouz.slop.mobaffixes.mob.MobLooks;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.util.List;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * The creeper's lesser abilities (#14), smaller and quieter forms of the moves in {@link
 * CataclysmMoves}. See {@link Ability} for how to add one.
 */
final class CreeperAbilities {
    /** How large their particles are and how loud they are, next to the boss's. */
    private static final double SIZE = 0.6;

    private CreeperAbilities() {}

    static List<Ability> list() {
        return List.of(
                Ability.active(Tier.IRON, "creeper", new CinderSpit(), 1, 10)
                        .value("damage", 4)
                        .value("min_range", 5)
                        .value("range", 14)
                        .value("flight_seconds", 1.2)
                        .value("zone_radius", 1)
                        .value("zone_seconds", 3)
                        .value("zone_damage", 0.35)
                        .value("fire_seconds", 1)
                        .testedAt(8)
                        .build(),
                Ability.active(Tier.IRON, "creeper", new CinderDash(), 1.5, 12)
                        .value("damage", 4)
                        .value("min_range", 5)
                        .value("max_range", 9)
                        .value("fire_seconds", 1)
                        .testedAt(7)
                        // Its fuse is lit where it lands, too short to get away from if Unstable.
                        .clashes("unstable")
                        .build(),
                Ability.active(Tier.DIAMOND, "creeper", new LesserFissure(), 1.5, 14)
                        .value("damage", 6)
                        .value("min_range", 3)
                        .value("range", 8)
                        .value("radius", 1.1)
                        // With the hit's own knock this stays below a height that hurts to fall
                        // from.
                        .value("lift", 0.3)
                        .build(),
                Ability.passive(Tier.DIAMOND, "creeper", SecondFuse.ID, new SecondFuse())
                        .value("health", 0.3)
                        .value("burnt_out_seconds", 4)
                        .value("damage_multiplier", 1.5)
                        .build());
    }

    /** The fire behind its ribs. */
    private static Vec3 core(Mob mob) {
        double scale = mob.getScale();
        return Aim.point(mob, 0.25 * scale, 0.9 * scale, 0);
    }

    /** Its hanging jaw. A wall in between stops it there. */
    private static Vec3 mouth(Mob mob) {
        double scale = mob.getScale();
        return Aim.stop(mob, core(mob), Aim.point(mob, 0.5 * scale, 1.35 * scale, 0));
    }

    /** One slow ember glob, which leaves a small burning pool. */
    private static final class CinderSpit extends Move {
        private static final int LOCK_TICKS = 10;

        private CinderSpit() {
            super("cinder_spit", 12);
        }

        @Override
        boolean suits(Mob mob, LivingEntity target, Values values) {
            double distance = AreaAttacks.fromBody(mob, target);
            return distance >= values.get("cinder_spit_min_range")
                    && distance <= values.get("cinder_spit_range");
        }

        @Override
        void begin(Attack attack) {
            // Without a target, such as from the command, it spits ahead.
            Vec3 at =
                    attack.target == null
                            ? attack.mob.position().add(attack.aim.scale(8))
                            : attack.spot;
            attack.spot = Aim.ground(attack.mob, at);
            attack.mob.playSound(SoundEvents.LAVA_AMBIENT, 1.5F, 0.8F);
            attack.mob.playSound(SoundEvents.CREEPER_HURT, 1, 0.6F);
        }

        @Override
        void warn(Attack attack, int tick) {
            if (tick <= attack.windUp - LOCK_TICKS && attack.reachable()) {
                attack.spot = Aim.ground(attack.mob, attack.target.position());
            }
            ServerLevel level = attack.level();
            CataclysmMoves.suck(level, mouth(attack.mob), 0.9, 2);
            if (tick % 4 == 1) {
                Vec3 at = attack.spot.add(0, 0.15, 0);
                double radius = attack.get("zone_radius");
                Fx.ring(level, ParticleTypes.SMALL_FLAME, at, radius, 10, 0);
                Fx.dot(level, Fx.EMBER.dust(1.2), at);
                Fx.ring(level, Fx.EMBER.dust(1), at, radius, 10, 0.31);
                Fx.sound(level, attack.mob.position(), SoundEvents.LAVA_POP, 1.5, 0.7);
            }
        }

        @Override
        void strike(Attack attack) {
            // The pool doesn't set anyone alight: burning on top of it would be too much for
            // an Iron ability.
            CataclysmMoves.EmberSpit.lob(attack, mouth(attack.mob), attack.spot, 0, SIZE);
        }
    }

    /** A short leap at a marked spot. Its own fuse lights where it lands. */
    private static final class CinderDash extends Move {
        private static final int LOCK_TICKS = 8;
        private static final int FLIGHT_TICKS = 13;

        private CinderDash() {
            super("cinder_dash", FLIGHT_TICKS + 4);
        }

        @Override
        boolean suits(Mob mob, LivingEntity target, Values values) {
            double distance = AreaAttacks.fromBody(mob, target);
            return mob.onGround()
                    && distance >= values.get("cinder_dash_min_range")
                    && distance <= values.get("cinder_dash_max_range");
        }

        @Override
        void begin(Attack attack) {
            attack.mob.playSound(SoundEvents.BLAZE_AMBIENT, 1.2F, 0.8F);
        }

        @Override
        void warn(Attack attack, int tick) {
            if (tick <= attack.windUp - LOCK_TICKS && attack.reachable()) {
                attack.spot = attack.target.position();
            }
            ServerLevel level = attack.level();
            if (tick % 4 == 1) {
                AreaAttacks.ring(level, attack.spot, ParticleTypes.SMALL_FLAME, 1.1, 12);
                Vec3 at = attack.spot.add(0, 0.15, 0);
                Fx.star(level, Fx.EMBER.dust(0.8), at, 0.9, 3, 1, 0.4, tick * 0.1);
                Fx.debris(level, attack.mob.position(), 4, 0.4);
            }
            CataclysmMoves.suck(level, core(attack.mob), 1.4, 2);
        }

        @Override
        void strike(Attack attack) {
            Mob mob = attack.mob;
            CataclysmMoves.Lunge.leap(mob, attack.spot);
            mob.playSound(SoundEvents.BLAZE_SHOOT, 1.2F, 0.9F);
            CataclysmMoves.burst(attack.level(), mob.position().add(0, 0.3, 0), SIZE);
            Spells.cast(mob, new CataclysmMoves.Smoulder(attack.level(), attack.spots));
        }

        @Override
        void follow(Attack attack, int tick) {
            if (tick > FLIGHT_TICKS) {
                return;
            }
            Creeper creeper = (Creeper) attack.mob;
            ServerLevel level = attack.level();
            Vec3 middle = creeper.position().add(0, 0.8, 0);
            Fx.burst(level, ParticleTypes.FLAME, middle, 4, 0.2, 0.02);
            Fx.burst(level, ParticleTypes.SMOKE, middle, 3, 0.2, 0);
            attack.spots.add(Aim.ground(creeper, creeper.position()));
            for (LivingEntity victim : Foes.in(creeper, creeper.getBoundingBox().inflate(0.4))) {
                if (attack.hurt.add(victim)
                        && Foes.hurt(creeper, victim, attack.get("damage"), true)) {
                    Foes.push(victim, creeper.position(), 0.5, 0.2);
                    victim.igniteForSeconds((float) attack.get("fire_seconds"));
                }
            }
            if (tick == FLIGHT_TICKS) {
                CataclysmMoves.burst(level, creeper.position().add(0, 0.3, 0), SIZE);
                Fx.shockwave(
                        level, ParticleTypes.FLAME, creeper.position().add(0, 0.2, 0), 14, 0.18);
                Fx.sound(level, creeper.position(), SoundEvents.GENERIC_EXPLODE.value(), SIZE, 1);
                // The normal fuse, which the game puts out again if the player gets away.
                creeper.setSwellDir(1);
            }
        }
    }

    /** One straight crack that starts at its feet. It never forks. */
    private static final class LesserFissure extends Move {
        private static final int LOCK_TICKS = 10;

        private LesserFissure() {
            super("lesser_fissure", 16);
        }

        @Override
        boolean suits(Mob mob, LivingEntity target, Values values) {
            double distance = AreaAttacks.fromBody(mob, target);
            return mob.onGround()
                    && distance >= values.get("lesser_fissure_min_range")
                    && distance <= values.get("lesser_fissure_range");
        }

        @Override
        boolean facesTarget(Attack attack, int tick) {
            return tick <= attack.windUp - LOCK_TICKS;
        }

        /** Where the first spot is: just past the edge of its body. */
        private static double first(Mob mob) {
            return mob.getBbWidth() / 2 + 0.5;
        }

        private static void trace(Attack attack, Vec3 toward) {
            Mob mob = attack.mob;
            attack.spot = mob.position();
            attack.spots.clear();
            CataclysmMoves.Fissure.crack(
                    attack,
                    toward.multiply(1, 0, 1).normalize(),
                    first(mob),
                    mob.getBbWidth() / 2 + attack.get("range"));
        }

        @Override
        int recovery(Attack attack) {
            // Long enough for the crack to reach its end.
            return Math.max(super.recovery(attack), (int) attack.get("range") + 1);
        }

        @Override
        void begin(Attack attack) {
            trace(attack, attack.aim);
            attack.mob.playSound(SoundEvents.RAVAGER_ATTACK, 1.2F, 0.8F);
            attack.mob.playSound(SoundEvents.RESPAWN_ANCHOR_CHARGE, 1.2F, 1);
        }

        @Override
        void warn(Attack attack, int tick) {
            if (tick <= attack.windUp - LOCK_TICKS && attack.reachable()) {
                trace(attack, attack.target.position().subtract(attack.mob.position()));
            }
            CataclysmMoves.suck(attack.level(), attack.mob.position().add(0, 0.2, 0), 1.1, 1);
            if (tick % 4 == 1) {
                CataclysmMoves.Fissure.showCrack(attack, tick, SIZE);
            }
        }

        @Override
        void strike(Attack attack) {
            ServerLevel level = attack.level();
            Vec3 foot = attack.mob.position();
            Fx.shockwave(level, ParticleTypes.SMOKE, foot.add(0, 0.2, 0), 16, 0.2);
            Fx.debris(level, foot, 20, 0.6);
            Fx.sound(level, foot, SoundEvents.MACE_SMASH_GROUND, 1.5, 0.7);
            Spells.cast(attack.mob, new CataclysmMoves.Smoulder(level, List.copyOf(attack.spots)));
            follow(attack, 0);
        }

        @Override
        void follow(Attack attack, int tick) {
            CataclysmMoves.Fissure.erupt(attack, tick, first(attack.mob), SIZE);
        }
    }

    /**
     * Survives its first blast and stands burnt out, where it takes more damage. The marks: the
     * saved {@link Tally} {@code second_fuse_used}, and {@link #isBurntOut}.
     */
    static final class SecondFuse implements Behavior {
        static final String ID = "second_fuse";
        static final String USED = "second_fuse_used";

        /**
         * The game time its burnout ends. Not saved: it is over in a few seconds. In a class of its
         * own, because the mod's ID helper must not run while the ability lists load.
         */
        private static final class BurntOut {
            private static final AttachmentType<Long> UNTIL =
                    AttachmentRegistry.create(SlopMobAffixes.id("second_fuse_burnt_out_until"));
        }

        /** Its fire is spent after the first blast, for a few seconds. */
        static boolean isBurntOut(Mob mob) {
            Long until = mob.getAttached(BurntOut.UNTIL);
            return until != null && mob.level().getGameTime() < until;
        }

        @Override
        public boolean replaceBlast(Creeper creeper, Values values) {
            if (Tally.get(creeper, USED) > 0) {
                return false;
            }
            Tally.add(creeper, USED);
            // For its look: what closed over the fire is gone for good.
            MobLooks.mark(creeper, USED, true);
            int ticks = values.ticks("burnt_out_seconds");
            // Before the blast, so that Thorns armor can't kill it with its old health.
            creeper.setHealth((float) (creeper.getMaxHealth() * values.get("health")));
            putOut(creeper);
            AbilityMoves.hold(creeper, ticks);
            creeper.setAttached(BurntOut.UNTIL, creeper.level().getGameTime() + ticks);
            // For its look to show.
            MobLooks.mark(creeper, "burnt_out", true);
            // The blast the game would have made.
            float power =
                    ((CreeperAccessor) creeper).slop_mob_affixes$getExplosionRadius()
                            * (creeper.isPowered() ? 2 : 1);
            creeper.level()
                    .explode(
                            creeper,
                            creeper.getX(),
                            creeper.getY(),
                            creeper.getZ(),
                            power,
                            Level.ExplosionInteraction.MOB);
            Behaviors.forEach(creeper, (behavior, other) -> behavior.onBlast(creeper, other));
            ServerLevel level = (ServerLevel) creeper.level();
            Vec3 core = core(creeper);
            Fx.sound(level, core, SoundEvents.FIRE_EXTINGUISH, 1.5, 0.6);
            Fx.sound(level, core, SoundEvents.BEACON_DEACTIVATE, 1.2, 0.8);
            Fx.burst(level, ParticleTypes.LARGE_SMOKE, core, 20, 0.3, 0.05);
            return true;
        }

        @Override
        public void tick(Mob mob, Values values) {
            // Marks aren't saved, so after loading it is set again.
            if (!MobLooks.isMarked(mob, USED) && Tally.get(mob, USED) > 0) {
                MobLooks.mark(mob, USED, true);
            }
            Long until = mob.getAttached(BurntOut.UNTIL);
            if (until == null || !(mob instanceof Creeper creeper)) {
                return;
            }
            long left = until - mob.level().getGameTime();
            if (left <= 0) {
                mob.removeAttached(BurntOut.UNTIL);
                MobLooks.mark(mob, "burnt_out", false);
                return;
            }
            // Flint and steel does nothing until it has its fire back.
            putOut(creeper);
            ServerLevel level = (ServerLevel) mob.level();
            Vec3 core = core(mob);
            if (left % 3 == 0) {
                Fx.column(level, ParticleTypes.LARGE_SMOKE, core, 0.8, 0.3, 2, 0.01);
                Fx.burst(level, ParticleTypes.ASH, core, 7, 0.5, 0);
                // Cold, dead coals where the fire was.
                Fx.burst(level, Fx.EMBER.shade(1), core, 3, 0.2, 0);
            }
            if (left % 16 == 8) {
                Fx.sound(level, core, SoundEvents.LAVA_EXTINGUISH, SIZE, 0.7);
                Fx.sound(level, core, SoundEvents.CREEPER_HURT, SIZE, 0.5);
            }
            if (left == 10) {
                // The core catches again: get clear.
                Fx.sound(level, core, SoundEvents.RESPAWN_ANCHOR_CHARGE, 1.2, 1);
            }
            if (left < 10) {
                CataclysmMoves.suck(level, core, 1.2, 2);
            }
        }

        @Override
        public double incomingDamageMultiplier(Mob mob, DamageSource source, Values values) {
            return isBurntOut(mob) ? values.get("damage_multiplier") : 1;
        }

        private static void putOut(Creeper creeper) {
            CreeperAccessor fuse = (CreeperAccessor) creeper;
            fuse.slop_mob_affixes$setSwell(0);
            fuse.slop_mob_affixes$setOldSwell(0);
            creeper.setSwellDir(-1);
            creeper.getEntityData().set(CreeperAccessor.slop_mob_affixes$ignitedData(), false);
        }
    }
}
