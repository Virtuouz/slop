package io.github.virtuouz.slop.mobaffixes.behavior;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.CaveSpider;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** The Silk Tyrant: a bloated spider that snares, spits and carries its brood on its back. */
final class SilkTyrantMoves extends MoveSet {
    static final double SIZE = 1.2;

    private static final Fx.Theme SILK = Fx.SILK;
    private static final ParticleOptions COBWEB =
            new BlockParticleOption(ParticleTypes.BLOCK, Blocks.COBWEB.defaultBlockState());

    SilkTyrantMoves() {
        super(
                SIZE,
                new Shriek(),
                List.of(
                        new Slash(),
                        new WebPounce(),
                        new SilkSpit(),
                        new SilkLash(),
                        new VenomVolley(),
                        new Broodburst()));
    }

    /** Where its fangs are. */
    private static Vec3 mouth(Mob mob) {
        return Aim.point(mob, 1.0, 0.65, 0);
    }

    /** Where the cocoons sit. */
    private static Vec3 back(Mob mob) {
        return Aim.point(mob, -0.8, 1.35, 0);
    }

    private static void sound(Attack attack, SoundEvent sound, double volume, double pitch) {
        Fx.sound(attack.level(), attack.mob.position(), sound, volume, pitch);
    }

    /** The two forelegs, cutting whatever is in front. */
    private static final class Slash extends Move {
        private static final int LOCK_TICKS = 3;
        // The cosine of how far to the side the blades reach.
        private static final double ARC = 0.35;

        private Slash() {
            super("slash", 13);
        }

        @Override
        boolean isBasic() {
            return true;
        }

        @Override
        boolean suits(Mob mob, LivingEntity target, Values values) {
            return AreaAttacks.inReach(mob, target, values.get("slash_reach"));
        }

        @Override
        void begin(Attack attack) {
            sound(attack, SoundEvents.SPIDER_AMBIENT, 1.5, 0.5);
        }

        @Override
        void warn(Attack attack, int tick) {
            // The raised blades catch the light.
            for (int side = -1; side <= 1; side += 2) {
                Vec3 tip = Aim.point(attack.mob, 0.6, 1.3 + tick * 0.04, side * 0.8);
                Fx.dot(attack.level(), SILK.dust(0.8), tip);
            }
        }

        @Override
        boolean facesTarget(Attack attack, int tick) {
            return tick < attack.windUp - LOCK_TICKS;
        }

        @Override
        void strike(Attack attack) {
            Mob mob = attack.mob;
            ServerLevel level = attack.level();
            sound(attack, SoundEvents.PLAYER_ATTACK_SWEEP, 1.5, 0.6);
            sound(attack, SoundEvents.TRIDENT_HIT, 1, 1.6);
            Vec3 front = Vec3.directionFromRotation(0, mob.getYRot());
            double far = mob.getBbWidth() / 2 + attack.get("reach");
            for (int i = -7; i <= 7; i++) {
                Vec3 way = Aim.fan(front, i * 9);
                Vec3 at = mob.position().add(way.scale(far));
                // Two cuts that cross.
                Fx.dot(level, SILK.dust(1.3), at.add(0, 0.7 + i * 0.08, 0));
                Fx.dot(level, SILK.dust(1.3), at.add(0, 0.7 - i * 0.08, 0));
            }
            Fx.burst(
                    level,
                    ParticleTypes.SWEEP_ATTACK,
                    mob.position().add(front.scale(far * 0.8)).add(0, 0.7, 0),
                    3,
                    0.6,
                    0);

            for (LivingEntity foe : Foes.in(mob, mob.getBoundingBox().inflate(far + 1))) {
                Vec3 to = foe.position().subtract(mob.position()).multiply(1, 0, 1).normalize();
                if (AreaAttacks.inReach(mob, foe, attack.get("reach"))
                        && to.dot(front) >= ARC
                        && mob.hasLineOfSight(foe)
                        && AreaAttacks.melee(mob, foe, attack.get("damage"))) {
                    Vec3 middle = foe.getBoundingBox().getCenter();
                    Fx.burst(level, ParticleTypes.DAMAGE_INDICATOR, middle, 6, 0.2, 0.1);
                }
            }
        }
    }

    /** Marks a spot with a web, snares it and leaps onto it. */
    private static final class WebPounce extends Move {
        private static final int LOCK_TICKS = 10;
        // The animation lands this long after the leap.
        private static final int FLIGHT_TICKS = 12;
        private static final double HEIGHT = 0.42;
        // Blocks covered per block a tick of speed, measured for a leap this high. The ground
        // slows its first tick.
        private static final double REACH = 5.0;
        private static final double MAX_SPEED = 2.4;

        private WebPounce() {
            super("web_pounce", 20);
        }

        @Override
        boolean suits(Mob mob, LivingEntity target, Values values) {
            double distance = mob.distanceTo(target);
            return mob.onGround()
                    && distance >= values.get("web_pounce_min_range")
                    && distance <= values.get("web_pounce_max_range");
        }

        @Override
        void begin(Attack attack) {
            if (isEnraged(attack.mob)) {
                Cooldowns.start(attack.mob, key(this), attack.ticks("enraged_cooldown_seconds"));
            }
            attack.spot = Aim.ground(attack.mob, attack.spot);
            sound(attack, SoundEvents.SPIDER_AMBIENT, 2, 0.6);
        }

        @Override
        void warn(Attack attack, int tick) {
            if (tick <= attack.windUp - LOCK_TICKS && attack.reachable()) {
                attack.spot = Aim.ground(attack.mob, attack.target.position());
            }
            ServerLevel level = attack.level();
            Vec3 mark = attack.spot.add(0, 0.15, 0);
            double radius = attack.get("radius");
            if (tick % 3 == 1) {
                Fx.ring(level, SILK.dust(1.2), mark, radius, 24, 0);
                Fx.ring(level, SILK.shade(1), mark, radius * 0.55, 12, 0);
                for (int i = 0; i < 8; i++) {
                    Vec3 end = Fx.around(mark, radius, Math.PI * i / 4);
                    Fx.line(level, SILK.dust(0.7), mark, end, radius / 4);
                }
            }
            if (tick % 6 == 1) {
                Fx.line(level, SILK.dust(0.5), back(attack.mob), mark, 0.6);
                sound(attack, SoundEvents.TRIPWIRE_CLICK_ON, 1.5, 0.5 + tick * 0.02);
            }
            Fx.gather(level, ParticleTypes.WHITE_ASH, back(attack.mob), 1.5, 2);
        }

        @Override
        boolean facesTarget(Attack attack, int tick) {
            return tick <= attack.windUp - LOCK_TICKS;
        }

        @Override
        void strike(Attack attack) {
            Mob mob = attack.mob;
            web(attack);
            attack.spots.add(mob.position());
            sound(attack, SoundEvents.SPIDER_HURT, 1.5, 0.6);
            sound(attack, SoundEvents.FISHING_BOBBER_THROW, 2, 0.5);
            Fx.debris(attack.level(), mob.position(), 20, 0.8);
            // Over a drop it only throws the web.
            if (!overGround(mob, attack.spot)) {
                return;
            }
            Vec3 way = attack.spot.subtract(mob.position()).multiply(1, 0, 1);
            double speed = Math.min(way.length() / REACH, MAX_SPEED);
            mob.setDeltaMovement(way.normalize().scale(speed).add(0, HEIGHT, 0));
            mob.hasImpulse = true;
        }

        private static boolean overGround(Mob mob, Vec3 spot) {
            return mob.level()
                            .clip(Aim.clip(spot.add(0, 0.5, 0), spot.subtract(0, 3, 0), mob))
                            .getType()
                    != HitResult.Type.MISS;
        }

        /** Fills air at, under and then around the spot until enough webs are placed. */
        private static void web(Attack attack) {
            BlockPos feet = BlockPos.containing(attack.spot.add(0, 0.1, 0));
            List<BlockPos> spots = new ArrayList<>(List.of(feet, feet.below()));
            for (BlockPos around : List.of(feet, feet.above())) {
                spots.add(around.north());
                spots.add(around.south());
                spots.add(around.east());
                spots.add(around.west());
                spots.add(around.north().east());
                spots.add(around.south().west());
                spots.add(around.north().west());
                spots.add(around.south().east());
            }
            int left = attack.whole("webs");
            for (BlockPos pos : spots) {
                if (left > 0
                        && TemporaryWebs.place(attack.level(), pos, attack.ticks("web_seconds"))) {
                    left--;
                }
            }
            Fx.burst(attack.level(), COBWEB, attack.spot.add(0, 0.5, 0), 30, 0.9, 0.05);
        }

        @Override
        void follow(Attack attack, int tick) {
            Mob mob = attack.mob;
            ServerLevel level = attack.level();
            if (tick > FLIGHT_TICKS) {
                return;
            }
            mob.resetFallDistance();
            Vec3 middle = mob.getBoundingBox().getCenter();
            if (tick < FLIGHT_TICKS) {
                // A dragline back to where it jumped from.
                if (tick % 2 == 0) {
                    Fx.line(level, SILK.dust(0.7), attack.spots.getFirst(), middle, 0.4);
                }
                Fx.burst(level, SILK.fading(1.5), middle, 4, 0.5, 0);
                return;
            }
            land(attack);
        }

        private static void land(Attack attack) {
            Mob mob = attack.mob;
            ServerLevel level = attack.level();
            Vec3 foot = mob.position();
            double radius = attack.get("radius");
            // It digs in where it lands, and doesn't slide on past the mark.
            mob.setDeltaMovement(0, mob.getDeltaMovement().y, 0);
            sound(attack, SoundEvents.RAVAGER_STEP, 2, 0.6);
            sound(attack, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 2, 0.5);
            Fx.debris(level, foot, 50, radius * 0.5);
            Fx.ring(level, SILK.fading(1.8), foot.add(0, 0.2, 0), radius, 28, 0);
            Fx.shockwave(level, ParticleTypes.POOF, foot.add(0, 0.2, 0), 20, 0.3);
            Fx.burst(level, COBWEB, foot.add(0, 0.4, 0), 30, radius * 0.4, 0.1);
            for (LivingEntity victim : Foes.within(mob, foot, radius, 2)) {
                if (mob.hasLineOfSight(victim)
                        && Foes.hurt(mob, victim, attack.get("damage"), true)) {
                    Foes.push(victim, foot, 0.5, 0.25);
                }
            }
        }
    }

    /** One heavy glob of silk that drags at whoever it hits. */
    private static final class SilkSpit extends Move {
        private static final int LOCK_TICKS = 6;

        private SilkSpit() {
            super("silk_spit", 14);
        }

        @Override
        boolean suits(Mob mob, LivingEntity target, Values values) {
            double distance = mob.distanceTo(target);
            return distance >= values.get("silk_spit_min_range")
                    && distance <= values.get("silk_spit_range");
        }

        @Override
        void begin(Attack attack) {
            sound(attack, SoundEvents.LLAMA_ANGRY, 1.5, 0.5);
        }

        @Override
        void warn(Attack attack, int tick) {
            Vec3 from = mouth(attack.mob);
            if (tick <= attack.windUp - LOCK_TICKS && attack.reachable()) {
                attack.aim = Aim.at(from, attack.target);
            }
            ServerLevel level = attack.level();
            Fx.gather(level, ParticleTypes.WHITE_ASH, from, 1.2, 3);
            Fx.burst(level, SILK.dust(0.6 + tick * 0.05), from, 2, 0.08, 0);
            if (tick % 4 == 0) {
                Vec3 end = from.add(attack.aim.scale(attack.get("range")));
                Fx.line(level, SILK.dust(0.5), from, Aim.stop(attack.mob, from, end), 0.8);
                sound(attack, SoundEvents.SLIME_SQUISH_SMALL, 1.5, 0.5 + tick * 0.03);
            }
        }

        @Override
        boolean facesTarget(Attack attack, int tick) {
            return tick <= attack.windUp - LOCK_TICKS;
        }

        @Override
        void strike(Attack attack) {
            sound(attack, SoundEvents.LLAMA_SPIT, 2, 0.5);
            Vec3 velocity = attack.aim.scale(attack.get("speed"));
            new SilkGlob(attack, mouth(attack.mob), velocity).launch();
        }
    }

    private static final class SilkGlob extends Bolt {
        private final double damage;
        private final int slowTicks;
        private final int slowLevel;

        private SilkGlob(Attack attack, Vec3 from, Vec3 velocity) {
            super(attack.mob, from, velocity);
            damage = attack.get("damage");
            slowTicks = attack.ticks("slow_seconds");
            slowLevel = attack.whole("slow_level");
            radius = 0.4;
            life = 40;
        }

        @Override
        protected void trail(Vec3 from, Vec3 to) {
            Fx.burst(level, SILK.dust(1.8), to, 8, 0.15, 0);
            Fx.burst(level, ParticleTypes.ITEM_COBWEB, to, 3, 0.1, 0.02);
            Fx.line(level, SILK.fading(0.8), from, to, 0.3);
        }

        @Override
        protected void hit(LivingEntity victim) {
            splat();
            if (Foes.hurt(caster, victim, damage, true)) {
                Effects.give(victim, MobEffects.MOVEMENT_SLOWDOWN, slowTicks, slowLevel, caster);
            }
        }

        @Override
        protected void land() {
            splat();
        }

        private void splat() {
            Fx.burst(level, COBWEB, position, 25, 0.3, 0.1);
            Fx.burst(level, ParticleTypes.POOF, position, 6, 0.2, 0.02);
            Fx.sound(level, position, SoundEvents.SLIME_ATTACK, 1.5, 0.6);
        }
    }

    /**
     * A razor strand that whips in an arc through where the target stood. {@code turn_degrees} is
     * how far a tick it may also bend after the target.
     */
    private static final class SilkLash extends BeamMove {
        private SilkLash() {
            super("silk_lash", 12);
        }

        @Override
        Vec3 origin(Mob mob) {
            return Aim.point(mob, 1.0, 0.95, 0);
        }

        @Override
        void begin(Attack attack) {
            sound(attack, SoundEvents.SPIDER_AMBIENT, 2, 0.5);
        }

        @Override
        void warn(Attack attack, int tick) {
            // How far out to draw the arc. It stops moving when the aim does.
            if (tick <= attack.windUp - 8 && attack.reachable()) {
                attack.spot = attack.target.position();
            }
            super.warn(attack, tick);
            Fx.gather(attack.level(), ParticleTypes.END_ROD, origin(attack.mob), 1.5, 1);
            if (tick % 6 == 1) {
                // The strand being drawn tighter.
                sound(attack, SoundEvents.TRIPWIRE_CLICK_ON, 2, 0.5 + tick * 0.04);
            }
        }

        /** The edge it starts from, and the arc it will cross. */
        @Override
        void showAim(Attack attack, Vec3 from, Vec3 to, int tick) {
            ServerLevel level = attack.level();
            double half = attack.get("sweep_degrees") / 2;
            Vec3 first = from.add(Aim.fan(to.subtract(from), -half));
            Fx.line(level, SILK.dust(0.5), from, Aim.stop(attack.mob, from, first), 0.7);
            if (tick % 4 != 0) {
                return;
            }
            // As far out as the target was when the aim locked.
            double far =
                    Math.min(attack.spot.distanceTo(attack.mob.position()), attack.get("range"));
            Vec3 way = attack.aim.scale(far);
            for (double turn = -half; turn <= half; turn += 6) {
                Vec3 at = from.add(Aim.fan(way, turn));
                Fx.dot(level, SILK.shade(1.2), Aim.stop(attack.mob, from, at));
            }
        }

        @Override
        void strike(Attack attack) {
            // From here on the spot holds the middle of the sweep, as a direction.
            attack.spot = attack.aim;
            attack.aim = swept(attack, 0);
            sound(attack, SoundEvents.TRIDENT_RIPTIDE_1.value(), 1.5, 1.6);
            sound(attack, SoundEvents.PLAYER_ATTACK_SWEEP, 2, 0.5);
            super.strike(attack);
        }

        @Override
        void follow(Attack attack, int tick) {
            if (tick < attack.ticks("seconds")) {
                attack.aim = swept(attack, tick);
                if (tick % 6 == 0) {
                    sound(attack, SoundEvents.PLAYER_ATTACK_SWEEP, 1.5, 0.7);
                }
            }
            super.follow(attack, tick);
        }

        /** From its own right to its left. */
        private static Vec3 swept(Attack attack, int tick) {
            double part = (double) tick / Math.max(1, attack.ticks("seconds") - 1);
            return Aim.fan(attack.spot, attack.get("sweep_degrees") * (part - 0.5));
        }

        @Override
        void show(Attack attack, Vec3 from, Vec3 to, int tick) {
            ServerLevel level = attack.level();
            Vec3 way = to.subtract(from);
            Vec3 side = Fx.side(way.normalize());
            int points = Math.max(1, (int) (way.length() / 0.35));
            for (int i = 0; i <= points; i++) {
                double part = (double) i / points;
                // A ripple runs out along the whip, and both ends stay put.
                double bend = Math.sin(part * Math.PI) * Math.sin(part * 9 - tick * 1.4) * 0.25;
                Vec3 at = from.add(way.scale(part)).add(side.scale(bend));
                Fx.dot(level, SILK.dust(0.9), at);
            }
            Fx.burst(level, ParticleTypes.SWEEP_ATTACK, to, 1, 0, 0);
            Fx.burst(level, COBWEB, to, 4, 0.2, 0.05);
            Fx.burst(level, ParticleTypes.WHITE_ASH, from.lerp(to, 0.6), 6, 0.8, 0);
        }

        @Override
        void burned(Attack attack, LivingEntity victim) {
            Vec3 middle = victim.getBoundingBox().getCenter();
            Fx.burst(attack.level(), ParticleTypes.DAMAGE_INDICATOR, middle, 8, 0.25, 0.15);
            sound(attack, SoundEvents.TRIDENT_HIT, 1.5, 1.4);
        }
    }

    /** A fan of poison globs. More of them once it is enraged. */
    private static final class VenomVolley extends Move {
        private static final int LOCK_TICKS = 6;
        private static final double GRAVITY = 0.03;

        private VenomVolley() {
            super("venom_volley", 16);
        }

        @Override
        boolean suits(Mob mob, LivingEntity target, Values values) {
            double distance = mob.distanceTo(target);
            return distance >= values.get("venom_volley_min_range")
                    && distance <= values.get("venom_volley_range");
        }

        @Override
        void begin(Attack attack) {
            lock(attack);
            sound(attack, SoundEvents.SPIDER_HURT, 1.5, 0.5);
        }

        private static void lock(Attack attack) {
            if (attack.reachable()) {
                attack.spot = attack.target.getBoundingBox().getCenter();
            }
        }

        @Override
        void warn(Attack attack, int tick) {
            if (tick <= attack.windUp - LOCK_TICKS) {
                lock(attack);
            }
            ServerLevel level = attack.level();
            Vec3 from = mouth(attack.mob);
            Fx.burst(level, ParticleTypes.ITEM_SLIME, from, 3, 0.2, 0.02);
            Fx.burst(level, ParticleTypes.SNEEZE, from, 2, 0.15, 0.01);
            if (tick % 4 == 1) {
                // The ground it will spray.
                Vec3 way = attack.spot.subtract(from).multiply(1, 0, 1);
                double half = attack.get("spread_degrees") / 2;
                Vec3 foot = attack.mob.position().add(0, 0.2, 0);
                for (double turn = -half; turn <= half; turn += half / 2) {
                    Vec3 end = foot.add(Aim.fan(way, turn));
                    Fx.line(level, Fx.TOXIC.shade(1.2), foot.lerp(end, 0.3), end, 0.8);
                }
                sound(attack, SoundEvents.SLIME_SQUISH, 1.5, 0.5 + tick * 0.03);
            }
        }

        @Override
        boolean facesTarget(Attack attack, int tick) {
            return tick <= attack.windUp - LOCK_TICKS;
        }

        @Override
        void strike(Attack attack) {
            Vec3 from = mouth(attack.mob);
            Vec3 way = attack.spot.subtract(from);
            Vec3 flat = way.multiply(1, 0, 1);
            double speed = attack.get("speed");
            // Lobbed, so the middle glob comes down where the target was.
            double ticks = Math.max(1, flat.length() / speed);
            double up = way.y / ticks + GRAVITY * (ticks + 1) / 2;
            int globs = attack.whole(isEnraged(attack.mob) ? "enraged_globs" : "globs");
            double spread = attack.get("spread_degrees");
            for (int i = 0; i < globs; i++) {
                double turn = globs == 1 ? 0 : spread * ((double) i / (globs - 1) - 0.5);
                Vec3 velocity = Aim.fan(flat.normalize(), turn).scale(speed).add(0, up, 0);
                new VenomGlob(attack, from, velocity).launch();
            }
            sound(attack, SoundEvents.LLAMA_SPIT, 2, 0.7);
            sound(attack, SoundEvents.SLIME_ATTACK, 2, 0.5);
            Fx.burst(attack.level(), ParticleTypes.ITEM_SLIME, from, 25, 0.3, 0.1);
        }
    }

    private static final class VenomGlob extends Bolt {
        private final double damage;
        private final int poisonTicks;
        private final int poisonLevel;

        private VenomGlob(Attack attack, Vec3 from, Vec3 velocity) {
            super(attack.mob, from, velocity);
            damage = attack.get("damage");
            poisonTicks = attack.ticks("poison_seconds");
            poisonLevel = attack.whole("poison_level");
            gravity = VenomVolley.GRAVITY;
        }

        @Override
        protected void trail(Vec3 from, Vec3 to) {
            Fx.burst(level, Fx.TOXIC.fading(1.4), to, 3, 0.08, 0);
            Fx.burst(level, ParticleTypes.ITEM_SLIME, to, 2, 0.1, 0);
        }

        @Override
        protected void hit(LivingEntity victim) {
            splat();
            if (Foes.hurt(caster, victim, damage, true)) {
                Effects.give(victim, MobEffects.POISON, poisonTicks, poisonLevel, caster);
            }
        }

        @Override
        protected void land() {
            splat();
        }

        private void splat() {
            Fx.burst(level, ParticleTypes.ITEM_SLIME, position, 12, 0.25, 0.05);
            Fx.burst(level, ParticleTypes.SNEEZE, position, 8, 0.3, 0.02);
            Fx.sound(level, position, SoundEvents.SLIME_SQUISH_SMALL, 1, 0.6);
        }
    }

    /** The cocoons on its back split and its young crawl out. */
    private static final class Broodburst extends Move {
        private Broodburst() {
            super("broodburst", 20);
        }

        @Override
        boolean suits(Mob mob, LivingEntity target, Values values) {
            return mob.distanceTo(target) <= values.get("broodburst_range")
                    && Summons.of(mob).size() < values.whole("broodburst_max");
        }

        @Override
        void begin(Attack attack) {
            sound(attack, SoundEvents.SILVERFISH_AMBIENT, 2, 0.5);
        }

        @Override
        void warn(Attack attack, int tick) {
            ServerLevel level = attack.level();
            Vec3 cocoons = back(attack.mob);
            Fx.burst(level, ParticleTypes.ITEM_COBWEB, cocoons, 1 + tick / 10, 0.35, 0.02);
            Fx.gather(level, ParticleTypes.WHITE_ASH, cocoons, 2, 2);
            if (tick % Math.max(3, 10 - tick / 5) == 0) {
                // Something is moving in there, faster and faster.
                sound(attack, SoundEvents.TURTLE_EGG_CRACK, 2, 0.5 + tick * 0.02);
                sound(attack, SoundEvents.SILVERFISH_STEP, 2, 0.6);
                Fx.ring(level, SILK.dust(1), attack.mob.position().add(0, 0.2, 0), 1.6, 16, tick);
            }
        }

        @Override
        void strike(Attack attack) {
            Mob mob = attack.mob;
            ServerLevel level = attack.level();
            Vec3 cocoons = back(mob);
            sound(attack, SoundEvents.TURTLE_EGG_HATCH, 3, 0.5);
            sound(attack, SoundEvents.SLIME_ATTACK, 2, 0.5);
            sound(attack, SoundEvents.SILVERFISH_HURT, 2, 0.6);
            Fx.burst(level, COBWEB, cocoons, 60, 0.6, 0.2);
            Fx.burst(level, ParticleTypes.ITEM_SLIME, cocoons, 20, 0.4, 0.1);
            Fx.burst(level, SILK.fading(2), cocoons, 25, 0.6, 0);
            Summons.call(
                    mob,
                    EntityType.CAVE_SPIDER,
                    attack.whole("count"),
                    attack.whole("max"),
                    spider -> crawlOut(mob, spider));
        }

        /** Drops it off the back, if there is room there. */
        private static void crawlOut(Mob mob, CaveSpider spider) {
            Vec3 found = spider.position();
            Vec3 way = Vec3.directionFromRotation(0, mob.getYRot() + 180);
            way = Aim.fan(way, (mob.getRandom().nextDouble() - 0.5) * 160);
            Vec3 cocoons = back(mob);
            spider.setPos(cocoons);
            if (mob.level().noCollision(spider) && mob.hasLineOfSight(spider)) {
                spider.setDeltaMovement(way.scale(0.3).add(0, 0.3, 0));
            } else {
                spider.setPos(found);
            }
        }
    }

    private static final class Shriek extends Enrage {
        private Shriek() {
            super(Fx.SILK, SoundEvents.SPIDER_DEATH, 0.5, 16);
        }

        @Override
        void strike(Attack attack) {
            super.strike(attack);
            ServerLevel level = attack.level();
            sound(attack, SoundEvents.ELDER_GUARDIAN_CURSE, 1.5, 1.6);
            sound(attack, SoundEvents.SPIDER_HURT, 3, 0.5);
            Vec3 foot = attack.mob.position().add(0, 0.2, 0);
            // Threads fly out every way.
            for (int i = 0; i < 12; i++) {
                Vec3 end = Fx.around(foot, 4, Math.PI * i / 6);
                Fx.line(level, SILK.dust(0.8), back(attack.mob), end, 0.6);
            }
            Fx.burst(level, COBWEB, back(attack.mob), 40, 0.8, 0.2);
        }
    }
}
