package io.github.virtuouz.slop.mobaffixes.behavior;

import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The skeleton's lesser abilities (#16), smaller and quieter forms of what {@link
 * BoneSovereignMoves} does, answered the same way. See {@link Ability} for how to add one.
 */
final class SkeletonAbilities {
    /** How large their particles are and how loud they are, next to the boss's. */
    private static final double SIZE = 0.6;

    private SkeletonAbilities() {}

    static List<Ability> list() {
        return List.of(
                Ability.active(Tier.IRON, "skeleton", new PiercingArrow(), 1, 12)
                        .value("damage", 5)
                        .value("min_range", 3)
                        .value("range", 20)
                        .value("lock_seconds", 0.3)
                        .value("width", 0.4)
                        .build(),
                Ability.active(Tier.IRON, "skeleton", new RibSnare(), 1.2, 12)
                        .value("damage", 4)
                        .value("reach", 3)
                        .value("radius", 1.6)
                        .value("gap_degrees", 80)
                        .value("seconds", 1.2)
                        .value("slow_level", 1)
                        .testedAt(2)
                        .build(),
                Ability.active(Tier.DIAMOND, "skeleton", new LesserRain(), 1.5, 14)
                        .value("damage", 2)
                        .value("min_range", 4)
                        .value("range", 16)
                        .value("radius", 2.5)
                        .value("seconds", 2)
                        .build(),
                Ability.active(Tier.DIAMOND, "skeleton", new BoneSquire(), 1.5, 30)
                        .value("range", 16)
                        .value("ward_projectile_multiplier", 0.5)
                        .with(new Ward())
                        .harmless()
                        .build());
    }

    /** From the edge of its body, which is wider on the higher tiers, to the target's edge. */
    private static double gap(Mob mob, LivingEntity target) {
        return target.position().subtract(mob.position()).horizontalDistance()
                - (mob.getBbWidth() + target.getBbWidth()) / 2;
    }

    /** Where its bow is, kept out of walls. */
    private static Vec3 bow(Mob mob) {
        Vec3 front = Vec3.directionFromRotation(0, mob.getYRot());
        Vec3 point =
                mob.position()
                        .add(front.scale(mob.getBbWidth() / 2 + 0.3))
                        .add(0, mob.getBbHeight() * 0.72, 0);
        return Aim.stop(mob, mob.getEyePosition(), point);
    }

    /** Raises what it holds, and draws it if it is a bow. */
    private static void draw(Mob mob) {
        mob.stopUsingItem();
        mob.setAggressive(true);
        for (InteractionHand hand : InteractionHand.values()) {
            if (mob.getItemInHand(hand).is(Items.BOW)) {
                mob.startUsingItem(hand);
                break;
            }
        }
        mob.playSound(SoundEvents.CROSSBOW_LOADING_START.value(), 1.2F, 0.6F);
    }

    private static void lower(Mob mob) {
        mob.stopUsingItem();
        // Its own bow goal doesn't raise it again by itself.
        mob.setAggressive(mob.getTarget() != null);
    }

    /** A thin line that follows the target and locks, then one arrow through all that is on it. */
    private static final class PiercingArrow extends Move {
        private PiercingArrow() {
            super("piercing_arrow", 14);
        }

        @Override
        boolean suits(Mob mob, LivingEntity target, Values values) {
            double distance = gap(mob, target);
            return distance >= values.get("piercing_arrow_min_range")
                    && distance <= values.get("piercing_arrow_range");
        }

        private static int lockTick(Attack attack) {
            return Math.max(0, attack.windUp - attack.ticks("lock_seconds"));
        }

        private static Vec3 end(Attack attack, Vec3 from) {
            Vec3 far = from.add(attack.aim.scale(attack.get("range") * 1.25));
            return Aim.stop(attack.mob, from, far);
        }

        @Override
        void begin(Attack attack) {
            attack.spot = bow(attack.mob);
            draw(attack.mob);
            attack.mob.playSound(SoundEvents.SOUL_ESCAPE.value(), 2, 1.4F);
        }

        @Override
        boolean facesTarget(Attack attack, int tick) {
            return tick <= lockTick(attack);
        }

        @Override
        void warn(Attack attack, int tick) {
            ServerLevel level = attack.level();
            int lock = lockTick(attack);
            if (tick <= lock) {
                attack.spot = bow(attack.mob);
                if (attack.reachable()) {
                    attack.aim = Aim.at(attack.spot, attack.target);
                }
            }
            Vec3 from = attack.spot;
            Vec3 to = end(attack, from);
            Fx.gather(level, ParticleTypes.SOUL_FIRE_FLAME, from, 0.8, 1);
            if (tick == lock) {
                // The moment to get out of the line: a flash and two sharp sounds.
                Fx.sound(level, from, SoundEvents.CROSSBOW_LOADING_END.value(), 2, 0.8);
                Fx.sound(level, to, SoundEvents.AMETHYST_BLOCK_HIT, 2, 1.8);
                Fx.burst(level, ParticleTypes.END_ROD, from, 4, 0.05, 0.05);
                Fx.burst(level, ParticleTypes.ELECTRIC_SPARK, to, 8, 0.15, 0.2);
            }
            if (tick % 2 == 0 || tick == lock) {
                Fx.line(level, Fx.COLD.dust(0.5), from, to, 0.6);
                if (tick >= lock) {
                    Fx.line(level, ParticleTypes.ELECTRIC_SPARK, from, to, 0.7);
                }
            }
        }

        @Override
        void strike(Attack attack) {
            Mob mob = attack.mob;
            ServerLevel level = attack.level();
            Vec3 from = attack.spot;
            Vec3 to = end(attack, from);
            mob.stopUsingItem();
            // The arrow is for show: the line is what hurts.
            double length = from.distanceTo(to);
            BoneSovereignMoves.RoyalArrow arrow =
                    new BoneSovereignMoves.RoyalArrow(
                            mob, from, true, Math.max(1, (int) Math.ceil(length / 3)));
            arrow.setNoGravity(true);
            arrow.shoot(attack.aim.x, attack.aim.y, attack.aim.z, 3, 0);
            level.addFreshEntity(arrow);
            Fx.line(level, ParticleTypes.SOUL_FIRE_FLAME, from, to, 0.5);
            Fx.burst(level, ParticleTypes.SNOWFLAKE, to, 10, 0.1, 0.1);
            Fx.sound(level, from, SoundEvents.SKELETON_SHOOT, 1.5, 0.6);
            Fx.sound(level, from, SoundEvents.TRIDENT_THROW.value(), 1, 1);

            double width = attack.get("width") / 2;
            for (LivingEntity victim : Foes.in(mob, new AABB(from, to).inflate(width + 1))) {
                AABB box = victim.getBoundingBox().inflate(width);
                if (box.contains(from) || box.clip(from, to).isPresent()) {
                    Foes.hurt(mob, victim, attack.get("damage"), true);
                }
            }
        }

        @Override
        void end(Attack attack) {
            lower(attack.mob);
        }
    }

    /**
     * Ribs rise in a ring around the target, with one side open, and snap shut. Whoever is still
     * inside is hurt. {@link Attack#spot} is its middle and {@link Attack#aim} points to the gap.
     */
    private static final class RibSnare extends Move {
        private static final int LOCK_TICKS = 8;
        private static final int RISE_TICKS = 4;
        private static final int SNAP_TICKS = 5;
        private static final double BAND = 0.4;
        private static final double HEIGHT = 2;
        private static final int GAP_TRIES = 12;

        private RibSnare() {
            super("rib_snare", 4);
        }

        @Override
        boolean suits(Mob mob, LivingEntity target, Values values) {
            return gap(mob, target) <= values.get("rib_snare_reach")
                    && Math.abs(target.getY() - mob.getY()) < 2.5;
        }

        /** It holds them until the ribs have snapped shut. */
        @Override
        int recovery(Attack attack) {
            return cageTicks(attack) + super.recovery(attack);
        }

        private static int cageTicks(Attack attack) {
            return Math.max(SNAP_TICKS + 1, attack.ticks("seconds"));
        }

        @Override
        void begin(Attack attack) {
            // Without a target, such as from the command, it rises ahead.
            Vec3 at =
                    attack.target == null
                            ? attack.mob.position().add(attack.aim.scale(2.5))
                            : attack.spot;
            attack.spot = Aim.ground(attack.mob, at);
            draw(attack.mob);
            attack.mob.playSound(SoundEvents.SKELETON_AMBIENT, 1.2F, 0.5F);
        }

        @Override
        void warn(Attack attack, int tick) {
            if (tick <= attack.windUp - LOCK_TICKS && attack.reachable()) {
                attack.spot = Aim.ground(attack.mob, attack.target.position());
            }
            // The gap is chosen once the ring holds still, so that it doesn't face a wall.
            if (tick == 1 || tick == attack.windUp - LOCK_TICKS) {
                openGap(attack, tick == 1);
            }
            ServerLevel level = attack.level();
            double radius = attack.get("radius");
            Vec3 mark = attack.spot.add(0, 0.15, 0);
            Fx.gather(level, ParticleTypes.SOUL_FIRE_FLAME, bow(attack.mob), 0.8, 1);
            if (tick % 3 == 0) {
                int points = (int) (radius * 14);
                for (int i = 0; i < points; i++) {
                    double angle = Math.PI * 2 * i / points;
                    if (!inGap(attack, angle)) {
                        Fx.dot(level, BoneSovereignMoves.BONE, Fx.around(mark, radius, angle));
                        if (i % 2 == 0) {
                            Fx.dot(level, Fx.COLD.dust(0.7), Fx.around(mark, radius - BAND, angle));
                        }
                    }
                }
            }
            double angle = level.getRandom().nextDouble() * Math.PI * 2;
            if (!inGap(attack, angle)) {
                Fx.debris(level, Fx.around(attack.spot, radius, angle), 4, 0.15);
            }
            if (tick % 7 == 1) {
                Fx.sound(level, mark, SoundEvents.BONE_BLOCK_BREAK, 1.2, 0.6);
            }
        }

        /** Turns the gap to a side that can be walked out of. */
        private static void openGap(Attack attack, boolean first) {
            Mob mob = attack.mob;
            double out = attack.get("radius") + 1;
            Vec3 middle = attack.spot.add(0, 0.7, 0);
            Vec3 way = first ? null : attack.aim;
            for (int i = 0; i < GAP_TRIES; i++) {
                if (way != null) {
                    Vec3 to = middle.add(way.scale(out));
                    if (Aim.stop(mob, middle, to).equals(to)) {
                        break;
                    }
                }
                double angle = mob.getRandom().nextDouble() * Math.PI * 2;
                way = new Vec3(Math.cos(angle), 0, Math.sin(angle));
            }
            attack.aim = way;
        }

        private static boolean inGap(Attack attack, double angle) {
            double off =
                    Math.toDegrees(angle - Math.atan2(attack.aim.z, attack.aim.x)) % 360;
            off = Math.abs((off + 540) % 360 - 180);
            return off < attack.get("gap_degrees") / 2;
        }

        @Override
        void strike(Attack attack) {
            ServerLevel level = attack.level();
            attack.mob.stopUsingItem();
            attack.mob.swing(InteractionHand.MAIN_HAND);
            double radius = attack.get("radius");
            for (LivingEntity victim : Foes.within(attack.mob, attack.spot, radius, HEIGHT)) {
                trap(attack, victim, cageTicks(attack));
            }
            for (int i = 0; i < 10; i++) {
                double angle = Math.PI * 2 * i / 10;
                if (!inGap(attack, angle)) {
                    Fx.column(
                            level,
                            BoneSovereignMoves.BONE_CHIPS,
                            Fx.around(attack.spot, radius, angle),
                            1.2,
                            0.2,
                            5,
                            0.1);
                }
            }
            Fx.sound(level, attack.spot, SoundEvents.BONE_BLOCK_PLACE, 1.8, 0.6);
            Fx.sound(level, attack.spot, SoundEvents.EVOKER_FANGS_ATTACK, 1.8, 0.7);
            ribs(attack, radius, 0.4);
        }

        private static void trap(Attack attack, LivingEntity victim, int ticks) {
            if (attack.hurt.add(victim)) {
                Effects.give(
                        victim,
                        MobEffects.MOVEMENT_SLOWDOWN,
                        ticks,
                        attack.whole("slow_level"),
                        attack.mob);
            }
        }

        /** Ribs that lean inward at the top. */
        private static void ribs(Attack attack, double at, double height) {
            int ribs = (int) (attack.get("radius") * 7);
            for (int i = 0; i < ribs; i++) {
                double angle = Math.PI * 2 * i / ribs;
                if (inGap(attack, angle)) {
                    continue;
                }
                for (int step = 0; step <= 5; step++) {
                    double up = step / 5.0;
                    Vec3 point =
                            Fx.around(attack.spot, at * (1 - 0.4 * up * up * up), angle)
                                    .add(0, up * HEIGHT * height + 0.1, 0);
                    Fx.dot(
                            attack.level(),
                            step == 5 ? Fx.COLD.dust(0.9) : BoneSovereignMoves.BONE,
                            point);
                }
            }
        }

        @Override
        void follow(Attack attack, int tick) {
            int cage = cageTicks(attack);
            if (tick > cage) {
                return;
            }
            double radius = attack.get("radius");
            int left = cage - tick;
            if (left > SNAP_TICKS) {
                hold(attack, radius, left);
                if (tick % 3 == 0) {
                    ribs(attack, radius, Math.min(1, (double) tick / RISE_TICKS));
                }
                if (left == SNAP_TICKS + 8) {
                    Fx.sound(
                            attack.level(), attack.spot, SoundEvents.SKELETON_HURT, 1.8, 0.5);
                }
            } else if (left > 0) {
                ribs(attack, radius * left / SNAP_TICKS, 1);
            } else {
                snap(attack, radius);
            }
        }

        /** The ribs don't let anyone pass, except through the gap. */
        private static void hold(Attack attack, double radius, int left) {
            for (LivingEntity foe :
                    Foes.within(attack.mob, attack.spot, radius - BAND, HEIGHT)) {
                trap(attack, foe, left);
            }
            attack.hurt.removeIf(entity -> {
                Vec3 off = entity.position().subtract(attack.spot);
                double distance = off.horizontalDistance();
                if (!(entity instanceof LivingEntity victim)
                        || !Effects.canAffect(victim)
                        || victim.level() != attack.mob.level()
                        || distance > radius + BAND) {
                    return true;
                }
                if (distance > radius - BAND && !inGap(attack, Math.atan2(off.z, off.x))) {
                    Vec3 in = off.multiply(-1, 0, -1).normalize().scale(0.2);
                    victim.setDeltaMovement(in.x, victim.getDeltaMovement().y, in.z);
                    victim.hurtMarked = true; // or players' own games don't move them
                }
                return false;
            });
        }

        private static void snap(Attack attack, double radius) {
            ServerLevel level = attack.level();
            for (LivingEntity victim : Foes.within(attack.mob, attack.spot, radius, HEIGHT)) {
                Foes.hurt(attack.mob, victim, attack.get("damage"), true);
            }
            Fx.column(level, BoneSovereignMoves.BONE_CHIPS, attack.spot, 1.6, 0.8, 25, 0.2);
            Fx.burst(level, Fx.COLD.fading(1.2), attack.spot.add(0, 0.8, 0), 14, 0.4, 0);
            Fx.sound(level, attack.spot, SoundEvents.BONE_BLOCK_BREAK, 1.8, 0.5);
            Fx.sound(level, attack.spot, SoundEvents.SKELETON_DEATH, 1.2, 0.7);
        }

        @Override
        void end(Attack attack) {
            lower(attack.mob);
        }
    }

    /** The boss's arrow rain on a smaller circle. A roof shelters from it. */
    private static final class LesserRain extends Move {
        private static final int LOCK_TICKS = 12;
        private static final int WAVE_TICKS = 10;

        private LesserRain() {
            super("lesser_rain", 14);
        }

        @Override
        boolean suits(Mob mob, LivingEntity target, Values values) {
            double distance = gap(mob, target);
            return distance >= values.get("lesser_rain_min_range")
                    && distance <= values.get("lesser_rain_range");
        }

        @Override
        void begin(Attack attack) {
            Vec3 at =
                    attack.target == null
                            ? attack.mob.position().add(attack.aim.scale(8))
                            : attack.spot;
            attack.spot = Aim.ground(attack.mob, at);
            draw(attack.mob);
        }

        @Override
        void warn(Attack attack, int tick) {
            if (tick <= attack.windUp - LOCK_TICKS && attack.reachable()) {
                attack.spot = Aim.ground(attack.mob, attack.target.position());
            }
            Mob mob = attack.mob;
            ServerLevel level = attack.level();
            mob.setXRot(-60); // the bow goes up
            double radius = attack.get("radius");
            Vec3 mark = attack.spot.add(0, 0.15, 0);
            Fx.gather(level, ParticleTypes.SOUL_FIRE_FLAME, bow(mob).add(0, 0.5, 0), 0.8, 1);
            if (tick % 3 == 0) {
                Fx.ring(level, Fx.COLD.dust(0.9), mark, radius, (int) (radius * 9), tick * 0.05);
                // Closes in as the arrows come.
                double left = 1 - (double) tick / attack.windUp;
                Fx.ring(level, Fx.COLD.dust(0.5), mark, radius * left, 12, -tick * 0.1);
                Fx.burst(level, ParticleTypes.SOUL_FIRE_FLAME, mark.add(0, 4, 0), 2, radius / 3, 0);
            }
            if (tick % 10 == 1) {
                Fx.sound(level, mark, SoundEvents.SOUL_ESCAPE.value(), 1.2, 0.7);
            }
        }

        @Override
        void strike(Attack attack) {
            Mob mob = attack.mob;
            ServerLevel level = attack.level();
            mob.stopUsingItem();
            Vec3 from = bow(mob).add(0, 0.3, 0);
            // The volley leaves the bow. It is only for show: what falls on the mark hurts.
            for (int i = 0; i < 4; i++) {
                BoneSovereignMoves.RoyalArrow arrow =
                        new BoneSovereignMoves.RoyalArrow(mob, from, true, 14);
                arrow.shoot(
                        (mob.getRandom().nextDouble() - 0.5) * 0.3,
                        1,
                        (mob.getRandom().nextDouble() - 0.5) * 0.3,
                        1.8F,
                        0);
                level.addFreshEntity(arrow);
            }
            Fx.sound(level, from, SoundEvents.SKELETON_SHOOT, 1.8, 0.6);
            Fx.sound(level, from, SoundEvents.ARROW_SHOOT, 1.8, 0.6);
            // It goes on by itself, as the boss's does, but not past the caster's death.
            Spells.cast(
                    mob,
                    new BoneSovereignMoves.ArrowRain.Downpour(
                            mob,
                            attack.spot,
                            attack.get("radius"),
                            attack.get("damage"),
                            Math.max(1, attack.ticks("seconds") / WAVE_TICKS),
                            SIZE,
                            false));
        }

        @Override
        void end(Attack attack) {
            lower(attack.mob);
        }
    }

    /** Calls one plain skeleton, which wards it while it lives: see {@link Ward}. */
    private static final class BoneSquire extends Move {
        private BoneSquire() {
            super("bone_squire", 14);
        }

        @Override
        boolean suits(Mob mob, LivingEntity target, Values values) {
            return Ward.squires(mob).isEmpty()
                    && mob.distanceTo(target) <= values.get("bone_squire_range");
        }

        @Override
        void begin(Attack attack) {
            draw(attack.mob);
            attack.mob.playSound(SoundEvents.SOUL_ESCAPE.value(), 1.8F, 0.6F);
            attack.mob.playSound(SoundEvents.WITHER_AMBIENT, 0.9F, 0.8F);
        }

        @Override
        void warn(Attack attack, int tick) {
            ServerLevel level = attack.level();
            Mob mob = attack.mob;
            Vec3 foot = mob.position().add(0, 0.15, 0);
            double radius = mob.getBbWidth() / 2 + 1.4;
            if (tick % 3 == 0) {
                double turn = tick * 0.08;
                Fx.ring(level, Fx.COLD.fading(1), foot, radius, 18, turn);
                Fx.star(level, Fx.COLD.dust(0.6), foot, radius, 5, 2, 0.6, -turn);
            }
            // Graves stir where the squire may rise.
            Vec3 grave = Fx.around(foot, radius, level.getRandom().nextDouble() * Math.PI * 2);
            Fx.burst(level, ParticleTypes.SOUL, grave, 1, 0.15, 0.02);
            Fx.debris(level, grave, 3, 0.2);
            if (tick % 8 == 0) {
                Fx.sound(level, foot, SoundEvents.SOUL_SAND_BREAK, 1.2, 0.6);
            }
        }

        @Override
        void strike(Attack attack) {
            Mob mob = attack.mob;
            ServerLevel level = attack.level();
            mob.stopUsingItem();
            if (!Ward.squires(mob).isEmpty()) {
                return; // never more than one, however it was started
            }
            List<Skeleton> squires =
                    Summons.call(
                            mob,
                            EntityType.SKELETON,
                            1,
                            Summons.of(mob).size() + 1,
                            squire -> {
                                AffixedMobs.assign(squire, Tier.NONE, List.of(), true);
                                squire.addTag(Ward.SQUIRE);
                                // Against daylight, and not to be farmed.
                                squire.setItemSlot(
                                        EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
                                squire.setDropChance(EquipmentSlot.HEAD, 0);
                            });
            for (Skeleton squire : squires) {
                Vec3 at = squire.position();
                Fx.column(level, ParticleTypes.SOUL_FIRE_FLAME, at, 2, 0.5, 14, 0.02);
                Fx.column(level, BoneSovereignMoves.BONE_CHIPS, at, 1, 0.6, 12, 0.1);
                Fx.sound(level, at, SoundEvents.SKELETON_CONVERTED_TO_STRAY, 1.8, 0.7);
            }
        }

        @Override
        void end(Attack attack) {
            lower(attack.mob);
        }
    }

    /** While its squire lives, what is shot or thrown does it less harm. */
    static final class Ward implements Behavior {
        static final String SQUIRE = "slop_mob_affixes.squire";
        // On the knight, so that the ward's end is shown once.
        private static final String WARDED = "slop_mob_affixes.warded";

        static List<Mob> squires(Mob mob) {
            return Summons.of(mob).stream()
                    .filter(called -> called.getTags().contains(SQUIRE))
                    .toList();
        }

        private static double multiplier(Values values) {
            return values.get("bone_squire_ward_projectile_multiplier");
        }

        @Override
        public double incomingDamageMultiplier(Mob mob, DamageSource source, Values values) {
            if (!BoneSovereignMoves.isShot(source) || squires(mob).isEmpty()) {
                return 1;
            }
            double let = multiplier(values);
            if (let < 1) {
                ServerLevel level = (ServerLevel) mob.level();
                Vec3 middle = mob.getBoundingBox().getCenter();
                Fx.burst(level, Fx.COLD.fading(1), middle, 8, 0.3, 0);
                Fx.burst(level, ParticleTypes.ELECTRIC_SPARK, middle, 8, 0.2, 0.2);
                Fx.sound(level, middle, SoundEvents.AMETHYST_BLOCK_BREAK, 1.2, 0.7);
            }
            return let;
        }

        @Override
        public void tick(Mob mob, Values values) {
            List<Mob> squires = squires(mob);
            ServerLevel level = (ServerLevel) mob.level();
            Vec3 middle = mob.getBoundingBox().getCenter();
            if (squires.isEmpty()) {
                if (mob.removeTag(WARDED)) {
                    Fx.burst(level, Fx.COLD.fading(1.4), middle, 24, 0.5, 0);
                    Fx.sound(level, middle, SoundEvents.GLASS_BREAK, 1.8, 0.6);
                    Fx.sound(level, middle, SoundEvents.SKELETON_HURT, 1.8, 0.6);
                }
                return;
            }
            if (mob.addTag(WARDED)) {
                Fx.sound(level, middle, SoundEvents.BEACON_ACTIVATE, 1.2, 0.8);
            }
            for (Mob squire : squires) {
                // Their own stray arrows must not turn them on each other.
                if (mob.getTarget() == squire) {
                    mob.setTarget(null);
                    mob.setLastHurtByMob(null);
                }
                if (squire.getTarget() == mob || squire.getTarget() == null) {
                    squire.setTarget(mob.getTarget());
                    squire.setLastHurtByMob(null);
                }
                if (mob.tickCount % 4 == 0 && squire.level() == level) {
                    Vec3 to = squire.getBoundingBox().getCenter();
                    Fx.line(level, Fx.COLD.dust(0.7), middle, to, 0.6);
                    Fx.dot(
                            level,
                            ParticleTypes.SOUL_FIRE_FLAME,
                            middle.lerp(to, (mob.tickCount % 20) / 20.0));
                }
            }
            // Dust would give away a Phantom one.
            if (mob.tickCount % 4 == 0 && !mob.isInvisible()) {
                double turn = mob.tickCount * 0.06;
                double wide = mob.getBbWidth() / 2 + 0.4;
                Fx.ring(level, Fx.COLD.dust(0.8), middle, wide, 10, turn);
                Fx.ring(level, Fx.COLD.dust(0.8), middle.add(0, 0.7, 0), wide * 0.75, 8, -turn);
            }
        }
    }
}
