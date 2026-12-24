package io.github.virtuouz.slop.mobaffixes.behavior;

import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.mob.MobLooks;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.util.List;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * The spider's lesser abilities (#17), smaller and quieter forms of what {@link SilkTyrantMoves}
 * does. See {@link Ability} for how to add one.
 */
final class SpiderAbilities {
    private static final Fx.Theme SILK = Fx.SILK;

    private SpiderAbilities() {}

    static List<Ability> list() {
        return List.of(
                Ability.active(Tier.IRON, "spider", new SilkStrand(), 1, 10)
                        .value("damage", 2)
                        .value("min_range", 3)
                        .value("range", 12)
                        .value("speed", 1.1)
                        .value("slow_seconds", 3)
                        .value("slow_level", 2)
                        .value("bite_multiplier", 1.25)
                        .testedAt(8)
                        .with(new Prey())
                        .build(),
                Ability.active(Tier.IRON, "spider", new SnareLeap(), 1.5, 12)
                        .value("damage", 1)
                        .value("min_range", 2)
                        .value("range", 8)
                        .value("radius", 1.5)
                        .value("web_seconds", 3)
                        .testedAt(6)
                        .build(),
                Ability.active(Tier.DIAMOND, "spider", new CeilingDrop(), 1.5, 16)
                        .value("damage", 1.5)
                        .value("range", 12)
                        .value("radius", 1.5)
                        .value("hidden_seconds", 1)
                        .value("drop_seconds", 1.5)
                        .value("lock_seconds", 0.7)
                        .testedAt(5)
                        .build(),
                Ability.passive(Tier.DIAMOND, "spider", BroodWrap.ID, new BroodWrap())
                        .value("health", 0.4)
                        .value("wrap_seconds", 3)
                        .value("heal", 0.05)
                        .value("break_damage", 4)
                        // It would be torn out of its wrap.
                        .clashes("blinking")
                        .build());
    }

    private static ParticleOptions cobweb() {
        // Not a constant: blocks can't be used while the ability lists load.
        return new BlockParticleOption(ParticleTypes.BLOCK, Blocks.COBWEB.defaultBlockState());
    }

    /** The boss's web drawn on the ground, finer. */
    private static void mark(ServerLevel level, Vec3 spot, double radius) {
        Vec3 mark = spot.add(0, 0.15, 0);
        Fx.ring(level, SILK.dust(1.2), mark, radius, 20, 0);
        Fx.ring(level, SILK.shade(1), mark, radius * 0.55, 10, 0);
        for (int i = 0; i < 8; i++) {
            Vec3 end = Fx.around(mark, radius, Math.PI * i / 4);
            Fx.line(level, SILK.dust(0.7), mark, end, radius / 4);
        }
    }

    /** Comes down on whoever is on the spot, with its own melee damage. */
    private static void land(Attack attack, Vec3 spot) {
        Mob mob = attack.mob;
        ServerLevel level = attack.level();
        double radius = attack.get("radius");
        Fx.sound(level, spot, SoundEvents.RAVAGER_STEP, 0.8, 0.9);
        Fx.sound(level, spot, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 0.8, 0.7);
        Fx.debris(level, spot, 20, radius * 0.4);
        Fx.ring(level, SILK.fading(1.2), spot.add(0, 0.2, 0), radius, 18, 0);
        Fx.burst(level, cobweb(), spot.add(0, 0.3, 0), 12, radius * 0.4, 0.1);
        for (LivingEntity victim : Foes.within(mob, spot, radius, 2)) {
            if (mob.hasLineOfSight(victim)) {
                AreaAttacks.melee(mob, victim, attack.get("damage"));
            }
        }
    }

    /**
     * One thin strand of silk that drags at whoever it hits. A shield, a step aside or a wall stops
     * it.
     */
    private static final class SilkStrand extends Move {
        private static final int LOCK_TICKS = 6;

        private SilkStrand() {
            super("silk_strand", 14);
        }

        @Override
        boolean suits(Mob mob, LivingEntity target, Values values) {
            double distance = AreaAttacks.gap(mob, target);
            return distance >= values.get("silk_strand_min_range")
                    && distance <= values.get("silk_strand_range");
        }

        private static Vec3 mouth(Mob mob) {
            return Aim.point(mob, mob.getBbWidth() * 0.4, mob.getBbHeight() * 0.5, 0);
        }

        @Override
        void begin(Attack attack) {
            attack.mob.playSound(SoundEvents.LLAMA_ANGRY, 0.8F, 0.8F);
        }

        @Override
        void warn(Attack attack, int tick) {
            Mob mob = attack.mob;
            ServerLevel level = attack.level();
            Vec3 from = mouth(mob);
            if (tick <= attack.windUp - LOCK_TICKS && attack.reachable()) {
                attack.aim = Aim.at(from, attack.target);
            }
            Fx.gather(level, ParticleTypes.WHITE_ASH, from, 0.8, 2);
            Fx.burst(level, SILK.dust(0.8 + tick * 0.04), from, 2, 0.08, 0);
            if (tick % 4 == 0) {
                Vec3 end = from.add(attack.aim.scale(attack.get("range")));
                Fx.line(level, SILK.dust(0.8), from, Aim.stop(mob, from, end), 0.6);
                Fx.sound(level, from, SoundEvents.SLIME_SQUISH_SMALL, 0.8, 0.8 + tick * 0.04);
            }
        }

        @Override
        boolean facesTarget(Attack attack, int tick) {
            return tick <= attack.windUp - LOCK_TICKS;
        }

        @Override
        void strike(Attack attack) {
            Mob mob = attack.mob;
            mob.playSound(SoundEvents.LLAMA_SPIT, 1, 0.8F);
            Vec3 velocity = attack.aim.scale(attack.get("speed"));
            new Strand(attack, mouth(mob), velocity).launch();
        }
    }

    private static final class Strand extends Bolt {
        private final Vec3 start;
        private final double damage;
        private final int slowTicks;
        private final int slowLevel;

        private Strand(Attack attack, Vec3 from, Vec3 velocity) {
            super(attack.mob, from, velocity);
            start = from;
            damage = attack.get("damage");
            slowTicks = attack.ticks("slow_seconds");
            slowLevel = attack.whole("slow_level");
            radius = 0.25;
            life = (int) Math.ceil(attack.get("range") * 1.3 / velocity.length());
        }

        @Override
        protected void trail(Vec3 from, Vec3 to) {
            // It stays tied to where it left its fangs.
            Fx.line(level, SILK.dust(1), start, to, 0.35);
            Fx.burst(level, ParticleTypes.ITEM_COBWEB, to, 2, 0.05, 0.01);
        }

        @Override
        protected void hit(LivingEntity victim) {
            splat();
            if (Foes.hurt(caster, victim, damage, true)) {
                Effects.give(victim, MobEffects.MOVEMENT_SLOWDOWN, slowTicks, slowLevel, caster);
                Cooldowns.start(victim, Prey.SNARED, slowTicks);
            }
        }

        @Override
        protected void land() {
            splat();
        }

        private void splat() {
            Fx.burst(level, cobweb(), position, 10, 0.15, 0.1);
            Fx.sound(level, position, SoundEvents.SLIME_ATTACK, 0.8, 0.9);
        }
    }

    /** The boss's prey rule, for its bites only: whoever its strand slows or a web holds. */
    private static final class Prey implements Behavior {
        static final String SNARED = "silk_strand.snared";
        private static final int SHOW_TICKS = 4;

        /** Milk ends the slowness, and with it this. */
        private static boolean isCaught(LivingEntity foe) {
            if (!Cooldowns.ready(foe, SNARED) && foe.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)) {
                return true;
            }
            return BlockPos.betweenClosedStream(foe.getBoundingBox().deflate(1.0E-4))
                    .anyMatch(pos -> foe.level().getBlockState(pos).is(Blocks.COBWEB));
        }

        @Override
        public double outgoingDamageMultiplier(
                Mob mob, LivingEntity victim, DamageSource source, Values values) {
            return source.is(DamageTypes.MOB_ATTACK)
                            && source.getDirectEntity() == mob
                            && isCaught(victim)
                    ? values.get("silk_strand_bite_multiplier")
                    : 1;
        }

        /** Pale threads tie the one it hunts to the ground while it is caught. */
        @Override
        public void tick(Mob mob, Values values) {
            LivingEntity foe = mob.getTarget();
            if (mob.tickCount % SHOW_TICKS != 0
                    || foe == null
                    || foe.level() != mob.level()
                    || !Effects.canAffect(foe)
                    || !isCaught(foe)) {
                return;
            }
            ServerLevel level = (ServerLevel) mob.level();
            Vec3 foot = foe.position().add(0, 0.05, 0);
            Vec3 middle = foot.add(0, foe.getBbHeight() * 0.5, 0);
            for (int i = 0; i < 3; i++) {
                double angle = Math.PI * 2 * i / 3;
                Fx.line(level, SILK.dust(0.7), middle, Fx.around(foot, 0.8, angle), 0.3);
            }
            if (Cooldowns.use(foe, "silk_strand.cue", 60)) {
                Fx.sound(level, foot, SoundEvents.TRIPWIRE_CLICK_ON, 1, 0.7);
            }
        }
    }

    /** Marks a spot, throws one web on it and leaps after it. */
    private static final class SnareLeap extends Move {
        private static final int LOCK_TICKS = 10;
        private static final int FLIGHT_TICKS = 12;
        // As the boss leaps: blocks covered per block a tick of speed at this height.
        private static final double HEIGHT = 0.42;
        private static final double REACH = 5.0;

        private SnareLeap() {
            super("snare_leap", 20);
        }

        @Override
        boolean suits(Mob mob, LivingEntity target, Values values) {
            double distance = AreaAttacks.gap(mob, target);
            return mob.onGround()
                    && distance >= values.get("snare_leap_min_range")
                    && distance <= values.get("snare_leap_range");
        }

        @Override
        void begin(Attack attack) {
            attack.spot = Aim.ground(attack.mob, attack.spot);
            attack.mob.playSound(SoundEvents.SPIDER_AMBIENT, 1, 0.9F);
        }

        @Override
        void warn(Attack attack, int tick) {
            Mob mob = attack.mob;
            ServerLevel level = attack.level();
            if (tick <= attack.windUp - LOCK_TICKS && attack.reachable()) {
                attack.spot = Aim.ground(mob, attack.target.position());
            }
            if (tick % 3 == 1) {
                mark(level, attack.spot, attack.get("radius"));
            }
            if (tick % 6 == 1) {
                Vec3 back = mob.position().add(0, mob.getBbHeight(), 0);
                Fx.line(level, SILK.dust(0.4), back, attack.spot.add(0, 0.15, 0), 0.7);
                Fx.sound(level, attack.spot, SoundEvents.TRIPWIRE_CLICK_ON, 0.8, 0.7 + tick * 0.03);
            }
        }

        @Override
        boolean facesTarget(Attack attack, int tick) {
            return tick <= attack.windUp - LOCK_TICKS;
        }

        @Override
        void strike(Attack attack) {
            Mob mob = attack.mob;
            // Whom it was for has died or left: no web and no leap.
            if (!attack.present()) {
                return;
            }
            ServerLevel level = attack.level();
            BlockPos at = BlockPos.containing(attack.spot.add(0, 0.1, 0));
            TemporaryWebs.place(level, at, attack.ticks("web_seconds"));
            Fx.burst(level, cobweb(), attack.spot.add(0, 0.5, 0), 12, 0.4, 0.05);
            Fx.sound(level, attack.spot, SoundEvents.COBWEB_PLACE, 1, 0.8);
            mob.playSound(SoundEvents.SPIDER_HURT, 0.8F, 0.9F);
            attack.spots.add(mob.position());
            // Over a drop it only throws the web.
            if (!SilkTyrantMoves.overGround(mob, attack.spot)) {
                return;
            }
            Vec3 way = attack.spot.subtract(mob.position()).multiply(1, 0, 1);
            mob.setDeltaMovement(way.scale(1 / REACH).add(0, HEIGHT, 0));
            mob.hasImpulse = true;
        }

        @Override
        void follow(Attack attack, int tick) {
            Mob mob = attack.mob;
            if (attack.spots.isEmpty() || tick > FLIGHT_TICKS) {
                return;
            }
            mob.resetFallDistance();
            if (tick < FLIGHT_TICKS) {
                // A dragline back to where it jumped from.
                if (tick % 2 == 0) {
                    Vec3 middle = mob.getBoundingBox().getCenter();
                    Fx.line(attack.level(), SILK.dust(0.5), attack.spots.getFirst(), middle, 0.5);
                }
                return;
            }
            // It digs in where it lands, and doesn't slide on past the mark.
            mob.setDeltaMovement(0, mob.getDeltaMovement().y, 0);
            land(attack, mob.position());
        }
    }

    /**
     * Runs up a thread and is gone, then drops on a mark that follows its target until it holds
     * still.
     */
    private static final class CeilingDrop extends Move {
        private static final double CLIMB = 6;
        private static final double CLIMB_SPEED = 0.25;
        // It shows again this long before it lands.
        private static final int FALL_TICKS = 8;
        private static final int RECOVERY = 12;

        private CeilingDrop() {
            super("ceiling_drop", RECOVERY);
        }

        private static int hidden(Attack attack) {
            return Math.max(1, attack.ticks("hidden_seconds"));
        }

        private static int landing(Attack attack) {
            return hidden(attack) + Math.max(FALL_TICKS + 1, attack.ticks("drop_seconds"));
        }

        @Override
        int recovery(Attack attack) {
            return landing(attack) + RECOVERY;
        }

        @Override
        boolean suits(Mob mob, LivingEntity target, Values values) {
            return mob.onGround()
                    && !mob.isPassenger()
                    && AreaAttacks.gap(mob, target) <= values.get("ceiling_drop_range");
        }

        /** How far it can go up from there before its body meets a block. */
        private static double headroom(Mob mob, Vec3 at) {
            double up = 0;
            while (up < CLIMB && fits(mob, at.add(0, up + 0.5, 0))) {
                up += 0.5;
            }
            return up;
        }

        private static boolean fits(Mob mob, Vec3 at) {
            return mob.level()
                    .noCollision(
                            mob,
                            mob.getBoundingBox().move(at.subtract(mob.position())).deflate(0.01));
        }

        /** Holds it in the air, or on the ground. */
        private static void place(Mob mob, Vec3 at) {
            mob.setPos(at);
            mob.setDeltaMovement(Vec3.ZERO);
            mob.hasImpulse = true;
            mob.resetFallDistance();
        }

        @Override
        void begin(Attack attack) {
            // Where it went up, and how high.
            Vec3 start = attack.mob.position();
            attack.spots.add(start);
            attack.spots.add(new Vec3(0, headroom(attack.mob, start), 0));
            attack.mob.playSound(SoundEvents.SPIDER_AMBIENT, 1, 1.5F);
        }

        @Override
        boolean facesTarget(Attack attack, int tick) {
            return false;
        }

        @Override
        void warn(Attack attack, int tick) {
            Mob mob = attack.mob;
            ServerLevel level = attack.level();
            Vec3 start = attack.spots.getFirst();
            place(mob, start.add(0, Math.min(attack.spots.get(1).y, tick * CLIMB_SPEED), 0));
            if (tick % 2 == 0) {
                thread(level, mob.position().add(0, mob.getBbHeight(), 0), start.y + CLIMB + 2);
            }
            if (tick % 5 == 1) {
                Fx.sound(level, mob.position(), SoundEvents.SPIDER_STEP, 1, 0.8 + tick * 0.03);
                Fx.sound(level, mob.position(), SoundEvents.LADDER_STEP, 1, 0.6);
            }
        }

        private static void thread(ServerLevel level, Vec3 from, double top) {
            Vec3 to = new Vec3(from.x, Math.max(from.y, top), from.z);
            Fx.line(level, SILK.dust(0.6), from, to, 0.4);
        }

        @Override
        void strike(Attack attack) {
            Mob mob = attack.mob;
            attack.spot = attack.spots.getFirst();
            mob.setInvisible(true);
            mob.playSound(SoundEvents.FISHING_BOBBER_RETRIEVE, 1, 0.7F);
            Vec3 middle = mob.getBoundingBox().getCenter();
            Fx.burst(attack.level(), ParticleTypes.POOF, middle, 10, 0.5, 0.02);
            Fx.burst(attack.level(), cobweb(), middle, 12, 0.5, 0.1);
        }

        @Override
        void follow(Attack attack, int tick) {
            Mob mob = attack.mob;
            ServerLevel level = attack.level();
            int hidden = hidden(attack);
            int land = landing(attack);
            int lock = land - Math.max(FALL_TICKS, attack.ticks("lock_seconds"));
            if (tick > land) {
                return;
            }
            Vec3 start = attack.spots.getFirst();
            double up = attack.spots.get(1).y;
            // Above the mark once that holds still, and before it where it went up.
            Vec3 under = tick < lock ? start : attack.spot;

            if (tick >= hidden && tick <= lock) {
                if (!attack.present()) {
                    // Nobody to drop on: it comes back down where it was.
                    attack.spot = start;
                } else if (attack.reachable()) {
                    Vec3 ground = Aim.ground(mob, attack.target.position());
                    if (SilkTyrantMoves.overGround(mob, ground) && fits(mob, ground)) {
                        attack.spot = ground;
                    }
                }
            }
            if (tick == hidden) {
                Fx.sound(level, attack.spot, SoundEvents.SPIDER_AMBIENT, 1, 0.7);
            }
            if (tick == lock) {
                attack.spots.set(1, new Vec3(0, headroom(mob, attack.spot), 0));
                up = attack.spots.get(1).y;
                under = attack.spot;
                Fx.sound(level, attack.spot, SoundEvents.TRIPWIRE_CLICK_OFF, 1.5, 0.6);
                Fx.sound(level, attack.spot, SoundEvents.SPIDER_HURT, 0.8, 0.7);
            }
            double height = up;
            if (tick > land - FALL_TICKS) {
                double fallen = (double) (tick - (land - FALL_TICKS)) / FALL_TICKS;
                height = up * (1 - fallen * fallen);
            }
            place(mob, under.add(0, height, 0));
            // Its effects changing would show it again.
            mob.setInvisible(tick < land - FALL_TICKS || mob.hasEffect(MobEffects.INVISIBILITY));

            if (tick >= hidden && tick % 2 == 0 && tick < land) {
                mark(level, attack.spot, attack.get("radius"));
                // The thread it comes down on. It turns solid once the mark holds still.
                Fx.line(
                        level,
                        SILK.dust(0.6),
                        attack.spot.add(0, 0.5, 0),
                        attack.spot.add(0, CLIMB + 2, 0),
                        tick < lock ? 1.1 : 0.4);
            } else if (tick < hidden && tick % 6 == 0) {
                Fx.sound(level, start.add(0, up, 0), SoundEvents.SPIDER_STEP, 1, 0.5);
            }
            if (tick == land) {
                land(attack, attack.spot);
            }
        }

        @Override
        void end(Attack attack) {
            attack.mob.setInvisible(attack.mob.hasEffect(MobEffects.INVISIBILITY));
            attack.mob.resetFallDistance();
        }
    }

    /**
     * Once, when it is badly hurt, it wraps itself and heals. A hard enough hit tears it open. The
     * mark is {@link #isWrapped}.
     */
    static final class BroodWrap implements Behavior {
        static final String ID = "brood_wrap";
        static final String USED = "brood_wrap_used";

        /** In a class of its own, so that it is made after the ability lists have loaded. */
        private static final class State {
            /** The game time at which the wrap bursts. Not saved: a restart ends it. */
            private static final AttachmentType<Long> UNTIL =
                    AttachmentRegistry.create(SlopMobAffixes.id("brood_wrap"));
        }

        static boolean isWrapped(Mob mob) {
            return mob.isAlive() && mob.hasAttached(State.UNTIL);
        }

        /** Its look shows the wrap while it heals, and the rags of it from then on. */
        private static void show(Mob mob, boolean wrapped) {
            MobLooks.mark(mob, ID, wrapped);
            MobLooks.mark(mob, "wrap_torn", !wrapped);
        }

        private static void unwrap(Mob mob) {
            mob.removeAttached(State.UNTIL);
            AbilityMoves.release(mob);
            show(mob, false);
        }

        @Override
        public void onDeath(Mob mob, DamageSource source, Values values) {
            // Its animation would go on over the death.
            MobLooks.mark(mob, ID, false);
        }

        @Override
        public void tick(Mob mob, Values values) {
            Long until = mob.getAttached(State.UNTIL);
            if (until != null) {
                wrapped(mob, values, until);
                return;
            }
            if (Tally.get(mob, USED) > 0) {
                // Marks aren't saved, so the rags are shown again after loading.
                MobLooks.mark(mob, "wrap_torn", true);
                return;
            }
            // It finishes what it is doing first, such as coming down from a drop.
            if (mob.getHealth() >= mob.getMaxHealth() * values.get("health")
                    || AbilityMoves.isBusy(mob)) {
                return;
            }
            Tally.add(mob, USED);
            int ticks = values.ticks("wrap_seconds");
            mob.setAttached(State.UNTIL, mob.level().getGameTime() + ticks);
            AbilityMoves.hold(mob, ticks);
            show(mob, true);
            ServerLevel level = (ServerLevel) mob.level();
            Fx.sound(level, mob.position(), SoundEvents.SPIDER_AMBIENT, 1, 0.5);
            Fx.sound(level, mob.position(), SoundEvents.COBWEB_PLACE, 1.5, 0.6);
        }

        private static void wrapped(Mob mob, Values values, long until) {
            ServerLevel level = (ServerLevel) mob.level();
            long left = until - level.getGameTime();
            long age = values.ticks("wrap_seconds") - left;
            // A shell of silk that winds round it.
            if (age % 2 == 0) {
                shell(level, mob, age * 0.12);
            }
            if (age > 0 && age % 20 == 0) {
                mob.heal((float) (mob.getMaxHealth() * values.get("heal")));
                Vec3 middle = mob.getBoundingBox().getCenter();
                Fx.burst(
                        level, ParticleTypes.HEART, middle.add(0, mob.getBbHeight(), 0), 2, 0.3, 0);
                Fx.sound(level, middle, SoundEvents.WARDEN_HEARTBEAT, 1.2, 1.4);
            }
            if (left <= 0) {
                unwrap(mob);
                Fx.sound(level, mob.position(), SoundEvents.COBWEB_BREAK, 1, 0.7);
                Fx.burst(level, cobweb(), mob.getBoundingBox().getCenter(), 20, 0.6, 0.1);
            }
        }

        private static void shell(ServerLevel level, Mob mob, double turn) {
            double radius = mob.getBbWidth() * 0.6;
            double height = mob.getBbHeight() * 1.2;
            for (int row = 0; row <= 4; row++) {
                double up = row / 4.0;
                // Narrow at the top and bottom, like a cocoon.
                double wide = radius * (0.45 + 0.55 * Math.sin(Math.PI * up));
                Vec3 at = mob.position().add(0, height * up, 0);
                Fx.ring(level, SILK.dust(1.2), at, wide, 10, turn + row * 0.3);
            }
        }

        @Override
        public void onHurt(Mob mob, DamageSource source, float damage, Values values) {
            if (!isWrapped(mob) || damage < values.get("break_damage")) {
                return;
            }
            unwrap(mob);
            ServerLevel level = (ServerLevel) mob.level();
            Vec3 middle = mob.getBoundingBox().getCenter();
            Fx.sound(level, middle, SoundEvents.COBWEB_BREAK, 2, 0.5);
            Fx.sound(level, middle, SoundEvents.SPIDER_HURT, 1.5, 0.5);
            Fx.burst(level, cobweb(), middle, 40, 0.6, 0.2);
            Fx.burst(level, ParticleTypes.POOF, middle, 12, 0.5, 0.05);
        }
    }
}
