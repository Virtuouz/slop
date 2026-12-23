package io.github.virtuouz.slop.mobaffixes.behavior;

import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** The Void Herald: an enderman that opens holes in the world. */
final class VoidHeraldMoves extends MoveSet {
    static final double SIZE = 1.1;

    private static final Fx.Theme THEME = Fx.VOID;

    VoidHeraldMoves() {
        super(
                SIZE,
                new Scream(),
                List.of(
                        new Swipe(),
                        new Veil(),
                        new VoidPull(),
                        new VoidGaze(),
                        new RiftOrbs(),
                        new UmbralRifts()));
    }

    /** The long claws rake everything in front of it. */
    private static final class Swipe extends Move {
        private Swipe() {
            super("swipe", 13);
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
            // The raised claw smokes.
            Vec3 claw = Aim.point(attack.mob, -0.2, 2.3, 1.1);
            Fx.burst(attack.level(), ParticleTypes.REVERSE_PORTAL, claw, 3, 0.15, 0.02);
            Fx.burst(attack.level(), THEME.dust(1.1), claw, 2, 0.2, 0);
        }

        @Override
        void strike(Attack attack) {
            Mob mob = attack.mob;
            ServerLevel level = attack.level();
            double reach = attack.get("reach");
            Vec3 front = Vec3.directionFromRotation(0, mob.getYRot());
            double edge = Math.cos(Math.toRadians(attack.get("arc_degrees") / 2));
            for (LivingEntity victim :
                    Foes.in(mob, mob.getBoundingBox().inflate(reach, 1, reach))) {
                Vec3 way = victim.position().subtract(mob.position()).multiply(1, 0, 1);
                if ((way.length() < 0.8 || way.normalize().dot(front) >= edge)
                        && AreaAttacks.inReach(mob, victim, reach)
                        && mob.hasLineOfSight(victim)) {
                    AreaAttacks.melee(mob, victim, attack.get("damage"));
                }
            }
            // Three claw marks across the whole arc.
            Vec3 side = Fx.side(front);
            double out = reach + 0.4;
            for (int i = -10; i <= 10; i++) {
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
            Fx.burst(level, ParticleTypes.SWEEP_ATTACK, middle, 3, 0.7, 0);
            Fx.burst(level, ParticleTypes.REVERSE_PORTAL, middle, 25, 0.8, 0.05);
            Fx.sound(level, middle, SoundEvents.PLAYER_ATTACK_SWEEP, 1.5, 0.5);
            Fx.sound(level, middle, SoundEvents.PHANTOM_BITE, 1.2, 0.6);
        }
    }

    /**
     * Steps out of the world and back in behind the target, claws first. When enraged it first
     * blinks beside the target, only to throw it off.
     */
    private static final class Veil extends Move {
        private static final int LOCK_TICKS = 14;
        private static final double[] DISTANCES = {2, 1.5, 3};
        private static final int[] HEIGHTS = {0, 1, -1};
        // Degrees from where the target looks.
        private static final float[] BEHIND = {180};
        private static final float[] ASIDE = {90, -90, 40, -40};

        private Veil() {
            super("veil", 16);
        }

        @Override
        boolean suits(Mob mob, LivingEntity target, Values values) {
            return !mob.isPassenger()
                    && mob.distanceTo(target) <= values.get("veil_range")
                    && around(mob, target, target.position(), BEHIND).isPresent();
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
                    && attack.reachable()
                    && !mob.isPassenger()) {
                around(mob, attack.target, attack.target.position(), ASIDE)
                        .ifPresent(spot -> blink(mob, spot));
            }
            if (tick == lock) {
                attack.spots.clear();
                if (attack.reachable()) {
                    around(mob, attack.target, attack.spot, BEHIND).ifPresent(attack.spots::add);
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
        private static Optional<Vec3> around(
                Mob mob, LivingEntity target, Vec3 point, float[] angles) {
            for (float angle : angles) {
                Vec3 way = Vec3.directionFromRotation(0, target.getViewYRot(1) + angle);
                for (double distance : DISTANCES) {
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
        private static boolean safe(Mob mob, Vec3 spot, Vec3 point) {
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
            vanish((ServerLevel) mob.level(), from, mob.getBbHeight());
            vanish((ServerLevel) mob.level(), spot, mob.getBbHeight());
        }

        private static void vanish(ServerLevel level, Vec3 foot, double height) {
            Fx.column(level, ParticleTypes.PORTAL, foot, height, 0.8, 30, 0.6);
            Fx.column(level, ParticleTypes.SQUID_INK, foot, height, 0.6, 12, 0.02);
            Fx.sound(level, foot, SoundEvents.ENDERMAN_TELEPORT, 1.5, 0.6);
        }

        private static void face(Mob mob, Vec3 point) {
            Vec3 way = point.subtract(mob.position());
            float yaw = (float) Math.toDegrees(Math.atan2(-way.x, way.z));
            mob.setYRot(yaw);
            mob.setYHeadRot(yaw);
            mob.setYBodyRot(yaw);
        }
    }

    /** The split head opens and the space around drags inward. */
    private static final class VoidPull extends Move {
        // Blocks a player slides for each block a tick of speed, with this lift.
        private static final double REACH = 4.8;
        private static final double LIFT = 0.36;
        // They end up this far from it at the closest.
        private static final double NEAREST = 1.5;
        private static final int DEEPEST_DROP = 4;

        private VoidPull() {
            super("void_pull", 16);
        }

        @Override
        boolean suits(Mob mob, LivingEntity target, Values values) {
            double distance = mob.distanceTo(target);
            return distance >= values.get("void_pull_min_range")
                    && distance <= values.get("void_pull_range");
        }

        @Override
        void begin(Attack attack) {
            Fx.sound(
                    attack.level(), attack.mob.position(), SoundEvents.WARDEN_SONIC_CHARGE, 2, 0.5);
            Fx.sound(attack.level(), attack.mob.position(), SoundEvents.PORTAL_AMBIENT, 1, 0.5);
        }

        @Override
        void warn(Attack attack, int tick) {
            ServerLevel level = attack.level();
            Mob mob = attack.mob;
            double range = attack.get("range");
            Vec3 foot = mob.position().add(0, 0.2, 0);
            Vec3 maw = Aim.point(mob, 0.3, 2.8, 0);
            Fx.gather(level, ParticleTypes.REVERSE_PORTAL, maw, 1.2, 3);
            if (tick % 5 == 1) {
                // The true edge of it, and a ring closing in from there.
                Fx.ring(level, THEME.dust(1.4), foot, range, 48, 0);
                double closing = range * (1 - (tick % 15) / 15.0);
                Fx.ring(level, THEME.shade(1.5), foot, closing, 24, tick * 0.3);
            }
            if (tick % 3 == 0) {
                for (LivingEntity victim : caught(attack)) {
                    Vec3 chest = victim.getBoundingBox().getCenter();
                    Vec3 way = maw.subtract(chest);
                    // Motes that run from them toward the maw.
                    for (int i = 0; i < 4; i++) {
                        double along = ((tick % 12) / 12.0 + i) / 4;
                        Fx.dot(level, THEME.fading(0.9), chest.add(way.scale(along)));
                    }
                }
            }
        }

        @Override
        void strike(Attack attack) {
            ServerLevel level = attack.level();
            Mob mob = attack.mob;
            for (LivingEntity victim : caught(attack)) {
                double distance = safeDistance(mob, victim, attack.get("distance"));
                if (distance > 0) {
                    Foes.push(victim, mob.position(), -distance / REACH, LIFT);
                    Fx.crackle(
                            level,
                            THEME.dust(1.2),
                            Aim.point(mob, 0.3, 2.8, 0),
                            victim.getBoundingBox().getCenter(),
                            0.5,
                            0.35);
                }
            }
            Vec3 middle = mob.getBoundingBox().getCenter();
            Fx.burst(level, ParticleTypes.SQUID_INK, middle, 40, 0.3, 0.25);
            Fx.burst(level, ParticleTypes.SONIC_BOOM, middle.add(0, 1, 0), 1, 0, 0);
            Fx.sound(level, middle, SoundEvents.WARDEN_SONIC_BOOM, 1.5, 0.6);
            Fx.sound(level, middle, SoundEvents.ENDERMAN_SCREAM, 2, 0.5);
        }

        private static List<LivingEntity> caught(Attack attack) {
            Mob mob = attack.mob;
            double range = attack.get("range");
            return Foes.in(mob, mob.getBoundingBox().inflate(range, 4, range)).stream()
                    .filter(foe -> mob.distanceTo(foe) <= range && mob.hasLineOfSight(foe))
                    .toList();
        }

        /** How far it may be pulled without going over a drop. */
        private static double safeDistance(Mob mob, LivingEntity victim, double most) {
            Vec3 way = mob.position().subtract(victim.position()).multiply(1, 0, 1);
            double wanted = Math.min(most, way.length() - NEAREST);
            Vec3 step = way.normalize();
            for (double at = 1; at < wanted + 1; at++) {
                Vec3 point = victim.position().add(step.scale(Math.min(at, wanted)));
                HitResult ground =
                        mob.level()
                                .clip(
                                        Aim.clip(
                                                point.add(0, 1, 0),
                                                point.subtract(0, DEEPEST_DROP, 0),
                                                mob));
                if (ground.getType() == HitResult.Type.MISS) {
                    return at - 1;
                }
            }
            return wanted;
        }
    }

    /** A violet ray from the open head that drags across the ground after its target. */
    private static final class VoidGaze extends BeamMove {
        private VoidGaze() {
            super("void_gaze", 14);
        }

        @Override
        Vec3 origin(Mob mob) {
            return Aim.point(mob, 0.6, 2.75, 0);
        }

        @Override
        void begin(Attack attack) {
            Fx.sound(attack.level(), attack.mob.position(), SoundEvents.ENDERMAN_STARE, 2, 0.5);
            Fx.sound(
                    attack.level(), attack.mob.position(), SoundEvents.WARDEN_SONIC_CHARGE, 2, 0.8);
        }

        @Override
        void warn(Attack attack, int tick) {
            super.warn(attack, tick);
            Vec3 eye = origin(attack.mob);
            Fx.gather(attack.level(), ParticleTypes.REVERSE_PORTAL, eye, 1.4, 3);
            // The light in the split grows.
            Fx.burst(attack.level(), THEME.dust(1 + tick / 20.0), eye, 2, 0.08, 0);
        }

        @Override
        void showAim(Attack attack, Vec3 from, Vec3 to, int tick) {
            Fx.line(attack.level(), THEME.dust(0.6), from, to, 0.6);
            Fx.dot(attack.level(), ParticleTypes.WITCH, to);
        }

        @Override
        void show(Attack attack, Vec3 from, Vec3 to, int tick) {
            ServerLevel level = attack.level();
            attack.mob.setXRot((float) -Math.toDegrees(Math.asin(attack.aim.y)));
            Fx.line(level, THEME.dust(1.8), from, to, 0.6);
            if (tick % 2 == 0) {
                Fx.helix(level, THEME.shade(1.4), from, to, 0.45, 1, 2, tick * 0.5);
                Fx.crackle(level, THEME.fading(0.8), from, to, 0.9, 0.35);
            }
            Fx.burst(level, ParticleTypes.REVERSE_PORTAL, to, 6, 0.25, 0.08);
            Fx.burst(level, ParticleTypes.SQUID_INK, to, 2, 0.15, 0.03);
            Fx.burst(level, ParticleTypes.DRAGON_BREATH, from, 2, 0.1, 0.02);
            if (tick == 0) {
                Fx.sound(level, from, SoundEvents.WARDEN_SONIC_BOOM, 1.5, 1.3);
            }
            if (tick % 8 == 0) {
                Fx.sound(level, from, SoundEvents.PORTAL_AMBIENT, 1.5, 1.8);
                Fx.sound(level, to, SoundEvents.ENDER_EYE_DEATH, 1, 0.5);
            }
        }

        @Override
        void burned(Attack attack, LivingEntity victim) {
            Effects.give(
                    victim, MobEffects.DARKNESS, attack.ticks("darkness_seconds"), 1, attack.mob);
        }
    }

    /** Small tears open behind its shoulders and orbs drift out of them after the target. */
    private static final class RiftOrbs extends Move {
        private static final int RECOVERY = 40;

        private RiftOrbs() {
            super("rift_orbs", RECOVERY);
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
            // Left and right in turn, each a little higher.
            double right = index % 2 == 0 ? 1.1 : -1.1;
            return Aim.point(mob, -0.5, 2.7 + (index / 2) * 0.45, right);
        }

        @Override
        int recovery(Attack attack) {
            return Math.max(RECOVERY, (count(attack) - 1) * interval(attack) + 8);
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
                    at.add(0, -0.45 * open, 0),
                    at.add(0, 0.45 * open, 0),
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
            Vec3 from = tear(mob, index);
            Vec3 way = attack.reachable() ? Aim.at(from, attack.target) : attack.aim;
            way = Aim.fan(way, index % 2 == 0 ? 30 : -30);
            Orb orb =
                    new Orb(
                            mob,
                            from,
                            way.scale(attack.get("speed")),
                            attack.get("damage"),
                            attack.ticks("levitation_seconds"));
            orb.seek(
                    attack.reachable() ? attack.target : null,
                    attack.get("turn_degrees"),
                    attack.ticks("seconds"));
            orb.launch();
            Fx.burst(attack.level(), THEME.fading(1.8), from, 12, 0.25, 0);
            Fx.sound(attack.level(), from, SoundEvents.ILLUSIONER_CAST_SPELL, 1.5, 0.5);
        }
    }

    private static final class Orb extends Bolt {
        private final double damage;
        private final int levitation;

        private Orb(Mob caster, Vec3 from, Vec3 velocity, double damage, int levitation) {
            super(caster, from, velocity);
            this.damage = damage;
            this.levitation = levitation;
        }

        private void seek(LivingEntity target, double degrees, int ticks) {
            homing = target;
            turn = degrees;
            life = ticks;
            radius = 0.35;
        }

        @Override
        protected void trail(Vec3 from, Vec3 to) {
            Fx.dot(level, THEME.dust(2.6), to);
            Fx.burst(level, THEME.shade(1.8), to, 4, 0.18, 0);
            Fx.burst(level, ParticleTypes.REVERSE_PORTAL, from, 3, 0.1, 0.01);
            Fx.dot(level, THEME.fading(1), from);
            if (age % 20 == 1) {
                Fx.sound(level, to, SoundEvents.PORTAL_AMBIENT, 0.6, 2);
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
            Fx.burst(level, THEME.fading(2), position, 15, 0.3, 0);
            Fx.burst(level, ParticleTypes.SQUID_INK, position, 6, 0.1, 0.08);
            Fx.sound(level, position, SoundEvents.ENDER_EYE_DEATH, 1, 0.6);
        }
    }

    /** Tears in the ground under and around the target, that fall in one after another. */
    private static final class UmbralRifts extends Move {
        private static final int LOCK_TICKS = 12;
        private static final int RIFTS = 4;
        private static final double HEIGHT = 3;
        private static final int TAIL = 15;

        private UmbralRifts() {
            super("umbral_rifts", TAIL);
        }

        @Override
        boolean suits(Mob mob, LivingEntity target, Values values) {
            return mob.distanceTo(target) <= values.get("umbral_rifts_range");
        }

        private static int interval(Attack attack) {
            return Math.max(1, attack.ticks("interval_seconds"));
        }

        @Override
        int recovery(Attack attack) {
            return (RIFTS - 1) * interval(attack) + TAIL;
        }

        @Override
        void begin(Attack attack) {
            Fx.sound(attack.level(), attack.spot, SoundEvents.WARDEN_HEARTBEAT, 3, 0.6);
            Fx.sound(attack.level(), attack.spot, SoundEvents.SCULK_SHRIEKER_SHRIEK, 1, 0.5);
        }

        @Override
        void warn(Attack attack, int tick) {
            int lock = Math.max(1, attack.windUp - LOCK_TICKS);
            if (tick <= lock) {
                if (attack.reachable()) {
                    attack.spot = attack.target.position();
                }
                mark(attack);
            }
            if (tick % 3 == 1) {
                for (Vec3 rift : attack.spots) {
                    show(attack, rift, tick, tick > lock);
                }
            }
            if (tick == lock) {
                Fx.sound(attack.level(), attack.spot, SoundEvents.WARDEN_HEARTBEAT, 3, 0.9);
            }
            Vec3 hands = Aim.point(attack.mob, 0.5, 2, 0);
            Fx.gather(attack.level(), ParticleTypes.REVERSE_PORTAL, hands, 1.3, 2);
        }

        /** One under the target first, then three around it, with room to stand between. */
        private static void mark(Attack attack) {
            attack.spots.clear();
            attack.spots.add(Aim.ground(attack.mob, attack.spot));
            double turned = attack.start * 0.7;
            for (int i = 1; i < RIFTS; i++) {
                Vec3 at =
                        Fx.around(
                                attack.spot,
                                attack.get("spread"),
                                turned + Math.PI * 2 * i / (RIFTS - 1));
                attack.spots.add(Aim.ground(attack.mob, at));
            }
        }

        private static void show(Attack attack, Vec3 rift, int tick, boolean locked) {
            ServerLevel level = attack.level();
            double radius = attack.get("radius");
            Vec3 floor = rift.add(0, 0.12, 0);
            Fx.ring(level, THEME.dust(1.2), floor, radius, 16, tick * 0.05);
            // A jagged crack across it.
            Vec3 across = Fx.around(Vec3.ZERO, radius * 0.8, rift.x + rift.z);
            Fx.crackle(
                    level, THEME.shade(1.3), floor.subtract(across), floor.add(across), 0.4, 0.25);
            if (locked) {
                Fx.burst(level, ParticleTypes.REVERSE_PORTAL, floor, 10, radius * 0.45, 0.02);
                Fx.burst(level, ParticleTypes.SMOKE, floor, 4, radius * 0.4, 0);
            }
        }

        @Override
        void strike(Attack attack) {
            collapse(attack, 0);
        }

        @Override
        void follow(Attack attack, int tick) {
            int interval = interval(attack);
            if (tick % interval == 0 && tick / interval < RIFTS) {
                collapse(attack, tick / interval);
            }
            if (tick % 3 == 0) {
                for (int i = tick / interval + 1; i < attack.spots.size(); i++) {
                    show(attack, attack.spots.get(i), tick, true);
                }
            }
        }

        private static void collapse(Attack attack, int index) {
            if (index >= attack.spots.size()) {
                return;
            }
            ServerLevel level = attack.level();
            Mob mob = attack.mob;
            Vec3 rift = attack.spots.get(index);
            double radius = attack.get("radius");
            // Each is hurt once a cast, so being caught isn't worse than one bad step.
            for (LivingEntity victim : Foes.within(mob, rift, radius, HEIGHT)) {
                if (!attack.hurt.contains(victim)
                        && Foes.hurt(mob, victim, attack.get("damage"), true)) {
                    attack.hurt.add(victim);
                }
            }
            Fx.column(level, ParticleTypes.SQUID_INK, rift, HEIGHT, radius, 30, 0.08);
            Fx.column(level, ParticleTypes.REVERSE_PORTAL, rift, HEIGHT, radius, 40, 0.15);
            Fx.column(level, THEME.fading(2.2), rift, HEIGHT, radius, 30, 0);
            Fx.ring(level, THEME.dust(2), rift.add(0, 0.2, 0), radius, 20, 0);
            Fx.debris(level, rift, 25, radius * 0.5);
            Fx.sound(level, rift, SoundEvents.ENDERMAN_TELEPORT, 1.5, 0.5);
            Fx.sound(level, rift, SoundEvents.GENERIC_EXPLODE.value(), 0.8, 0.5);
        }
    }

    /** Its head splits wide and it screams the void open around it. */
    private static final class Scream extends Enrage {
        private Scream() {
            super(THEME, SoundEvents.ENDERMAN_SCREAM, 0.5, 16);
        }

        @Override
        void warn(Attack attack, int tick) {
            super.warn(attack, tick);
            Vec3 head = Aim.point(attack.mob, 0.3, 2.9, 0);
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
            Vec3 head = Aim.point(attack.mob, 0.3, 2.9, 0);
            Fx.burst(level, ParticleTypes.SONIC_BOOM, head, 1, 0, 0);
            Fx.burst(level, ParticleTypes.SQUID_INK, head, 50, 0.2, 0.3);
            Fx.column(level, ParticleTypes.REVERSE_PORTAL, foot, 6, 1.5, 80, 0.2);
            Fx.sound(level, head, SoundEvents.ENDERMAN_STARE, 3, 0.5);
            Fx.sound(level, head, SoundEvents.ENDER_DRAGON_GROWL, 1, 0.6);
        }
    }
}
