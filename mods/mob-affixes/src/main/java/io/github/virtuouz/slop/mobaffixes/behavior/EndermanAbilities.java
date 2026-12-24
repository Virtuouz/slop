package io.github.virtuouz.slop.mobaffixes.behavior;

import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/**
 * The enderman's lesser abilities (#18), smaller and quieter forms of the moves in {@link
 * VoidHeraldMoves}. They are only used on a target, so an enderman that nobody has provoked uses
 * none. See {@link Ability} for how to add one.
 */
final class EndermanAbilities {
    /** How large their particles are and how loud they are, next to the boss's. */
    private static final double SIZE = 0.6;

    private static final Fx.Theme THEME = Fx.VOID;

    private EndermanAbilities() {}

    static List<Ability> list() {
        return List.of(
                Ability.active(Tier.IRON, "enderman", new RiftStep(), 1.5, 12)
                        // A little under a plain melee hit, which alone is more than an Iron
                        // ability may do to a player in iron.
                        .value("damage", 0.85)
                        .value("range", 16)
                        .value("radius", 1.5)
                        .build(),
                Ability.active(Tier.IRON, "enderman", new StrayOrb(), 1, 12)
                        .value("damage", 4)
                        .value("min_range", 3)
                        .value("range", 20)
                        .value("speed", 0.22)
                        .value("turn_degrees", 5)
                        .value("seconds", 8)
                        // It never floats anybody, not even by the keyword.
                        .clashes("levitation")
                        .build(),
                Ability.active(Tier.DIAMOND, "enderman", new Glance(), 1.5, 14)
                        .value("damage", 3)
                        .value("range", 16)
                        .value("seconds", 1)
                        .value("look_degrees", 30)
                        .build(),
                Ability.active(Tier.DIAMOND, "enderman", new Undertow(), 1.5, 16)
                        .value("range", 12)
                        .value("offset", 3)
                        .value("reach", 5)
                        .value("seconds", 1.5)
                        .value("strength", 0.2)
                        .value("interval_seconds", 0.2)
                        .harmless()
                        .build());
    }

    /** From the edge of its body, which is wider on the higher tiers, to the target. */
    private static double gap(Mob mob, LivingEntity target) {
        return mob.distanceTo(target) - mob.getBbWidth() / 2;
    }

    /** A mark around the target, then it is behind them with its claws out. */
    private static final class RiftStep extends Move {
        private static final int LOCK_TICKS = 14;
        private static final float[] BEHIND = {180};

        private RiftStep() {
            super("rift_step", 14);
        }

        /** How far from the marked point it may come out, its own body not counted. */
        private static double[] distances(Mob mob) {
            double half = mob.getBbWidth() / 2;
            return new double[] {half + 1.4, half + 0.9, half + 2.4};
        }

        private static boolean door(Attack attack, Vec3 point) {
            attack.spots.clear();
            VoidHeraldMoves.Veil.around(
                            attack.mob, attack.target, point, BEHIND, distances(attack.mob))
                    .ifPresent(attack.spots::add);
            return !attack.spots.isEmpty();
        }

        @Override
        boolean suits(Mob mob, LivingEntity target, Values values) {
            return !mob.isPassenger()
                    && gap(mob, target) <= values.get("rift_step_range")
                    && VoidHeraldMoves.Veil.around(
                                    mob, target, target.position(), BEHIND, distances(mob))
                            .isPresent();
        }

        @Override
        void begin(Attack attack) {
            Fx.sound(attack.level(), attack.spot, SoundEvents.ENDERMAN_STARE, 2 * SIZE, 0.8);
            attack.mob.playSound(SoundEvents.PORTAL_TRIGGER, 0.25F, 1.8F);
        }

        @Override
        void warn(Attack attack, int tick) {
            ServerLevel level = attack.level();
            Mob mob = attack.mob;
            int lock = Math.max(1, attack.windUp - LOCK_TICKS);
            if (tick <= lock && attack.reachable()) {
                attack.spot = attack.target.position();
            }
            if (tick == lock) {
                if (attack.present()) {
                    door(attack, attack.spot);
                }
                Fx.sound(level, attack.spot, SoundEvents.ENDERMAN_SCREAM, 1.5 * SIZE, 0.7);
            }
            Vec3 middle = mob.getBoundingBox().getCenter();
            Fx.gather(level, ParticleTypes.REVERSE_PORTAL, middle, 1.2, 2);
            if (tick % 3 == 1) {
                double radius = attack.get("radius");
                Vec3 spot = attack.spot.add(0, 0.15, 0);
                Fx.ring(level, THEME.dust(1), spot, radius, 16, tick * 0.1);
                if (tick > lock) {
                    Fx.ring(level, THEME.shade(1.2), spot, radius * 0.6, 10, -tick * 0.2);
                    Fx.burst(level, ParticleTypes.WITCH, spot, 4, radius * 0.4, 0);
                }
                // The doorway it will step out of.
                for (Vec3 door : attack.spots) {
                    Vec3 top = door.add(0, mob.getBbHeight(), 0);
                    Fx.line(level, THEME.fading(1), door, top, 0.4);
                    Fx.burst(
                            level,
                            ParticleTypes.REVERSE_PORTAL,
                            door.lerp(top, 0.5),
                            6,
                            0.25,
                            0.02);
                }
            }
        }

        @Override
        void strike(Attack attack) {
            Mob mob = attack.mob;
            ServerLevel level = attack.level();
            if (mob.isPassenger()
                    || attack.spots.isEmpty()
                    || !VoidHeraldMoves.Veil.safe(mob, attack.spots.getFirst(), attack.spot)) {
                return;
            }
            Vec3 door = attack.spots.getFirst();
            Vec3 from = mob.position();
            mob.getNavigation().stop();
            mob.teleportTo(door.x, door.y, door.z);
            VoidHeraldMoves.Veil.vanish(level, from, mob.getBbHeight(), SIZE);
            VoidHeraldMoves.Veil.vanish(level, door, mob.getBbHeight(), SIZE);
            VoidHeraldMoves.Veil.face(mob, attack.spot);
            mob.swing(InteractionHand.MAIN_HAND);
            double radius = attack.get("radius");
            for (LivingEntity victim : Foes.within(mob, attack.spot, radius, 2)) {
                if (mob.hasLineOfSight(victim)) {
                    AreaAttacks.melee(mob, victim, attack.get("damage"));
                }
            }
            Vec3 middle = attack.spot.add(0, 1, 0);
            Fx.burst(level, ParticleTypes.SWEEP_ATTACK, middle, 2, radius * 0.4, 0);
            Fx.burst(level, THEME.fading(1.2), middle, 15, radius * 0.4, 0);
            Fx.sound(level, middle, SoundEvents.PLAYER_ATTACK_CRIT, 1.5 * SIZE, 0.7);
        }
    }

    /** One small tear opens beside its shoulder, and one slow orb comes out of it. */
    private static final class StrayOrb extends Move {
        /**
         * Any smaller and the orb is lost against the sky before it can be got out of the way of.
         */
        private static final double ORB = 0.9;

        private StrayOrb() {
            super("stray_orb", 16);
        }

        /** Beside its shoulder. A wall in between stops it there. */
        private static Vec3 tear(Mob mob) {
            Vec3 side = Fx.side(Vec3.directionFromRotation(0, mob.getYRot()));
            Vec3 shoulder = mob.position().add(0, mob.getBbHeight() * 0.8, 0);
            return Aim.stop(mob, shoulder, shoulder.add(side.scale(mob.getBbWidth() / 2 + 0.6)));
        }

        @Override
        boolean suits(Mob mob, LivingEntity target, Values values) {
            double distance = gap(mob, target);
            return distance >= values.get("stray_orb_min_range")
                    && distance <= values.get("stray_orb_range");
        }

        @Override
        void begin(Attack attack) {
            attack.mob.playSound(SoundEvents.PORTAL_TRIGGER, 0.3F, 2);
            attack.mob.playSound(SoundEvents.ENDERMAN_AMBIENT, 1.2F, 0.7F);
        }

        @Override
        void warn(Attack attack, int tick) {
            if (tick % 2 != 0) {
                return;
            }
            ServerLevel level = attack.level();
            Vec3 at = tear(attack.mob);
            double open = 0.45 * tick / attack.windUp;
            Fx.line(level, THEME.dust(0.7), at.add(0, -open, 0), at.add(0, open, 0), 0.12);
            Fx.burst(level, ParticleTypes.SQUID_INK, at, 1, 0.05, 0);
            Fx.gather(level, ParticleTypes.REVERSE_PORTAL, at, 0.6, 1);
        }

        @Override
        void strike(Attack attack) {
            Mob mob = attack.mob;
            Vec3 from = tear(mob);
            Vec3 way = attack.reachable() ? Aim.at(from, attack.target) : attack.aim;
            VoidHeraldMoves.Orb orb =
                    new VoidHeraldMoves.Orb(
                            mob,
                            from,
                            way.scale(attack.get("speed")),
                            attack.get("damage"),
                            0,
                            ORB);
            orb.seek(
                    attack.reachable() ? attack.target : null,
                    attack.get("turn_degrees"),
                    attack.ticks("seconds"));
            orb.launch();
            Fx.burst(attack.level(), THEME.fading(1.2), from, 8, 0.2, 0);
            Fx.sound(attack.level(), from, SoundEvents.ILLUSIONER_CAST_SPELL, 1.5 * SIZE, 0.7);
        }
    }

    /** Its head opens for a moment. Whoever looks at it burns. */
    private static final class Glance extends Move {
        private static final int HURT_TICKS = 10;
        private static final int TAIL = 8;

        /** The size of the eye around its head, next to the boss's. */
        private static final double EYE = 0.65;

        private Glance() {
            super("glance", TAIL);
        }

        @Override
        boolean suits(Mob mob, LivingEntity target, Values values) {
            return gap(mob, target) <= values.get("glance_range");
        }

        @Override
        int recovery(Attack attack) {
            return attack.ticks("seconds") + TAIL;
        }

        @Override
        boolean facesTarget(Attack attack, int tick) {
            return true;
        }

        @Override
        void begin(Attack attack) {
            attack.mob.playSound(SoundEvents.ELDER_GUARDIAN_CURSE, 0.8F, 1.1F);
            attack.mob.playSound(SoundEvents.BELL_RESONATE, 1.5F, 0.7F);
        }

        @Override
        void warn(Attack attack, int tick) {
            Vec3 head = attack.mob.getEyePosition();
            double open = Math.min(1, tick / (attack.windUp * 0.8));
            if (tick % 4 == 0) {
                VoidHeraldMoves.VoidGaze.eye(attack, head, open, EYE);
            }
            Fx.gather(attack.level(), ParticleTypes.REVERSE_PORTAL, head, 1.1, 1);
            // A heartbeat that quickens until it looks.
            if (tick % Math.max(3, (attack.windUp - tick) / 3) == 0) {
                Fx.sound(
                        attack.level(),
                        head,
                        SoundEvents.AMETHYST_BLOCK_RESONATE,
                        2 * SIZE,
                        0.7 + open);
            }
        }

        @Override
        void strike(Attack attack) {
            Vec3 head = attack.mob.getEyePosition();
            Fx.sound(attack.level(), head, SoundEvents.ENDERMAN_STARE, 1.5, 1.6);
            gaze(attack, 0);
        }

        @Override
        void follow(Attack attack, int tick) {
            if (tick < attack.ticks("seconds")) {
                gaze(attack, tick);
            }
        }

        private static void gaze(Attack attack, int tick) {
            Mob mob = attack.mob;
            ServerLevel level = attack.level();
            Vec3 head = mob.getEyePosition();
            if (tick % 4 == 0) {
                VoidHeraldMoves.VoidGaze.eye(attack, head, 1, EYE);
            }
            double range = attack.get("range") + mob.getBbWidth() / 2;
            for (LivingEntity victim :
                    VoidHeraldMoves.VoidGaze.lookingAt(
                            mob, head, range, attack.get("look_degrees"))) {
                Vec3 eyes = victim.getEyePosition();
                if (tick % 2 == 0) {
                    VoidHeraldMoves.VoidGaze.thread(level, head, eyes, 0.7);
                }
                if (attack.mayHurt(victim, HURT_TICKS)
                        && VoidHeraldMoves.VoidGaze.burn(mob, victim, attack.get("damage"))) {
                    Fx.sound(level, eyes, SoundEvents.ENDER_EYE_DEATH, SIZE, 0.7);
                }
            }
        }
    }

    /** A small hole beside the target that drags, and then just closes. */
    private static final class Undertow extends Move {
        private static final int LOCK_TICKS = 10;

        private Undertow() {
            super("undertow", 12);
        }

        @Override
        boolean suits(Mob mob, LivingEntity target, Values values) {
            return gap(mob, target) <= values.get("undertow_range");
        }

        @Override
        void begin(Attack attack) {
            // To one side of the target, so it drags them neither to nor from the enderman.
            Vec3 way = attack.spot.subtract(attack.mob.position()).multiply(1, 0, 1).normalize();
            attack.aim = Fx.side(way).scale(attack.mob.getRandom().nextBoolean() ? 1 : -1);
            attack.spot = VoidHeraldMoves.VoidPull.place(attack, attack.spot);
            Fx.sound(attack.level(), attack.spot, SoundEvents.WARDEN_SONIC_CHARGE, SIZE, 0.8);
            Fx.sound(attack.level(), attack.spot, SoundEvents.PORTAL_TRIGGER, 0.25, 0.9);
        }

        @Override
        void warn(Attack attack, int tick) {
            ServerLevel level = attack.level();
            if (tick <= attack.windUp - LOCK_TICKS && attack.reachable()) {
                attack.spot = VoidHeraldMoves.VoidPull.place(attack, attack.target.position());
            }
            Vec3 heart = attack.spot.add(0, 1, 0);
            Fx.gather(level, ParticleTypes.REVERSE_PORTAL, heart, 1.2, 2);
            if (tick % 4 == 1) {
                Vec3 floor = attack.spot.add(0, 0.15, 0);
                Fx.ring(level, THEME.dust(1), floor, 1, 12, tick * 0.1);
                Fx.ring(level, THEME.shade(0.9), floor, attack.get("reach"), 28, -tick * 0.02);
                Fx.burst(level, ParticleTypes.SQUID_INK, heart, 2, 0.1, 0.01);
            }
            // A thread from its hands to where the hole will be.
            if (tick % 3 == 0) {
                Vec3 hands = attack.mob.position().add(0, attack.mob.getBbHeight() * 0.6, 0);
                Fx.crackle(level, THEME.fading(0.6), hands, heart, 0.8, 0.25);
            }
        }

        @Override
        void strike(Attack attack) {
            Fx.sound(attack.level(), attack.spot, SoundEvents.ENDERMAN_SCREAM, 2 * SIZE, 0.7);
            Spells.cast(
                    attack.mob,
                    new VoidHeraldMoves.Singularity(
                            attack.mob,
                            attack.spot,
                            0,
                            attack.get("reach"),
                            attack.get("strength"),
                            Math.max(1, attack.ticks("interval_seconds")),
                            attack.ticks("seconds"),
                            0,
                            SIZE));
        }
    }
}
