package io.github.virtuouz.slop.mobaffixes.behavior;

import io.github.virtuouz.slop.mobaffixes.mob.MobLooks;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.projectile.EvokerFangs;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The evoker's lesser abilities (#20), smaller and quieter forms of what {@link ArchsummonerMoves}
 * does. See {@link Ability} for how to add one.
 */
final class EvokerAbilities {
    /** How large their particles are and how loud they are, next to the boss's. */
    private static final double SIZE = 0.6;

    private static final Fx.Theme BLOOD = Fx.BLOOD;
    private static final Fx.Theme IRON = new Fx.Theme(0x8A4A28, 0x2A2220);

    private EvokerAbilities() {}

    static List<Ability> list() {
        return List.of(
                Ability.active(Tier.IRON, "evoker", new FangCross(), 1.2, 10)
                        .value("damage", 4)
                        .value("length", 6)
                        .with(new CrossBite())
                        .build(),
                Ability.active(Tier.IRON, "evoker", new RustedHalo(), 1, 10)
                        .value("damage", 2)
                        .value("radius", 3)
                        .value("push", 1)
                        .value("lift", 0.35)
                        .testedAt(1.5)
                        .build(),
                Ability.passive(Tier.DIAMOND, "evoker", BloodWard.ID, new BloodWard())
                        .value("damage_multiplier", 0.8)
                        .value("range", 32)
                        // The threads would give away a Phantom one.
                        .clashes("phantom")
                        .build(),
                Ability.active(Tier.DIAMOND, "evoker", new SingleVerdict(), 1.5, 18)
                        .value("damage", 4)
                        .value("range", 10)
                        .value("seconds", 3)
                        .value("turn_degrees", 1)
                        .value("start_degrees", 30)
                        .value("width", 0.6)
                        // A blink would swing the beam somewhere it never warned of.
                        .clashes("blinking")
                        .build());
    }

    private static boolean isNear(Mob mob, LivingEntity target, double reach) {
        return AreaAttacks.gap(mob, target) <= reach && Math.abs(target.getY() - mob.getY()) < 2.5;
    }

    /** Fangs in four straight lines, with room between them. From the boss's rows. */
    private static final class FangCross extends Move {
        private static final String TAG = "slop_fang_cross";
        private static final int LOCK_TICKS = 8;
        private static final double GAP = 1.25;

        private record Fang(Vec3 at, int delay) {}

        private FangCross() {
            super("fang_cross", 14);
        }

        @Override
        boolean suits(Mob mob, LivingEntity target, Values values) {
            return isNear(mob, target, values.get("fang_cross_length") - 1);
        }

        @Override
        void begin(Attack attack) {
            aim(attack);
            Fx.sound(
                    attack.level(),
                    attack.mob.position(),
                    SoundEvents.EVOKER_PREPARE_ATTACK,
                    2 * SIZE,
                    0.8);
        }

        /** One line at the target, the other three at right angles to it. */
        private static void aim(Attack attack) {
            Vec3 way =
                    attack.reachable()
                            ? attack.target.position().subtract(attack.mob.position())
                            : attack.aim;
            way = way.multiply(1, 0, 1).normalize();
            attack.aim =
                    way.lengthSqr() < 0.5
                            ? Vec3.directionFromRotation(0, attack.mob.getYRot())
                            : way;
        }

        /** Where the bites will come, outward from its body and up to any wall. */
        private static List<Fang> fangs(Attack attack) {
            Mob mob = attack.mob;
            double edge = mob.getBbWidth() / 2;
            Vec3 heart = mob.position().add(0, 0.5, 0);
            List<Fang> fangs = new ArrayList<>();
            for (int line = 0; line < 4; line++) {
                Vec3 along = Aim.fan(attack.aim, line * 90);
                Vec3 end = heart.add(along.scale(edge + attack.get("length")));
                double open = Aim.stop(mob, heart, end).distanceTo(heart);
                for (int i = 0; 0.5 + i * GAP < attack.get("length"); i++) {
                    double out = edge + 0.5 + i * GAP;
                    if (out < open) {
                        Vec3 at = mob.position().add(along.scale(out));
                        fangs.add(new Fang(Aim.ground(mob, at), i));
                    }
                }
            }
            return fangs;
        }

        @Override
        boolean facesTarget(Attack attack, int tick) {
            return tick <= attack.windUp - LOCK_TICKS;
        }

        @Override
        void warn(Attack attack, int tick) {
            if (tick <= attack.windUp - LOCK_TICKS) {
                aim(attack);
            }
            ServerLevel level = attack.level();
            Mob mob = attack.mob;
            if (tick % 4 == 1) {
                for (Fang fang : fangs(attack)) {
                    Vec3 at = fang.at().add(0, 0.15, 0);
                    Fx.ring(level, BLOOD.dust(0.8), at, 0.35, 4, tick * 0.3);
                    Fx.dot(level, BLOOD.shade(1), at);
                }
            }
            Vec3 above = mob.position().add(0, mob.getBbHeight() + 0.3, 0);
            Fx.gather(level, ParticleTypes.CRIMSON_SPORE, above, 0.8, 2);
            if (tick % 8 == 0) {
                Fx.sound(level, above, SoundEvents.CHAIN_HIT, SIZE, 0.6 + tick * 0.02);
            }
        }

        @Override
        void strike(Attack attack) {
            Mob mob = attack.mob;
            ServerLevel level = attack.level();
            List<Fang> fangs = fangs(attack);
            Fx.sound(level, mob.position(), SoundEvents.EVOKER_CAST_SPELL, 2 * SIZE, 0.8);
            // One after another, so that none come after it dies.
            Spells.cast(
                    mob,
                    new Spells.Spell() {
                        private int age;

                        @Override
                        public boolean tick() {
                            boolean more = false;
                            for (Fang fang : fangs) {
                                if (fang.delay() == age) {
                                    bite(mob, level, fang.at());
                                }
                                more |= fang.delay() > age;
                            }
                            age++;
                            return more;
                        }
                    });
        }

        private static void bite(Mob mob, ServerLevel level, Vec3 at) {
            EvokerFangs fangs = ArchsummonerMoves.fangs(mob, level, at);
            if (fangs != null) {
                fangs.addTag(TAG);
                Fx.burst(level, BLOOD.fading(1), at.add(0, 0.3, 0), 2, 0.2, 0);
            }
        }
    }

    /** The cross's fangs are real ones, with their damage changed to the ability's. */
    private static final class CrossBite implements Behavior {
        // What the game's fangs always do.
        private static final double FANG_DAMAGE = 6;

        @Override
        public double outgoingDamageMultiplier(
                Mob mob, LivingEntity victim, DamageSource source, Values values) {
            return source.getDirectEntity() instanceof EvokerFangs fangs
                            && fangs.getTags().contains(FangCross.TAG)
                    ? values.get("fang_cross_damage") / FANG_DAMAGE
                    : 1;
        }
    }

    /** The boss's halo, rusted and close. It throws back whoever is near. */
    private static final class RustedHalo extends Move {
        private static final int BURST_TICKS = 5;

        private RustedHalo() {
            super("rusted_halo", 14);
        }

        @Override
        boolean suits(Mob mob, LivingEntity target, Values values) {
            return isNear(mob, target, values.get("rusted_halo_radius") - 0.5);
        }

        /** From its middle to where the halo stops. */
        private static double radius(Attack attack) {
            return attack.mob.getBbWidth() / 2 + attack.get("radius");
        }

        @Override
        void begin(Attack attack) {
            Vec3 at = attack.mob.position();
            Fx.sound(attack.level(), at, SoundEvents.CHAIN_PLACE, 2 * SIZE, 0.6);
            Fx.sound(attack.level(), at, SoundEvents.ANVIL_LAND, 0.6 * SIZE, 0.6);
        }

        @Override
        void warn(Attack attack, int tick) {
            ServerLevel level = attack.level();
            Mob mob = attack.mob;
            Vec3 foot = mob.position();
            double radius = radius(attack);
            if (tick % 4 == 1) {
                Fx.ring(
                        level,
                        BLOOD.dust(0.8),
                        foot.add(0, 0.15, 0),
                        radius,
                        (int) (radius * 9),
                        0);
            }
            if (tick % 2 == 0) {
                // It sinks from over its head to its waist and whirls faster.
                double done = (double) tick / attack.windUp;
                double height = mob.getBbHeight() * (1.25 - 0.7 * done);
                Fx.ring(
                        level,
                        IRON.dust(1),
                        foot.add(0, height, 0),
                        mob.getBbWidth() / 2 + 0.35,
                        12,
                        tick * done * 0.3);
            }
            if (tick % 6 == 0) {
                Fx.sound(
                        level,
                        foot,
                        SoundEvents.CHAIN_HIT,
                        2 * SIZE,
                        0.7 + (double) tick / attack.windUp);
            }
        }

        @Override
        void strike(Attack attack) {
            Mob mob = attack.mob;
            ServerLevel level = attack.level();
            Vec3 foot = mob.position();
            double radius = radius(attack);
            Fx.sound(level, foot, SoundEvents.ANVIL_LAND, SIZE, 0.8);
            Fx.sound(level, foot, SoundEvents.TRIDENT_THUNDER.value(), 0.7 * SIZE, 1);
            Fx.shockwave(level, ParticleTypes.SMOKE, foot.add(0, 1, 0), 18, radius * 0.1);
            Fx.debris(level, foot, 12, 1);
            AABB area =
                    mob.getBoundingBox()
                            .inflate(attack.get("radius") + 1, 2, attack.get("radius") + 1);
            for (LivingEntity victim : Foes.in(mob, area)) {
                // A raised shield stops the push too.
                if (isNear(mob, victim, attack.get("radius"))
                        && mob.hasLineOfSight(victim)
                        && Foes.hurt(mob, victim, attack.get("damage"), true)) {
                    Foes.push(victim, foot, attack.get("push"), attack.get("lift"));
                }
            }
        }

        @Override
        void follow(Attack attack, int tick) {
            if (tick <= BURST_TICKS) {
                Mob mob = attack.mob;
                Vec3 foot = mob.position();
                double reach = radius(attack) * tick / BURST_TICKS;
                double waist = mob.getBbHeight() * 0.55;
                Fx.ring(attack.level(), IRON.dust(1), foot.add(0, waist, 0), reach, 20, tick);
                Fx.ring(
                        attack.level(),
                        BLOOD.fading(1),
                        foot.add(0, waist - 0.3, 0),
                        reach,
                        14,
                        -tick);
            }
        }
    }

    /**
     * It takes less damage while a vex that it called lives, with a red thread to each. The mark is
     * {@link #isWarded}.
     */
    static final class BloodWard implements Behavior {
        static final String ID = "blood_ward";
        private static final int DRAW_TICKS = 5;

        static boolean isWarded(Mob mob, Values values) {
            return !servants(mob, values).isEmpty();
        }

        // The game doesn't save whose a vex is, so the ward is gone after a restart.
        private static List<Vex> servants(Mob mob, Values values) {
            return mob.level()
                    .getEntitiesOfClass(
                            Vex.class,
                            mob.getBoundingBox().inflate(values.get("range")),
                            vex -> vex.isAlive() && vex.getOwner() == mob);
        }

        @Override
        public double incomingDamageMultiplier(Mob mob, DamageSource source, Values values) {
            return isWarded(mob, values) ? values.get("damage_multiplier") : 1;
        }

        @Override
        public void onHurt(Mob mob, DamageSource source, Values values) {
            if (isWarded(mob, values) && Cooldowns.use(mob, "blood_ward.clink", DRAW_TICKS * 2)) {
                ServerLevel level = (ServerLevel) mob.level();
                Vec3 heart = mob.getBoundingBox().getCenter();
                Fx.burst(level, BLOOD.dust(1.1), heart, 10, 0.4, 0);
                Fx.sound(level, heart, SoundEvents.SHIELD_BLOCK, SIZE, 0.7);
            }
        }

        @Override
        public void onDeath(Mob mob, DamageSource source, Values values) {
            MobLooks.mark(mob, ID, false);
        }

        @Override
        public void tick(Mob mob, Values values) {
            if (mob.tickCount % DRAW_TICKS != 0) {
                return;
            }
            ServerLevel level = (ServerLevel) mob.level();
            Vec3 heart = mob.getBoundingBox().getCenter();
            List<Vex> servants = servants(mob, values);
            // Its look shows the threads too.
            MobLooks.mark(mob, ID, !servants.isEmpty());
            for (Vex vex : servants) {
                ArchsummonerMoves.thread(level, heart, vex.getBoundingBox().getCenter(), SIZE);
            }
            if (!servants.isEmpty()) {
                Fx.ring(
                        level,
                        BLOOD.dust(0.5),
                        heart,
                        mob.getBbWidth() / 2 + 0.2,
                        8,
                        level.getGameTime() * 0.1);
            }
        }
    }

    /**
     * One hand of the boss's verdict: a beam out of its front that turns like the hand of a clock.
     * Walk with it, or get behind something.
     */
    private static final class SingleVerdict extends Move {
        private static final int LOCK_TICKS = 10;
        // Longer than the beam takes to pass someone who stands a few blocks off, so one touch.
        private static final int HURT_TICKS = 20;
        private static final int TAIL_TICKS = 12;
        // Low enough to catch whoever stands, too high to jump.
        private static final double HEIGHT = 1.1;
        private static final double USE_RANGE = 8;

        private SingleVerdict() {
            super("single_verdict", 0);
        }

        @Override
        int recovery(Attack attack) {
            return attack.ticks("seconds") + TAIL_TICKS;
        }

        @Override
        boolean suits(Mob mob, LivingEntity target, Values values) {
            return isNear(mob, target, USE_RANGE);
        }

        @Override
        void begin(Attack attack) {
            // Which way the hand goes round.
            attack.spot = new Vec3(attack.mob.getRandom().nextBoolean() ? 1 : -1, 0, 0);
            start(attack);
            Vec3 at = attack.mob.position();
            Fx.sound(attack.level(), at, SoundEvents.BOOK_PAGE_TURN, 2 * SIZE, 0.6);
            Fx.sound(attack.level(), at, SoundEvents.EVOKER_PREPARE_ATTACK, 2 * SIZE, 0.6);
        }

        private static int turns(Attack attack) {
            return (int) attack.spot.x;
        }

        /** It starts to one side of the target and comes round to it. */
        private static void start(Attack attack) {
            Vec3 way =
                    attack.reachable()
                            ? attack.target.position().subtract(attack.mob.position())
                            : Vec3.directionFromRotation(0, attack.mob.getYRot());
            way = way.multiply(1, 0, 1).normalize();
            attack.aim = Aim.fan(way, turns(attack) * attack.get("start_degrees"));
        }

        private static void face(Attack attack) {
            float yaw = (float) Math.toDegrees(Math.atan2(-attack.aim.x, attack.aim.z));
            attack.mob.setYRot(yaw);
            attack.mob.setYHeadRot(yaw);
            attack.mob.setYBodyRot(yaw);
        }

        @Override
        boolean facesTarget(Attack attack, int tick) {
            return false; // it faces along the beam
        }

        private static Vec3 heart(Attack attack) {
            return attack.mob.position().add(0, HEIGHT, 0);
        }

        /** As far as the beam goes, from the edge of its body or up to a wall. */
        private static Vec3 beamEnd(Attack attack) {
            Vec3 heart = heart(attack);
            double reach = attack.mob.getBbWidth() / 2 + attack.get("range");
            return Aim.stop(attack.mob, heart, heart.add(attack.aim.scale(reach)));
        }

        private static Vec3 from(Attack attack) {
            return heart(attack).add(attack.aim.scale(attack.mob.getBbWidth() / 2));
        }

        @Override
        void warn(Attack attack, int tick) {
            if (tick <= attack.windUp - LOCK_TICKS) {
                start(attack);
            }
            face(attack);
            ServerLevel level = attack.level();
            Vec3 heart = heart(attack);
            if (tick % 4 == 1) {
                Fx.line(level, BLOOD.dust(0.7), from(attack), beamEnd(attack), 0.7);
            }
            // Sparks run ahead of the hand, showing which way it will turn.
            double ahead = -turns(attack) * (tick % 10) * 4.0;
            Fx.dot(
                    level,
                    ParticleTypes.SOUL_FIRE_FLAME,
                    heart.add(Aim.fan(attack.aim, ahead).scale(3)));
            Vec3 above = attack.mob.position().add(0, attack.mob.getBbHeight() + 0.3, 0);
            Fx.gather(level, ParticleTypes.CRIMSON_SPORE, above, 1, 2);
            if (tick % 8 == 0) {
                Fx.sound(level, heart, SoundEvents.RESPAWN_ANCHOR_CHARGE, SIZE, 0.7 + tick * 0.015);
            }
        }

        @Override
        void strike(Attack attack) {
            Fx.sound(
                    attack.level(),
                    attack.mob.position(),
                    SoundEvents.WARDEN_SONIC_BOOM,
                    0.7 * SIZE,
                    0.9);
            burn(attack, 0);
        }

        @Override
        void follow(Attack attack, int tick) {
            if (tick >= attack.ticks("seconds")) {
                return;
            }
            attack.aim = Aim.fan(attack.aim, -turns(attack) * attack.get("turn_degrees"));
            face(attack);
            burn(attack, tick);
        }

        private static void burn(Attack attack, int tick) {
            Mob mob = attack.mob;
            ServerLevel level = attack.level();
            Vec3 heart = heart(attack);
            Vec3 from = from(attack);
            Vec3 to = beamEnd(attack);
            double width = attack.get("width") / 2;
            ParticleOptions beam = BLOOD.dust(1.4);
            if (tick % 2 == 0) {
                Fx.line(level, beam, from, to, 0.5);
            }
            Fx.burst(level, ParticleTypes.SMOKE, to, 1, 0.15, 0.02);
            // From its middle, so that nobody can hide inside the robe.
            for (LivingEntity victim : Foes.in(mob, new AABB(heart, to).inflate(width + 1))) {
                AABB box = victim.getBoundingBox().inflate(width);
                if ((box.contains(heart) || box.clip(heart, to).isPresent())
                        && attack.mayHurt(victim, HURT_TICKS)
                        && Foes.hurt(mob, victim, attack.get("damage"), false)) {
                    Fx.burst(
                            level,
                            ParticleTypes.DAMAGE_INDICATOR,
                            victim.getBoundingBox().getCenter(),
                            2,
                            0.2,
                            0.1);
                }
            }
            // A clock that ticks.
            if (tick % 10 == 0) {
                Fx.sound(level, heart, SoundEvents.NOTE_BLOCK_BASEDRUM.value(), 2 * SIZE, 0.7);
                Fx.sound(level, heart, SoundEvents.SOUL_ESCAPE.value(), 2 * SIZE, 0.8);
            }
        }
    }
}
