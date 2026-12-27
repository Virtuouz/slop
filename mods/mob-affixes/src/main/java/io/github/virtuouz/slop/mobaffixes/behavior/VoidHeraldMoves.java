package io.github.virtuouz.slop.mobaffixes.behavior;

import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.DynamicGameEventListener;
import net.minecraft.world.level.gameevent.EntityPositionSource;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.gameevent.GameEventListener;
import net.minecraft.world.level.gameevent.PositionSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** The Void Herald: an enderman that opens holes in the world. */
final class VoidHeraldMoves extends MoveSet {
    static final double SIZE = 1.1;

    private static final Fx.Theme THEME = Fx.VOID;

    // Where the drawn bodies of the two big bosses hold what a move comes out of, in blocks at
    // their
    // default sizes: ahead, up, and to its own right. Taken from the animations.
    private static final Spot CLAW =
            new Spot(-0.2, 2.3, 1.1, new Vec3(0, 5, 3.3), new Vec3(-1.3, 5.7, 4.3));
    private static final Spot FACE =
            new Spot(0.6, 2.75, 0, new Vec3(3.35, 3.75, 0.5), new Vec3(4.35, 5.1, 0.35));
    private static final Spot HAND =
            new Spot(0.8, 2.2, 0, new Vec3(5.6, 2.7, 0.7), new Vec3(6, 4.3, 0.9));
    private static final Spot SCREAM =
            new Spot(0.3, 2.9, 0, new Vec3(0.9, 5.3, 0.55), new Vec3(0.6, 8.2, 0.4));
    // The face while it hides behind its hands.
    private static final Spot BOWED =
            new Spot(0.3, 2.8, 0, new Vec3(1.1, 0.9, -0.4), new Vec3(3.6, 5, 0));
    // Where a hand reaches into the dark behind it, and where that hand lets go of an orb.
    private static final Spot TEAR =
            new Spot(-0.5, 2.7, 1.1, new Vec3(-0.9, 5, 2.1), new Vec3(-1.2, 8.5, 1.9));
    private static final Spot THROW =
            new Spot(-0.5, 2.7, 1.1, new Vec3(1.5, 6, 2), new Vec3(2.4, 8.9, 1.15));

    /** A point of the body: for the standing size of the old body, and on the two drawn ones. */
    private record Spot(double ahead, double up, double right, Vec3 netherite, Vec3 netherStar) {
        Vec3 of(Mob mob) {
            return of(mob, 1, 0);
        }

        /** The same for the other hand, with side -1, and so many blocks higher. */
        Vec3 of(Mob mob, int side, double higher) {
            Tier tier = AffixedMobs.get(mob).tier();
            if (!tier.isMiniboss()) {
                return Aim.point(mob, ahead, up + higher, side * right);
            }
            // Aim.point grows by the scale over SIZE, so these are taken back by the default.
            boolean star = tier == Tier.NETHER_STAR;
            Vec3 at = (star ? netherStar : netherite).scale(SIZE / (star ? 3.1 : 1.8));
            return Aim.point(mob, at.x, at.y + higher, side * at.z);
        }
    }

    /**
     * How long a warning is, in ticks. The Rift Colossus has to heave, and the Star-Eater takes its
     * time, so the settings, which are those of the old body, last longer for them.
     */
    static int warning(Tier tier, Values values, String setting) {
        double longer =
                switch (tier) {
                    case NETHERITE ->
                            switch (setting) {
                                case "swipe_windup_seconds" -> 1.7;
                                case "sightless_swipe_windup" -> 1.2;
                                default -> 1;
                            };
                    case NETHER_STAR ->
                            switch (setting) {
                                case "swipe_windup_seconds" -> 2.3;
                                case "sightless_swipe_windup" -> 1.4;
                                case "rift_orbs_windup_seconds" -> 1.3;
                                case "enrage_windup_seconds" -> 1.4;
                                // Its size alone makes this one longer.
                                case "veil_windup_seconds" -> 1.03;
                                default -> 1.2;
                            };
                    default -> 1;
                };
        return (int) Math.round(values.ticks(setting) * longer);
    }

    /** What a swipe does, as a share of its melee damage. Fewer blows, so each is harder. */
    static double swipeDamage(Tier tier, Values values) {
        return values.get("swipe_damage")
                * switch (tier) {
                    case NETHERITE -> values.get("swipe_netherite_multiplier");
                    case NETHER_STAR -> values.get("swipe_nether_star_multiplier");
                    default -> 1;
                };
    }

    private static int byTier(Tier tier, int old, int colossus, int starEater) {
        return switch (tier) {
            case NETHERITE -> colossus;
            case NETHER_STAR -> starEater;
            default -> old;
        };
    }

    private static Tier tier(Mob mob) {
        return AffixedMobs.get(mob).tier();
    }

    /** A move whose warning and recovery are as long as the animation of the body that does it. */
    private abstract static class Paced extends Move {
        private final int colossus;
        private final int starEater;

        private Paced(String name, int old, int colossus, int starEater) {
            super(name, old);
            this.colossus = colossus;
            this.starEater = starEater;
        }

        @Override
        int windUp(Mob mob, Values values) {
            return warning(tier(mob), values, name() + "_windup_seconds");
        }

        @Override
        int recovery(Attack attack) {
            return switch (tier(attack.mob)) {
                case NETHERITE -> (int) Math.round(colossus / attack.speed);
                case NETHER_STAR -> (int) Math.round(starEater / attack.speed);
                default -> super.recovery(attack);
            };
        }
    }

    VoidHeraldMoves() {
        super(
                SIZE,
                new Scream(),
                List.of(new Swipe(), new Veil(), new VoidPull(), new VoidGaze(), new RiftOrbs()));
    }

    @Override
    protected int arrivalTicks(Mob mob) {
        return byTier(tier(mob), 0, 48, 64);
    }

    @Override
    protected void arriving(Mob mob) {
        Fx.sound((ServerLevel) mob.level(), mob.position(), SoundEvents.PORTAL_TRIGGER, 1, 0.5);
        Fx.sound((ServerLevel) mob.level(), mob.position(), SoundEvents.ENDERMAN_STARE, 2, 0.5);
    }

    @Override
    protected Exposure newExposure() {
        return new Sightless();
    }

    static boolean isSightless(Mob mob) {
        return exposure(mob, Sightless.class) != null;
    }

    /** It has marked whoever looks at it. */
    @Override
    protected double mark(Mob mob, LivingEntity foe, Values values) {
        boolean looking =
                VoidGaze.lookingAt(
                                mob,
                                VoidGaze.head(mob),
                                values.get("void_gaze_range"),
                                values.get("void_gaze_look_degrees"))
                        .contains(foe);
        return looking ? 1 : 0;
    }

    /** The long claws rake everything in front of it. */
    private static final class Swipe extends Paced {
        private static final int RECOVERY = 13;
        private static final int COLOSSUS_RECOVERY = 21;
        private static final int STAR_EATER_RECOVERY = 28;
        // Half its width and half a player's, at today's size.
        private static final double BODIES = 0.63;

        private Swipe() {
            super("swipe", RECOVERY, COLOSSUS_RECOVERY, STAR_EATER_RECOVERY);
        }

        /** Without its eye it swings slower, so that whoever hit it can get away. */
        @Override
        int windUp(Mob mob, Values values) {
            return isSightless(mob)
                    ? warning(tier(mob), values, "sightless_swipe_windup")
                    : super.windUp(mob, values);
        }

        /** A slower swing also follows through slower, as the animation does. */
        @Override
        int recovery(Attack attack) {
            int usual = warning(tier(attack.mob), attack.values, "swipe_windup_seconds");
            double stretch = attack.windUp * attack.speed / Math.max(1, usual);
            return (int) Math.round(super.recovery(attack) * Math.max(1, stretch));
        }

        /** How long a sweep takes while it is sightless, from start to end. */
        private static int sightlessTicks(Tier tier, Values values) {
            int windUp = warning(tier, values, "sightless_swipe_windup");
            double stretch =
                    (double) windUp / Math.max(1, warning(tier, values, "swipe_windup_seconds"));
            int recovery = byTier(tier, RECOVERY, COLOSSUS_RECOVERY, STAR_EATER_RECOVERY);
            return windUp + (int) Math.round(recovery * Math.max(1, stretch));
        }

        @Override
        boolean isBasic() {
            return true;
        }

        @Override
        boolean suits(Mob mob, LivingEntity target, Values values) {
            return AreaAttacks.inReach(mob, target, values.get("swipe_reach"));
        }

        @Override
        void begin(Attack attack) {
            Fx.sound(attack.level(), attack.mob.position(), SoundEvents.ENDERMAN_HURT, 1.5, 0.5);
        }

        @Override
        void warn(Attack attack, int tick) {
            // The raised claw smokes. It is on its way up at first.
            if (tick * 3 < attack.windUp && tier(attack.mob).isMiniboss()) {
                return;
            }
            Vec3 claw = CLAW.of(attack.mob);
            Fx.burst(attack.level(), ParticleTypes.REVERSE_PORTAL, claw, 3, 0.15, 0.02);
            Fx.burst(attack.level(), THEME.dust(1.1), claw, 2, 0.2, 0);
        }

        @Override
        void strike(Attack attack) {
            Mob mob = attack.mob;
            ServerLevel level = attack.level();
            double reach = attack.get("reach");
            // Without its eye it sweeps a circle, which can be left in every direction alike. The
            // square of its usual reach is much longer toward the corners.
            Sightless blind = exposure(mob, Sightless.class);
            double circle = blind == null ? 0 : blind.grown(reach + BODIES);
            double around = blind == null ? reach : circle;
            Vec3 front = Vec3.directionFromRotation(0, mob.getYRot());
            double edge = Math.cos(Math.toRadians(attack.get("arc_degrees") / 2));
            for (LivingEntity victim :
                    Foes.in(mob, mob.getBoundingBox().inflate(around, 1, around))) {
                Vec3 way = victim.position().subtract(mob.position()).multiply(1, 0, 1);
                if ((way.length() < 0.8 || way.normalize().dot(front) >= edge)
                        && AreaAttacks.inReach(mob, victim, around)
                        && (blind == null || way.length() <= circle)
                        && mob.hasLineOfSight(victim)) {
                    AreaAttacks.melee(mob, victim, swipeDamage(tier(mob), attack.values));
                }
            }
            // Three claw marks across the whole arc.
            Vec3 side = Fx.side(front);
            double out = reach + 0.4;
            // Every other step: any denser and it hides the body that swung.
            for (int i = -10; i <= 10; i += 2) {
                double angle = Math.toRadians(i * attack.get("arc_degrees") / 20);
                Vec3 at =
                        mob.position()
                                .add(front.scale(Math.cos(angle) * out))
                                .add(side.scale(Math.sin(angle) * out));
                for (int claw = 0; claw < 3; claw++) {
                    Fx.dot(level, THEME.fading(1.4), at.add(0, 0.8 + claw * 0.4 + i * 0.03, 0));
                }
            }
            Vec3 middle = mob.position().add(front.scale(1.6)).add(0, 1.3, 0);
            Fx.burst(level, ParticleTypes.SWEEP_ATTACK, middle, 2, 0.7, 0);
            Fx.burst(level, ParticleTypes.REVERSE_PORTAL, middle, 12, 0.8, 0.05);
            Fx.sound(level, middle, SoundEvents.PLAYER_ATTACK_SWEEP, 1.5, 0.5);
            Fx.sound(level, middle, SoundEvents.PHANTOM_BITE, 1.2, 0.6);
        }
    }

    /**
     * Steps out of the world and back in behind the target, claws first. When enraged it first
     * blinks beside the target, only to throw it off.
     */
    static final class Veil extends Paced {
        private static final int LOCK_TICKS = 14;
        private static final double[] DISTANCES = {2, 1.5, 3};
        private static final int[] HEIGHTS = {0, 1, -1};
        // Degrees from where the target looks.
        private static final float[] BEHIND = {180};
        private static final float[] ASIDE = {90, -90, 40, -40};

        private Veil() {
            super("veil", 16, 22, 25);
        }

        @Override
        boolean suits(Mob mob, LivingEntity target, Values values) {
            return !mob.isPassenger()
                    && mob.distanceTo(target) <= values.get("veil_range")
                    && around(mob, target, target.position(), BEHIND, DISTANCES).isPresent();
        }

        @Override
        void begin(Attack attack) {
            Fx.sound(attack.level(), attack.spot, SoundEvents.ENDERMAN_STARE, 2, 0.6);
            Fx.sound(attack.level(), attack.mob.position(), SoundEvents.PORTAL_TRIGGER, 0.4, 1.6);
        }

        @Override
        void warn(Attack attack, int tick) {
            ServerLevel level = attack.level();
            Mob mob = attack.mob;
            int lock = Math.max(1, attack.windUp - LOCK_TICKS);
            if (tick <= lock && attack.reachable()) {
                attack.spot = attack.target.position();
            }
            if (tick == Math.max(1, attack.windUp - attack.ticks("feint_seconds"))
                    && MoveSet.isEnraged(mob)
                    && attack.present()
                    && !mob.isPassenger()) {
                around(mob, attack.target, attack.target.position(), ASIDE, DISTANCES)
                        .ifPresent(spot -> blink(mob, spot));
            }
            if (tick == lock) {
                attack.spots.clear();
                if (attack.present()) {
                    around(mob, attack.target, attack.spot, BEHIND, DISTANCES)
                            .ifPresent(attack.spots::add);
                }
                Fx.sound(level, attack.spot, SoundEvents.ENDERMAN_SCREAM, 1.5, 0.5);
            }
            // It comes apart.
            Vec3 middle = mob.getBoundingBox().getCenter();
            Fx.gather(level, ParticleTypes.REVERSE_PORTAL, middle, 1.6, 3);
            Fx.burst(level, ParticleTypes.SQUID_INK, middle, tick / 10, 0.35, 0.01);
            if (tick % 3 == 1) {
                double radius = attack.get("radius");
                Vec3 spot = attack.spot.add(0, 0.15, 0);
                Fx.ring(level, THEME.dust(1.3), spot, radius, 20, tick * 0.1);
                if (tick > lock) {
                    Fx.ring(level, THEME.shade(1.6), spot, radius * 0.6, 12, -tick * 0.2);
                    Fx.burst(level, ParticleTypes.WITCH, spot, 6, radius * 0.4, 0);
                }
                // The doorway it will step out of.
                for (Vec3 door : attack.spots) {
                    Fx.line(level, THEME.fading(1.5), door, door.add(0, 3, 0), 0.4);
                    Fx.burst(
                            level,
                            ParticleTypes.REVERSE_PORTAL,
                            door.add(0, 1.5, 0),
                            12,
                            0.3,
                            0.02);
                }
            }
        }

        @Override
        void strike(Attack attack) {
            Mob mob = attack.mob;
            ServerLevel level = attack.level();
            if (mob.isPassenger() || attack.spots.isEmpty()) {
                return;
            }
            Vec3 door = attack.spots.getFirst();
            if (!safe(mob, door, attack.spot)) {
                return;
            }
            blink(mob, door);
            face(mob, attack.spot);
            double radius = attack.get("radius");
            for (LivingEntity victim : Foes.within(mob, attack.spot, radius, 2)) {
                if (mob.hasLineOfSight(victim)
                        && AreaAttacks.melee(mob, victim, attack.get("damage"))) {
                    Effects.give(
                            victim,
                            MobEffects.BLINDNESS,
                            attack.ticks("blindness_seconds"),
                            1,
                            mob);
                }
            }
            Vec3 middle = attack.spot.add(0, 1, 0);
            Fx.burst(level, ParticleTypes.SWEEP_ATTACK, middle, 4, radius * 0.4, 0);
            Fx.burst(level, THEME.fading(2), middle, 30, radius * 0.4, 0);
            Fx.burst(level, ParticleTypes.SQUID_INK, middle, 20, 0.4, 0.15);
            Fx.sound(level, middle, SoundEvents.PLAYER_ATTACK_CRIT, 1.5, 0.5);
        }

        /** A safe place for the mob a few steps from a point, by where the target is looking. */
        static Optional<Vec3> around(
                Mob mob, LivingEntity target, Vec3 point, float[] angles, double[] distances) {
            for (float angle : angles) {
                Vec3 way = Vec3.directionFromRotation(0, target.getViewYRot(1) + angle);
                for (double distance : distances) {
                    for (int height : HEIGHTS) {
                        Vec3 spot =
                                new Vec3(
                                        point.x + way.x * distance,
                                        Math.floor(point.y) + height,
                                        point.z + way.z * distance);
                        if (safe(mob, spot, point)) {
                            return Optional.of(spot);
                        }
                    }
                }
            }
            return Optional.empty();
        }

        /** Solid ground, room to stand, no water, and no wall between it and the point. */
        static boolean safe(Mob mob, Vec3 spot, Vec3 point) {
            Level level = mob.level();
            BlockPos below = BlockPos.containing(spot.x, spot.y - 0.5, spot.z);
            AABB box = mob.getDimensions(Pose.STANDING).makeBoundingBox(spot);
            return level.getBlockState(below).isFaceSturdy(level, below, Direction.UP)
                    && level.noCollision(mob, box)
                    && !level.containsAnyLiquid(box)
                    && level.clip(Aim.clip(point.add(0, 1, 0), spot.add(0, 1, 0), mob)).getType()
                            == HitResult.Type.MISS;
        }

        private static void blink(Mob mob, Vec3 spot) {
            Vec3 from = mob.position();
            mob.getNavigation().stop();
            mob.teleportTo(spot.x, spot.y, spot.z);
            // Tells players now, or its claws would still tear at the old place for up to three ticks.
            mob.hasImpulse = true;
            vanish((ServerLevel) mob.level(), from, mob.getBbHeight(), 1);
            vanish((ServerLevel) mob.level(), spot, mob.getBbHeight(), 1);
        }

        /** A body coming apart or together. Size 1 is the herald's. */
        static void vanish(ServerLevel level, Vec3 foot, double height, double size) {
            Fx.column(level, ParticleTypes.PORTAL, foot, height, 0.8, (int) (30 * size), 0.6);
            Fx.column(level, ParticleTypes.SQUID_INK, foot, height, 0.6, (int) (12 * size), 0.02);
            Fx.sound(level, foot, SoundEvents.ENDERMAN_TELEPORT, 1.5 * size, 0.6);
        }

        static void face(Mob mob, Vec3 point) {
            Vec3 way = point.subtract(mob.position());
            float yaw = (float) Math.toDegrees(Math.atan2(-way.x, way.z));
            mob.setYRot(yaw);
            mob.setYHeadRot(yaw);
            mob.setYBodyRot(yaw);
        }
    }

    /**
     * Its head opens like an eye. Whoever looks at it burns, and whoever looks away is safe. A
     * shield is no help: the harm comes in through the eyes.
     */
    static final class VoidGaze extends Paced {
        private static final int HURT_TICKS = 10;
        private static final int TAIL = 14;
        private static final int STAR_EATER_TAIL = 22;

        private VoidGaze() {
            super("void_gaze", TAIL, TAIL, STAR_EATER_TAIL);
        }

        @Override
        boolean suits(Mob mob, LivingEntity target, Values values) {
            return mob.distanceTo(target) <= values.get("void_gaze_range");
        }

        @Override
        int recovery(Attack attack) {
            return attack.ticks("seconds") + super.recovery(attack);
        }

        /** The eye keeps turning to them, so that looking away is the only way out. */
        @Override
        boolean facesTarget(Attack attack, int tick) {
            return true;
        }

        @Override
        void begin(Attack attack) {
            Vec3 at = attack.mob.position();
            Fx.sound(attack.level(), at, SoundEvents.ELDER_GUARDIAN_CURSE, 3, 0.7);
            Fx.sound(attack.level(), at, SoundEvents.BELL_RESONATE, 3, 0.5);
        }

        @Override
        void warn(Attack attack, int tick) {
            Vec3 head = head(attack.mob);
            double open = Math.min(1, tick / (attack.windUp * 0.8));
            if (tick % 4 == 0) {
                eye(attack, open);
            }
            Fx.gather(attack.level(), ParticleTypes.REVERSE_PORTAL, head, 1.8, 2);
            // A heartbeat that quickens until it looks.
            if (tick % Math.max(3, (attack.windUp - tick) / 3) == 0) {
                Fx.sound(attack.level(), head, SoundEvents.AMETHYST_BLOCK_RESONATE, 2, 0.5 + open);
            }
        }

        @Override
        void strike(Attack attack) {
            Vec3 head = head(attack.mob);
            Fx.sound(attack.level(), head, SoundEvents.ENDERMAN_STARE, 3, 1.4);
            Fx.sound(attack.level(), head, SoundEvents.WARDEN_SONIC_BOOM, 1.5, 1.4);
            Fx.burst(attack.level(), THEME.fading(2), head, 30, 0.5, 0);
            gaze(attack, 0);
        }

        @Override
        void follow(Attack attack, int tick) {
            if (tick < attack.ticks("seconds")) {
                gaze(attack, tick);
            }
        }

        static Vec3 head(Mob mob) {
            return FACE.of(mob);
        }

        private static void gaze(Attack attack, int tick) {
            Mob mob = attack.mob;
            ServerLevel level = attack.level();
            Vec3 head = head(mob);
            if (tick % 4 == 0) {
                eye(attack, 1);
            }
            if (tick % 2 == 0) {
                Fx.burst(level, ParticleTypes.DRAGON_BREATH, head, 4, 0.15, 0.02);
            }
            for (LivingEntity victim :
                    lookingAt(mob, head, attack.get("range"), attack.get("look_degrees"))) {
                Vec3 eyes = victim.getEyePosition();
                if (tick % 2 == 0) {
                    thread(level, head, eyes, 1.1);
                }
                if (attack.mayHurt(victim, HURT_TICKS) && burn(mob, victim, attack.get("damage"))) {
                    Effects.give(
                            victim, MobEffects.DARKNESS, attack.ticks("darkness_seconds"), 1, mob);
                    Fx.sound(level, eyes, SoundEvents.ENDER_EYE_DEATH, 1, 0.5);
                }
            }
        }

        /** Those in range and in sight who have the head within so many degrees of their view. */
        static List<LivingEntity> lookingAt(Mob mob, Vec3 head, double range, double degrees) {
            double edge = Math.cos(Math.toRadians(degrees));
            return Foes.in(mob, mob.getBoundingBox().inflate(range)).stream()
                    .filter(foe ->
                            mob.distanceTo(foe) <= range
                                    && foe.getViewVector(1)
                                                    .dot(
                                                            head.subtract(foe.getEyePosition())
                                                                    .normalize())
                                            >= edge
                                    && mob.hasLineOfSight(foe))
                    .toList();
        }

        /** Shows someone that it has them. */
        static void thread(ServerLevel level, Vec3 head, Vec3 eyes, double size) {
            // Stops short of their eyes, so it doesn't cover the whole screen.
            Vec3 end = eyes.add(head.subtract(eyes).normalize().scale(0.9));
            Fx.crackle(level, THEME.dust(size), head, end, 0.45, 0.2);
        }

        /** Without a place it comes from, a shield can't be held toward it. */
        static boolean burn(Mob mob, LivingEntity victim, double damage) {
            DamageSource source =
                    new DamageSource(
                            mob.damageSources().mobProjectile(mob, mob).typeHolder(), null, mob);
            boolean[] hurt = {false};
            // Damage from no place shoves in a random direction, so put their speed back.
            Vec3 speed = victim.getDeltaMovement();
            Behaviors.withoutHits(() -> hurt[0] = victim.hurt(source, (float) damage));
            victim.setDeltaMovement(speed);
            return hurt[0];
        }

        /** The outline of a great eye around its head, as open as the number says. */
        private static void eye(Attack attack, double open) {
            eye(attack, head(attack.mob), open, 1);
        }

        /** Size 1 is the herald's. */
        static void eye(Attack attack, Vec3 middle, double open, double size) {
            ServerLevel level = attack.level();
            Vec3 side = Fx.side(Vec3.directionFromRotation(0, attack.mob.getYRot()));
            for (int i = -12; i <= 12; i++) {
                double along = i / 12.0;
                Vec3 at = middle.add(side.scale(along * 2.2 * size));
                double lid = 1.15 * size * open * (1 - along * along);
                Fx.dot(level, THEME.dust(0.9 * size), at.add(0, lid, 0));
                Fx.dot(level, THEME.dust(0.9 * size), at.add(0, -lid, 0));
            }
            // The iris, wide enough to leave the head itself in view.
            for (int i = 0; i < 16; i++) {
                double angle = Math.PI * 2 * i / 16;
                Fx.dot(
                        level,
                        THEME.fading(0.8 * size),
                        middle.add(side.scale(Math.cos(angle) * 0.75 * size * open))
                                .add(0, Math.sin(angle) * 0.75 * size * open, 0));
            }
        }
    }

    /**
     * Marks a place near its target and opens a hole there that drags them in and then falls shut.
     * The tugs come apart, so someone sprinting away wins ground between them.
     */
    static final class VoidPull extends Paced {
        private static final int LOCK_TICKS = 10;
        private static final float[] TURNS = {0, 180, 90, -90};
        private static final int DEEPEST_DROP = 4;

        private VoidPull() {
            super("void_pull", 16, 22, 26);
        }

        @Override
        boolean suits(Mob mob, LivingEntity target, Values values) {
            return mob.distanceTo(target) <= values.get("void_pull_range");
        }

        @Override
        void begin(Attack attack) {
            // To one side of the target, so it drags them neither to nor from the herald.
            Vec3 way = attack.spot.subtract(attack.mob.position()).multiply(1, 0, 1).normalize();
            attack.aim = Fx.side(way).scale(attack.mob.getRandom().nextBoolean() ? 1 : -1);
            attack.spot = place(attack, attack.spot);
            Fx.sound(attack.level(), attack.spot, SoundEvents.WARDEN_SONIC_CHARGE, 2, 0.5);
            Fx.sound(attack.level(), attack.spot, SoundEvents.PORTAL_TRIGGER, 0.4, 0.6);
        }

        /** A spot the set way off from a point, with ground under it and no wall between. */
        static Vec3 place(Attack attack, Vec3 from) {
            for (float turn : TURNS) {
                Vec3 at = from.add(Aim.fan(attack.aim, turn).scale(attack.get("offset")));
                if (ground(attack.mob, at) && clear(attack.mob, from, at)) {
                    return Aim.ground(attack.mob, at);
                }
            }
            return Aim.ground(attack.mob, from);
        }

        private static boolean ground(Mob mob, Vec3 at) {
            HitResult hit =
                    mob.level()
                            .clip(Aim.clip(at.add(0, 1, 0), at.subtract(0, DEEPEST_DROP, 0), mob));
            return hit.getType() != HitResult.Type.MISS;
        }

        private static boolean clear(Mob mob, Vec3 from, Vec3 to) {
            return mob.level().clip(Aim.clip(from.add(0, 1, 0), to.add(0, 1, 0), mob)).getType()
                    == HitResult.Type.MISS;
        }

        @Override
        void warn(Attack attack, int tick) {
            ServerLevel level = attack.level();
            if (tick <= attack.windUp - LOCK_TICKS && attack.reachable()) {
                attack.spot = place(attack, attack.target.position());
            }
            Vec3 heart = attack.spot.add(0, 1, 0);
            Fx.gather(level, ParticleTypes.REVERSE_PORTAL, heart, 2, 4);
            if (tick % 4 == 1) {
                Vec3 floor = attack.spot.add(0, 0.15, 0);
                Fx.ring(level, THEME.dust(1.5), floor, attack.get("radius"), 24, tick * 0.1);
                Fx.ring(level, THEME.shade(1.3), floor, attack.get("reach"), 40, -tick * 0.02);
                Fx.burst(level, ParticleTypes.SQUID_INK, heart, 3, 0.15, 0.01);
            }
            // A thread from its hands to where the hole will be.
            if (tick % 3 == 0) {
                Fx.crackle(level, THEME.fading(0.8), HAND.of(attack.mob), heart, 0.8, 0.3);
            }
        }

        @Override
        void strike(Attack attack) {
            Fx.sound(attack.level(), attack.spot, SoundEvents.WARDEN_SONIC_BOOM, 1.5, 0.5);
            Fx.sound(attack.level(), attack.spot, SoundEvents.ENDERMAN_SCREAM, 2, 0.5);
            Spells.cast(
                    attack.mob,
                    new Singularity(
                            attack.mob,
                            attack.spot,
                            attack.get("radius"),
                            attack.get("reach"),
                            attack.get("strength"),
                            Math.max(1, attack.ticks("interval_seconds")),
                            attack.ticks("seconds"),
                            attack.get("damage"),
                            1));
        }
    }

    /**
     * The hole itself. With no damage it only drags, and closes without falling shut. Size 1 is the
     * herald's.
     */
    static final class Singularity implements Spells.Spell {
        private static final double HEIGHT = 3;

        private final Mob caster;
        private final ServerLevel level;
        private final Vec3 center;
        private final double radius;
        private final double reach;
        private final double strength;
        private final int interval;
        private final int life;
        private final double damage;
        private final double size;
        private int age;

        Singularity(
                Mob caster,
                Vec3 center,
                double radius,
                double reach,
                double strength,
                int interval,
                int life,
                double damage,
                double size) {
            this.caster = caster;
            this.level = (ServerLevel) caster.level();
            this.center = center;
            this.radius = radius;
            this.reach = reach;
            this.strength = strength;
            this.interval = interval;
            this.life = life;
            this.damage = damage;
            this.size = size;
        }

        @Override
        public boolean tick() {
            show();
            if (age % interval == 0) {
                Foes.within(caster, center, reach, HEIGHT).forEach(this::drag);
            }
            if (++age < life) {
                return true;
            }
            if (damage > 0) {
                collapse();
            } else {
                close();
            }
            return false;
        }

        private void show() {
            Vec3 heart = center.add(0, 1, 0);
            // Swells as it nears its end.
            double swell = (0.2 + 0.4 * age / life) * size;
            Fx.burst(level, THEME.shade(4 * size), heart, 6, swell * 0.5, 0);
            Fx.burst(level, ParticleTypes.SQUID_INK, heart, 3, swell * 0.3, 0);
            Fx.gather(level, ParticleTypes.REVERSE_PORTAL, heart, 2.5 * size, 5);
            Vec3 floor = center.add(0, 0.15, 0);
            // Arms of a whirlpool, all winding in.
            for (int arm = 0; arm < 4; arm++) {
                double along = 1 - (age % 16) / 16.0;
                Fx.dot(
                        level,
                        THEME.fading(1.5 * size),
                        Fx.around(floor, reach * along, Math.PI / 2 * arm + along * 4));
            }
            if (age % 4 == 0) {
                // The inner ring is where it will hurt.
                if (damage > 0) {
                    Fx.ring(level, THEME.dust(1.5), floor, radius, 24, age * 0.15);
                }
                Fx.ring(level, THEME.shade(1.2 * size), floor, reach, 32, 0);
            }
            if (age % 10 == 0) {
                double pitch = 0.5 + (double) age / life;
                Fx.sound(level, heart, SoundEvents.PORTAL_AMBIENT, 2 * size, pitch);
                Fx.sound(level, heart, SoundEvents.WARDEN_HEARTBEAT, 2 * size, 1);
            }
        }

        private void close() {
            Vec3 heart = center.add(0, 1, 0);
            Fx.burst(level, THEME.fading(2 * size), heart, 20, 0.3, 0);
            Fx.burst(level, ParticleTypes.SQUID_INK, heart, 15, 0.1, 0.08);
            Fx.sound(level, heart, SoundEvents.ENDER_EYE_DEATH, 1, 0.5);
        }

        private void drag(LivingEntity victim) {
            Vec3 way = center.subtract(victim.position()).multiply(1, 0, 1);
            double distance = way.length();
            if (distance < 0.3 || !VoidPull.clear(caster, center, victim.position())) {
                return;
            }
            Vec3 step = way.normalize();
            // Never over a drop.
            if (!VoidPull.ground(
                    caster, victim.position().add(step.scale(Math.min(1, distance))))) {
                return;
            }
            // Replaces their speed, not their height, so their own steps count again right after.
            Vec3 speed = step.scale(Math.min(strength, distance * 0.4));
            victim.setDeltaMovement(speed.x, victim.getDeltaMovement().y, speed.z);
            victim.hurtMarked = true;
        }

        private void collapse() {
            for (LivingEntity victim : Foes.within(caster, center, radius, HEIGHT)) {
                if (VoidPull.clear(caster, center, victim.position())) {
                    Foes.hurt(caster, victim, damage, true);
                }
            }
            Vec3 heart = center.add(0, 1, 0);
            Fx.burst(level, ParticleTypes.SONIC_BOOM, heart, 1, 0, 0);
            Fx.burst(level, ParticleTypes.SQUID_INK, heart, 60, 0.2, 0.3);
            Fx.burst(level, THEME.fading(2.5), heart, 60, radius * 0.5, 0);
            Fx.column(level, ParticleTypes.REVERSE_PORTAL, center, HEIGHT, radius, 60, 0.3);
            Fx.ring(level, THEME.dust(2), center.add(0, 0.2, 0), radius, 32, 0);
            Fx.debris(level, center, 40, radius * 0.5);
            Fx.sound(level, heart, SoundEvents.GENERIC_EXPLODE.value(), 1.5, 0.5);
            Fx.sound(level, heart, SoundEvents.ENDERMAN_TELEPORT, 2, 0.5);
        }
    }

    /** Small tears open behind its shoulders and orbs drift out of them after the target. */
    private static final class RiftOrbs extends Paced {
        private static final int RECOVERY = 40;

        private RiftOrbs() {
            super("rift_orbs", RECOVERY, RECOVERY, 48);
        }

        @Override
        boolean suits(Mob mob, LivingEntity target, Values values) {
            double distance = mob.distanceTo(target);
            return distance >= values.get("rift_orbs_min_range")
                    && distance <= values.get("rift_orbs_range");
        }

        private static int count(Attack attack) {
            return attack.whole(MoveSet.isEnraged(attack.mob) ? "enraged_count" : "count");
        }

        private static int interval(Attack attack) {
            return Math.max(1, attack.ticks("interval_seconds"));
        }

        private static Vec3 tear(Mob mob, int index) {
            // Right and left in turn, each a little higher.
            return TEAR.of(mob, index % 2 == 0 ? 1 : -1, (index / 2) * 0.45);
        }

        @Override
        int recovery(Attack attack) {
            int last = (count(attack) - 1) * interval(attack);
            return Math.max(super.recovery(attack), last + byTier(tier(attack.mob), 8, 16, 24));
        }

        @Override
        void begin(Attack attack) {
            Fx.sound(attack.level(), attack.mob.position(), SoundEvents.PORTAL_TRIGGER, 0.5, 1.9);
            Fx.sound(attack.level(), attack.mob.position(), SoundEvents.ENDERMAN_AMBIENT, 2, 0.5);
        }

        @Override
        void warn(Attack attack, int tick) {
            if (tick % 2 != 0) {
                return;
            }
            double open = (double) tick / attack.windUp;
            for (int i = 0; i < count(attack); i++) {
                Vec3 at = tear(attack.mob, i);
                slit(attack, at, open);
                Fx.gather(attack.level(), ParticleTypes.REVERSE_PORTAL, at, 0.8, 1);
            }
        }

        private static void slit(Attack attack, Vec3 at, double open) {
            ServerLevel level = attack.level();
            Fx.line(
                    level,
                    THEME.dust(0.9),
                    at.add(0, -0.7 * open, 0),
                    at.add(0, 0.7 * open, 0),
                    0.15);
            Fx.burst(level, ParticleTypes.SQUID_INK, at, 1, 0.05, 0);
        }

        @Override
        void strike(Attack attack) {
            launch(attack, 0);
        }

        @Override
        void follow(Attack attack, int tick) {
            int interval = interval(attack);
            for (int i = tick / interval + 1; i < count(attack); i++) {
                if (tick % 3 == 0) {
                    slit(attack, tear(attack.mob, i), 1);
                }
            }
            if (tick % interval == 0 && tick / interval < count(attack)) {
                launch(attack, tick / interval);
            }
        }

        private static void launch(Attack attack, int index) {
            Mob mob = attack.mob;
            Vec3 from = THROW.of(mob, index % 2 == 0 ? 1 : -1, (index / 2) * 0.45);
            // Shared, each player gets theirs in turn.
            List<LivingEntity> players = attack.shared();
            LivingEntity meant =
                    players.size() < 2
                            ? attack.reachable() ? attack.target : null
                            : players.get(index % Math.min(players.size(), Picks.SPREAD_MOST));
            Vec3 way = meant != null ? Aim.at(from, meant) : attack.aim;
            way = Aim.fan(way, index % 2 == 0 ? 30 : -30);
            Orb orb =
                    new Orb(
                            mob,
                            from,
                            way.scale(attack.get("speed")),
                            attack.get("damage"),
                            attack.ticks("levitation_seconds"),
                            1);
            orb.seek(meant, attack.get("turn_degrees"), attack.ticks("seconds"));
            orb.launch();
            Fx.burst(attack.level(), THEME.fading(1.8), from, 12, 0.25, 0);
            Fx.sound(attack.level(), from, SoundEvents.ILLUSIONER_CAST_SPELL, 1.5, 0.5);
        }
    }

    /** Size 1 is the herald's. */
    static final class Orb extends Bolt {
        private final double damage;
        private final int levitation;
        private final double size;

        Orb(Mob caster, Vec3 from, Vec3 velocity, double damage, int levitation, double size) {
            super(caster, from, velocity);
            this.damage = damage;
            this.levitation = levitation;
            this.size = size;
        }

        void seek(LivingEntity target, double degrees, int ticks) {
            homing = target;
            turn = degrees;
            life = ticks;
            radius = 0.35;
        }

        @Override
        protected void trail(Vec3 from, Vec3 to) {
            // Bigger dust lingers for seconds, and the orb would be lost in its own trail.
            Fx.burst(level, THEME.dust(0.6 * size), to, (int) (14 * size), 0.16 * size, 0);
            Fx.burst(level, THEME.shade(0.5 * size), to, (int) (6 * size), 0.1 * size, 0);
            if (age % 3 == 0) {
                Fx.burst(level, ParticleTypes.REVERSE_PORTAL, from, 1, 0.05, 0.01);
            }
            if (age % 20 == 1) {
                Fx.sound(level, to, SoundEvents.PORTAL_AMBIENT, 0.6 * size, 2);
            }
        }

        @Override
        protected void hit(LivingEntity victim) {
            if (Foes.hurt(caster, victim, damage, true)) {
                Effects.give(victim, MobEffects.LEVITATION, levitation, 1, caster);
            }
            fade();
        }

        @Override
        protected void fade() {
            Fx.burst(level, THEME.fading(2 * size), position, (int) (15 * size), 0.3 * size, 0);
            Fx.burst(level, ParticleTypes.SQUID_INK, position, (int) (6 * size), 0.1, 0.08);
            Fx.sound(level, position, SoundEvents.ENDER_EYE_DEATH, size, 0.6);
        }
    }

    /** Its head splits wide and it screams the void open around it. */
    private static final class Scream extends Enrage {
        private Scream() {
            super(THEME, SoundEvents.ENDERMAN_SCREAM, 0.5, 16);
        }

        @Override
        int windUp(Mob mob, Values values) {
            return warning(tier(mob), values, "enrage_windup_seconds");
        }

        @Override
        int recovery(Attack attack) {
            return byTier(tier(attack.mob), super.recovery(attack), 30, 32);
        }

        @Override
        void warn(Attack attack, int tick) {
            super.warn(attack, tick);
            Vec3 head = SCREAM.of(attack.mob);
            Fx.gather(attack.level(), ParticleTypes.REVERSE_PORTAL, head, 2, 4);
            if (tick == 1) {
                Fx.sound(attack.level(), head, SoundEvents.WARDEN_SONIC_CHARGE, 2, 0.7);
            }
        }

        @Override
        void strike(Attack attack) {
            super.strike(attack);
            ServerLevel level = attack.level();
            Vec3 foot = attack.mob.position();
            Vec3 head = SCREAM.of(attack.mob);
            Fx.burst(level, ParticleTypes.SONIC_BOOM, head, 1, 0, 0);
            Fx.burst(level, ParticleTypes.SQUID_INK, head, 50, 0.2, 0.3);
            Fx.column(level, ParticleTypes.REVERSE_PORTAL, foot, 6, 1.5, 80, 0.2);
            Fx.sound(level, head, SoundEvents.ENDERMAN_STARE, 3, 0.5);
            Fx.sound(level, head, SoundEvents.ENDER_DRAGON_GROWL, 1, 0.6);
        }
    }

    /** How loud a noise is. A louder one takes its attention from a quieter one. */
    private enum Loudness {
        QUIET,
        LOUD,
        /** It was hit. */
        STRUCK
    }

    /** Something heard: where, and who made it. */
    private record Noise(Vec3 at, Loudness loudness, @Nullable UUID maker) {}

    /**
     * Its eye is torn and sealed shut, so it hunts by sound: it walks to the last noise it heard
     * and sweeps there with its claws. Standing still and sneaking make no noise.
     */
    static final class Sightless extends Exposure {
        // How long a noise keeps its claim against another maker's that is no louder.
        private static final int HOLD_TICKS = 20;
        private static final int STUCK_TICKS = 30;
        private static final double EYE_HEIGHT = 2.8;
        private static final Fx.Theme BLACK = new Fx.Theme(0x050208, 0x000000);
        // Less than this in a tick is not a step.
        private static final double STEP = 0.03;

        // How long a player it has struck may be in the air, and how long if they never leave the
        // ground.
        private static final int FLIGHT_TICKS = 40;
        private static final int SLIDE_TICKS = 10;

        /** What a player was doing a tick ago, to hear what changed. */
        private record Seen(
                Vec3 at, boolean grounded, float health, @Nullable DamageSource hurtBy) {}

        /** A player thrown by its claws, whose flight and landing are its own doing. */
        private static final class Flight {
            private final int since;
            private boolean airborne;

            private Flight(int since) {
                this.since = since;
            }
        }

        private final DynamicGameEventListener<Ears> ears =
                new DynamicGameEventListener<>(new Ears());
        private final List<Noise> fresh = new ArrayList<>();
        private Map<UUID, Seen> seen = new HashMap<>();
        private final Map<UUID, Flight> thrown = new HashMap<>();
        @Nullable private Noise following;
        private int followedAt;
        private boolean swept;
        private int sweptAt;
        private int clickedAt;
        // How near it has come to the noise, and when it last came nearer.
        private double nearest;
        private int nearerAt;
        @Nullable private Vec3 walkingTo;
        @Nullable private LivingEntity before;

        /** How long the eye takes to open again. */
        private int opening() {
            return byTier(tier(mob), 20, 26, 40);
        }

        /** Where the noise it follows came from, or null while it has heard none. */
        @Nullable
        Vec3 heard() {
            return following == null ? null : following.at;
        }

        @Override
        Control control() {
            return Control.STEERED;
        }

        @Override
        boolean mayUseBasics() {
            return true;
        }

        /** It goes by sound, not by who did it the most damage. */
        @Override
        boolean followsAggro() {
            return false;
        }

        @Override
        void begin() {
            before = mob.getTarget();
            mob.setTarget(null);
            ears.add(level());
            listenToPlayers(); // what they were doing, so that the next tick can tell
            fresh.clear();

            play("eye_seals", byTier(tier(mob), 8, 12, 18), byTier(tier(mob), 16, 24, 36));
            loop("sightless");
            glow(0.05F);
            Vec3 eye = eye();
            Fx.sound(level(), eye, SoundEvents.ENDERMAN_SCREAM, 3, 0.5);
            Fx.sound(level(), eye, SoundEvents.ENDERMAN_DEATH, 1.5, 1.6);
            Fx.sound(level(), eye, SoundEvents.SCULK_SHRIEKER_BREAK, 2, 0.5);
            Fx.burst(level(), ParticleTypes.SQUID_INK, eye, 30, 0.2, 0.12);
            Fx.burst(level(), THEME.fading(1.5), eye, 20, 0.3, 0);
        }

        @Override
        void tick(int age) {
            ears.move(level());
            mob.setTarget(null);
            listenToPlayers();
            choose();
            fresh.clear();
            showSealedEye(age);
            if (remaining() <= opening()) {
                open();
                return;
            }
            showRipples(age);
            // Not while its hands are still on the way to its face.
            if (!MoveSet.isAttacking(mob) && age >= byTier(tier(mob), 0, 24, 36)) {
                hunt(age);
            }
        }

        @Override
        void hurt(DamageSource source, float lost) {
            // Every hit is a noise, wherever it came from: it turns to where the attacker stood.
            if (source.getEntity() instanceof LivingEntity attacker && attacker != mob) {
                fresh.add(new Noise(attacker.position(), Loudness.STRUCK, attacker.getUUID()));
            }
        }

        @Override
        void end(Ending ending) {
            ears.remove(level());
            if (ending == Ending.CUT_SHORT) {
                return;
            }
            mob.getNavigation().stop();
            LivingEntity next = firstSeen();
            if (next == null && before != null && before.isAlive() && before.level() == level()) {
                next = before;
            }
            if (next != null) {
                face(next.position());
                mob.setTarget(next);
            }
            Vec3 eye = eye();
            Fx.sound(level(), eye, SoundEvents.ENDERMAN_SCREAM, 2, 1.2);
            Fx.burst(level(), THEME.fading(2), eye, 30, 0.3, 0);
            Fx.burst(level(), ParticleTypes.REVERSE_PORTAL, eye, 30, 0.2, 0.15);
        }

        /**
         * Whom it hears, and so where it goes: the one place that decides it. The loudest noise
         * wins, and of equally loud ones the nearest. A hit always turns it. Otherwise it stays
         * with the one it follows while that one is heard, and for a moment after.
         */
        private void choose() {
            Comparator<Noise> claim =
                    Comparator.<Noise, Loudness>comparing(Noise::loudness)
                            .thenComparingDouble(noise -> -noise.at.distanceToSqr(mob.position()));
            Noise best = fresh.stream().max(claim).orElse(null);
            if (best == null) {
                return;
            }
            if (following != null
                    && best.loudness != Loudness.STRUCK
                    && best.loudness.compareTo(following.loudness) <= 0
                    && age() - followedAt < HOLD_TICKS) {
                UUID maker = following.maker;
                best =
                        fresh.stream()
                                .filter(noise -> Objects.equals(noise.maker, maker))
                                .max(claim)
                                .orElse(null);
                if (best == null) {
                    return;
                }
            }
            follow(best);
        }

        private void follow(Noise noise) {
            boolean elsewhere = following == null || following.at.distanceToSqr(noise.at) > 1;
            following = noise;
            followedAt = age();
            // More noise from the same place is worth another sweep, once the last is over.
            if (elsewhere || age() - sweptAt > Swipe.sightlessTicks(tier(mob), values)) {
                swept = false;
            }
            if (!elsewhere) {
                return;
            }
            nearest = Double.MAX_VALUE;
            nearerAt = age();
            if (age() - clickedAt >= 8) {
                clickedAt = age();
                Fx.sound(level(), noise.at, SoundEvents.SCULK_CLICKING, 2.5, 0.7);
                Fx.sound(level(), eye(), SoundEvents.ENDERMAN_AMBIENT, 1.5, 0.5);
                Fx.burst(level(), THEME.dust(1.6), noise.at.add(0, 0.4, 0), 10, 0.25, 0);
            }
        }

        /** Adds a noise if it is near enough to be heard. */
        private void notice(Vec3 at, Loudness loudness, @Nullable UUID maker) {
            String range =
                    loudness == Loudness.QUIET ? "sightless_quiet_range" : "sightless_loud_range";
            if (at.distanceTo(mob.position()) <= grown(values.get(range))) {
                fresh.add(new Noise(at, loudness, maker));
            }
        }

        /** What can be told from the players themselves. Projectiles are heard by the ears. */
        private void listenToPlayers() {
            Map<UUID, Seen> now = new HashMap<>();
            for (ServerPlayer player : level().players()) {
                if (!Effects.canAffect(player)) {
                    continue;
                }
                Vec3 at = player.position();
                float health = player.getHealth() + player.getAbsorptionAmount();
                DamageSource hurtBy = player.getLastDamageSource();
                Seen last = seen.get(player.getUUID());
                now.put(player.getUUID(), new Seen(at, player.onGround(), health, hurtBy));
                if (last != null
                        && hurtBy != null
                        && hurtBy != last.hurtBy
                        && hurtBy.getEntity() == mob) {
                    thrown.put(player.getUUID(), new Flight(age()));
                }
                // A swing that began since its last tick.
                boolean attacks = player.swinging && player.swingTime < 0;
                UseAnim use = player.getUseItem().getUseAnimation();
                boolean eats = player.isUsingItem() && (use == UseAnim.EAT || use == UseAnim.DRINK);
                boolean pain = last != null && health < last.health && !isItsDoing(hurtBy, player);
                if (attacks || eats || pain) {
                    notice(at, Loudness.LOUD, player.getUUID());
                }
                if (last == null || isThrown(player)) {
                    continue;
                }
                Vec3 step = at.subtract(last.at);
                boolean jumped = last.grounded && !player.onGround() && step.y > 0.1;
                boolean landed = !last.grounded && player.onGround();
                if (jumped || landed) {
                    notice(at, Loudness.LOUD, player.getUUID());
                    continue;
                }
                boolean rides = player.isPassenger() || player.isFallFlying();
                if (!player.isShiftKeyDown()
                        && step.horizontalDistance() > STEP
                        && (player.onGround() || rides || player.isInWater())) {
                    Loudness loudness =
                            player.isSprinting() || rides ? Loudness.LOUD : Loudness.QUIET;
                    notice(at, loudness, player.getUUID());
                }
            }
            seen = now;
        }

        /** Damage it did itself, or that lingers from its hit, which would give its victim away. */
        private boolean isItsDoing(@Nullable DamageSource source, ServerPlayer player) {
            if (source == null) {
                return false;
            }
            boolean lingers =
                    source.is(DamageTypes.MAGIC)
                            || source.is(DamageTypes.WITHER)
                            || source.is(DamageTypes.ON_FIRE);
            return source.getEntity() == mob
                    || source.getEntity() == null && lingers && player.getLastHurtByMob() == mob;
        }

        /** Still on the way from its claws, up to and with the tick they come down. */
        private boolean isThrown(ServerPlayer player) {
            Flight flight = thrown.get(player.getUUID());
            if (flight == null) {
                return false;
            }
            int ticks = age() - flight.since;
            flight.airborne |= !player.onGround();
            if (flight.airborne && player.onGround()
                    || !flight.airborne && ticks >= SLIDE_TICKS
                    || ticks >= FLIGHT_TICKS) {
                thrown.remove(player.getUUID());
            }
            return true;
        }

        /** Walks to the noise and sweeps there, then stands and listens. */
        private void hunt(int age) {
            if (following == null || swept) {
                stand("sightless");
                return;
            }
            Vec3 spot = following.at;
            Vec3 way = spot.subtract(mob.position());
            double reach = values.get("swipe_reach") * 0.75 + mob.getBbWidth() / 2;
            boolean there = way.horizontalDistance() <= reach && Math.abs(way.y) < grown(3);
            boolean moved = walkingTo == null || walkingTo.distanceToSqr(spot) > 0.25;
            if (!there && (moved || age % 10 == 0)) {
                walkingTo = spot;
                mob.getNavigation().moveTo(spot.x, spot.y, spot.z, values.get("sightless_speed"));
            }
            // Also when it can get no nearer, such as to someone up high. Not while it is in the
            // air, as after a hit, when it can't look for a way.
            double distance = way.length();
            if (distance < nearest - 0.25 || !mob.onGround()) {
                nearest = Math.min(nearest, distance);
                nearerAt = age;
            }
            boolean stuck = age - nearerAt > STUCK_TICKS;
            if (!there && !stuck) {
                loop("sightless_walk");
                return;
            }
            stand("sightless");
            face(spot);
            // None is started that would still run when the eye begins to open.
            if (remaining() > opening() + Swipe.sightlessTicks(tier(mob), values)
                    && useBasic("swipe", null)) {
                swept = true;
                sweptAt = age;
            }
        }

        private void stand(String animation) {
            mob.getNavigation().stop();
            walkingTo = null;
            loop(animation);
        }

        /** The warning that it will see again: it stops and turns to the nearest player. */
        private void open() {
            if (remaining() == opening()) {
                play("eye_opens", byTier(tier(mob), 16, 22, 24), opening());
                Fx.sound(level(), eye(), SoundEvents.ENDERMAN_STARE, 3, 1.2);
                Fx.sound(level(), eye(), SoundEvents.PORTAL_TRIGGER, 0.6, 1.8);
            }
            if (MoveSet.isAttacking(mob)) {
                return;
            }
            stand("sightless");
            LivingEntity first = firstSeen();
            if (first != null) {
                face(first.position());
            }
            // A slit that widens.
            Vec3 eye = eye();
            double open = 1 - (double) remaining() / opening();
            Vec3 side = Fx.side(Vec3.directionFromRotation(0, mob.getYRot()));
            for (int i = -3; i <= 3; i++) {
                double along = i / 3.0;
                Vec3 at = eye.add(side.scale(along * 0.5));
                Vec3 lid = new Vec3(0, 0.35 * open * (1 - along * along), 0);
                Fx.dot(level(), THEME.dust(0.8), at.add(lid));
                Fx.dot(level(), THEME.dust(0.8), at.subtract(lid));
            }
            Fx.gather(level(), ParticleTypes.REVERSE_PORTAL, eye, 1.2, 3);
        }

        /**
         * Black over the eyes, which players without the model see too. Little of it, as ink
         * lingers and would hide the whole head.
         */
        private void showSealedEye(int age) {
            if (remaining() <= opening()) {
                return;
            }
            if (age % 2 == 0) {
                Fx.burst(level(), BLACK.dust(1.2), eye(), 3, 0.1, 0);
            }
        }

        /** Rings that spread from the noise it follows, one after another. */
        private void showRipples(int age) {
            if (following == null || swept && age - sweptAt > HOLD_TICKS || age % 5 != 0) {
                return;
            }
            Vec3 floor = Aim.ground(mob, following.at).add(0, 0.15, 0);
            int wave = age / 5 % 3;
            double radius = 0.3 + 0.8 * wave;
            Fx.ring(level(), THEME.dust(1.4 - 0.3 * wave), floor, radius, 8 + 9 * wave, 0);
        }

        private Vec3 eye() {
            return AffixedMobs.get(mob).tier().isMiniboss()
                    ? BOWED.of(mob)
                    : Aim.point(mob, 0.3, grown(EYE_HEIGHT), 0);
        }

        /**
         * Whom it goes for once it sees again: whoever did it the most damage lately, or else the
         * nearest player.
         */
        @Nullable
        private LivingEntity firstSeen() {
            double range = mob.getAttributeValue(Attributes.FOLLOW_RANGE);
            for (Aggro.Fighter fighter : Aggro.fight(mob)) {
                if (fighter.distance() <= range && !fighter.player().isInvisible()) {
                    return fighter.player();
                }
            }
            return Effects.playersNear(mob, range).stream()
                    .min(Comparator.comparingDouble(mob::distanceToSqr))
                    .orElse(null);
        }

        private void face(Vec3 point) {
            Vec3 way = point.subtract(mob.position());
            float yaw = (float) Math.toDegrees(Math.atan2(-way.x, way.z));
            mob.setYRot(yaw);
            mob.setYHeadRot(yaw);
            mob.setYBodyRot(yaw);
        }

        /** Hears arrows and other projectiles, shot and landing. */
        private final class Ears implements GameEventListener {
            @Override
            public PositionSource getListenerSource() {
                return new EntityPositionSource(mob, mob.getEyeHeight());
            }

            @Override
            public int getListenerRadius() {
                return (int) Math.ceil(grown(values.get("sightless_loud_range")));
            }

            @Override
            public boolean handleGameEvent(
                    ServerLevel level,
                    Holder<GameEvent> event,
                    GameEvent.Context context,
                    Vec3 at) {
                Entity source = context.sourceEntity();
                if (event.equals(GameEvent.PROJECTILE_SHOOT) && source != mob) {
                    // Where the shooter stands. Without one, such as a dispenser, where it began.
                    notice(
                            source == null ? at : source.position(),
                            Loudness.LOUD,
                            source == null ? null : source.getUUID());
                    return true;
                }
                if (event.equals(GameEvent.PROJECTILE_LAND)
                        && source instanceof Projectile projectile
                        && projectile.getOwner() != mob
                        // One that hit it is told by the hit.
                        && !mob.getBoundingBox().inflate(0.75).contains(projectile.position())) {
                    Entity owner = projectile.getOwner();
                    notice(
                            projectile.position(),
                            Loudness.LOUD,
                            (owner == null ? projectile : owner).getUUID());
                    return true;
                }
                return false;
            }
        }
    }
}
