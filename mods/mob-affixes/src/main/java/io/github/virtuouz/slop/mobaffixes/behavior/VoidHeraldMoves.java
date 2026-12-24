package io.github.virtuouz.slop.mobaffixes.behavior;

import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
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
                List.of(new Swipe(), new Veil(), new VoidPull(), new VoidGaze(), new RiftOrbs()));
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
    static final class Veil extends Move {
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
    static final class VoidGaze extends Move {
        private static final int HURT_TICKS = 10;
        private static final int TAIL = 14;

        private VoidGaze() {
            super("void_gaze", TAIL);
        }

        @Override
        boolean suits(Mob mob, LivingEntity target, Values values) {
            return mob.distanceTo(target) <= values.get("void_gaze_range");
        }

        @Override
        int recovery(Attack attack) {
            return attack.ticks("seconds") + TAIL;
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

        private static Vec3 head(Mob mob) {
            return Aim.point(mob, 0.6, 2.75, 0);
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
    static final class VoidPull extends Move {
        private static final int LOCK_TICKS = 10;
        private static final float[] TURNS = {0, 180, 90, -90};
        private static final int DEEPEST_DROP = 4;

        private VoidPull() {
            super("void_pull", 16);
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
                Fx.crackle(
                        level,
                        THEME.fading(0.8),
                        Aim.point(attack.mob, 0.8, 2.2, 0),
                        heart,
                        0.8,
                        0.3);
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
            Vec3 from = tear(mob, index);
            Vec3 way = attack.reachable() ? Aim.at(from, attack.target) : attack.aim;
            way = Aim.fan(way, index % 2 == 0 ? 30 : -30);
            Orb orb =
                    new Orb(
                            mob,
                            from,
                            way.scale(attack.get("speed")),
                            attack.get("damage"),
                            attack.ticks("levitation_seconds"),
                            1);
            orb.seek(
                    attack.reachable() ? attack.target : null,
                    attack.get("turn_degrees"),
                    attack.ticks("seconds"));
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
