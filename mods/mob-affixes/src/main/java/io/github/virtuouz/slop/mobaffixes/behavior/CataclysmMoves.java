package io.github.virtuouz.slop.mobaffixes.behavior;

import io.github.virtuouz.slop.mobaffixes.miniboss.BossPoses;
import io.github.virtuouz.slop.mobaffixes.mixin.CreeperAccessor;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** The Walking Cataclysm: a creeper that survives its own blasts. */
final class CataclysmMoves extends MoveSet {
    static final double SIZE = 1.15;

    private static final Cataclysm CATACLYSM = new Cataclysm();

    CataclysmMoves() {
        super(SIZE, List.of(CATACLYSM, new Lunge(), new Headbutt()));
    }

    @Override
    public void tick(Mob mob, Values values) {
        if (!(mob instanceof Creeper creeper)) {
            return;
        }
        // The creeper's own fuse never runs out, but its flashing shows the warning to players
        // who don't have the mod.
        CreeperAccessor fuse = (CreeperAccessor) creeper;
        fuse.slop_mob_affixes$setSwell(0);
        fuse.slop_mob_affixes$setOldSwell(0);
        if (!isAttacking(creeper)) {
            creeper.setSwellDir(-1);
        }
        if (creeper.isIgnited()) {
            // With flint and steel. While it rests this does nothing.
            creeper.getEntityData().set(CreeperAccessor.slop_mob_affixes$ignitedData(), false);
            tryStart(CATACLYSM, creeper, values);
        }
        super.tick(mob, values);
    }

    @Override
    public boolean replaceBlast(Creeper creeper, Values values) {
        return true; // it only blows up through its move
    }

    /** Damage falls off with distance. The creeper itself is the source, so it isn't hurt. */
    private static void blast(Attack attack, double power, double damage) {
        Mob mob = attack.mob;
        double charge = mob instanceof Creeper creeper && creeper.isPowered() ? 2 : 1;
        // It isn't a melee hit, but it is how this mob attacks, so its hit keywords apply.
        mob.level()
                .explode(
                        mob,
                        null,
                        new ExplosionDamageCalculator() {
                            @Override
                            public float getEntityDamageAmount(Explosion blast, Entity victim) {
                                return super.getEntityDamageAmount(blast, victim) * (float) damage;
                            }
                        },
                        mob.getX(),
                        mob.getY(),
                        mob.getZ(),
                        (float) (power * charge),
                        false,
                        Level.ExplosionInteraction.MOB);
    }

    /** A ring as far out as the blast can hurt. */
    private static void showRadius(Attack attack, double power) {
        double charge = attack.mob instanceof Creeper creeper && creeper.isPowered() ? 2 : 1;
        AreaAttacks.ring(
                attack.level(), attack.mob.position(), ParticleTypes.FLAME, power * charge * 2, 64);
    }

    private static final class Cataclysm extends Move {
        private static final int PULSES = 2;
        // The pulse animation still runs this long after its burst.
        private static final int PULSE_END = 6;

        private Cataclysm() {
            super("cataclysm", 20);
        }

        @Override
        boolean suits(Mob mob, LivingEntity target, Values values) {
            return mob.distanceTo(target) <= values.get("cataclysm_range");
        }

        @Override
        void begin(Attack attack) {
            attack.mob.playSound(SoundEvents.CREEPER_PRIMED, 2, 0.5F);
        }

        @Override
        void warn(Attack attack, int tick) {
            ((Creeper) attack.mob).setSwellDir(1);
            if (tick % 5 == 1) {
                showRadius(attack, attack.get("power"));
            }
        }

        @Override
        void strike(Attack attack) {
            blast(attack, attack.get("power"), 1);
            Creeper creeper = (Creeper) attack.mob;
            creeper.setSwellDir(-1);
            Behaviors.forEach(creeper, (behavior, other) -> behavior.onBlast(creeper, other));
            if (MoveSet.isEnraged(creeper)) {
                attack.hurt.add(creeper); // marks that pulses follow, even if it heals
            }
        }

        private static boolean pulses(Attack attack) {
            return attack.hurt.contains(attack.mob);
        }

        private static int interval(Attack attack) {
            return Math.max(10, attack.values.ticks("pulse_windup_seconds"));
        }

        @Override
        int recovery(Attack attack) {
            return pulses(attack) ? interval(attack) * PULSES + PULSE_END : super.recovery(attack);
        }

        @Override
        void follow(Attack attack, int tick) {
            if (!pulses(attack)) {
                return;
            }
            int interval = interval(attack);
            double power = attack.values.get("pulse_power");
            if (tick % interval == 0) {
                blast(attack, power, attack.values.get("pulse_damage"));
            }
            if (tick >= interval * PULSES) {
                return;
            }
            // The first pulse starts to build one tick after the main blast.
            if (tick == 1 || tick % interval == 0) {
                BossPoses.play(attack.mob, "pulse", tick == 1 ? interval - 1 : interval);
                attack.mob.playSound(SoundEvents.CREEPER_PRIMED, 2, 0.8F);
            }
            ((Creeper) attack.mob).setSwellDir(1);
            if (tick % 5 == 1) {
                showRadius(attack, power);
            }
        }
    }

    /** Leaps at a marked spot and burns whatever it lands on. */
    private static final class Lunge extends Move {
        private static final int LOCK_TICKS = 8;
        private static final int FLIGHT_TICKS = 13;
        private static final double HEIGHT = 0.5;
        // Blocks covered per block a tick of speed, measured for a leap this high. The ground
        // slows its first tick.
        private static final double REACH = 5.5;
        private static final double MAX_SPEED = 2.2;

        private Lunge() {
            super("lunge", 20);
        }

        @Override
        boolean suits(Mob mob, LivingEntity target, Values values) {
            double distance = mob.distanceTo(target);
            return mob.onGround()
                    && distance >= values.get("lunge_min_range")
                    && distance <= values.get("lunge_max_range");
        }

        @Override
        void begin(Attack attack) {
            attack.mob.playSound(SoundEvents.BLAZE_AMBIENT, 2, 0.5F);
        }

        @Override
        void warn(Attack attack, int tick) {
            if (tick <= attack.windUp - LOCK_TICKS && attack.reachable()) {
                attack.spot = attack.target.position();
            }
            if (tick % 4 == 1) {
                AreaAttacks.ring(attack.level(), attack.spot, ParticleTypes.SMALL_FLAME, 1.5, 16);
            }
        }

        @Override
        void strike(Attack attack) {
            Mob mob = attack.mob;
            Vec3 way = attack.spot.subtract(mob.position()).multiply(1, 0, 1);
            double speed = Math.min(way.length() / REACH, MAX_SPEED);
            mob.setDeltaMovement(way.normalize().scale(speed).add(0, HEIGHT, 0));
            mob.hasImpulse = true;
            mob.playSound(SoundEvents.BLAZE_SHOOT, 2, 0.6F);
        }

        @Override
        void follow(Attack attack, int tick) {
            if (tick > FLIGHT_TICKS) {
                return;
            }
            Mob mob = attack.mob;
            ServerLevel level = attack.level();
            level.sendParticles(
                    ParticleTypes.LAVA, mob.getX(), mob.getY(0.5), mob.getZ(), 3, .3, .3, .3, 0);
            for (LivingEntity victim :
                    level.getEntitiesOfClass(
                            LivingEntity.class,
                            mob.getBoundingBox().inflate(0.4),
                            other -> isFoe(attack, other))) {
                if (attack.hurt.add(victim)
                        && AreaAttacks.melee(mob, victim, attack.get("damage"))) {
                    victim.igniteForSeconds((float) attack.get("fire_seconds"));
                }
            }
        }

        /** Players and its target, not the other monsters in its way. */
        private static boolean isFoe(Attack attack, LivingEntity other) {
            return other != attack.mob
                    && Effects.canAffect(other)
                    && (other == attack.target || other instanceof Player);
        }
    }

    private static final class Headbutt extends Move {
        private Headbutt() {
            super("headbutt", 9);
        }

        @Override
        boolean suits(Mob mob, LivingEntity target, Values values) {
            return AreaAttacks.inReach(mob, target, values.get("headbutt_reach"));
        }

        @Override
        void begin(Attack attack) {
            attack.mob.playSound(SoundEvents.CREEPER_HURT, 1.5F, 0.5F);
        }

        @Override
        void strike(Attack attack) {
            attack.mob.playSound(SoundEvents.PLAYER_ATTACK_STRONG, 1.5F, 0.6F);
            if (attack.reachable()
                    && AreaAttacks.inReach(attack.mob, attack.target, attack.get("reach"))
                    && attack.mob.hasLineOfSight(attack.target)) {
                AreaAttacks.melee(attack.mob, attack.target, attack.get("damage"));
            }
        }
    }
}
