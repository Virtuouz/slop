package io.github.virtuouz.slop.mobaffixes.behavior;

import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** The Bone Sovereign: a dead king who shoots, commands a guard and raises bone from the ground. */
final class BoneSovereignMoves extends MoveSet {
    static final double SIZE = 1.2;

    // Old bone, for the ribs and skulls that the cold glow alone wouldn't show.
    static final ParticleOptions BONE =
            new DustParticleOptions(Vec3.fromRGB24(0xD8D0B8).toVector3f(), 1.6F);
    static final ParticleOptions BONE_CHIPS =
            new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BONE_BLOCK.defaultBlockState());

    private static final ResourceLocation WARD = SlopMobAffixes.id("bone_ward");
    private static final ResourceLocation SIGHT = SlopMobAffixes.id("bone_sight");
    private static final double GUARD_PULL = 0.07; // blocks a tick, added each tick

    BoneSovereignMoves() {
        super(
                SIZE,
                new Crowning(),
                List.of(
                        new AimedArrow(),
                        new RoyalGuard(),
                        new ArrowRain(),
                        new SoulLance(),
                        new BonePrison()));
    }

    @Override
    public void tick(Mob mob, Values values) {
        // A sniper has to see far.
        AttributeInstance sight = mob.getAttribute(Attributes.FOLLOW_RANGE);
        if (sight != null && !sight.hasModifier(SIGHT)) {
            sight.addTransientModifier(
                    new AttributeModifier(
                            SIGHT,
                            Math.max(0, values.get("sight_range") - sight.getValue()),
                            AttributeModifier.Operation.ADD_VALUE));
        }
        guard(mob, values);
        super.tick(mob, values);
    }

    /** While a guard of his lives, nothing shot or thrown can harm him. */
    @Override
    protected double ownDamageMultiplier(Mob mob, DamageSource source, Values values) {
        if (!isShot(source) || Summons.of(mob).isEmpty()) {
            return 1;
        }
        double let = values.get("ward_projectile_multiplier");
        if (let < 1) {
            ServerLevel level = (ServerLevel) mob.level();
            Entity missile = source.getDirectEntity();
            Vec3 middle = mob.getBoundingBox().getCenter();
            Vec3 at =
                    missile == null
                            ? middle
                            : middle.add(missile.position().subtract(middle).normalize());
            Fx.burst(level, ParticleTypes.ELECTRIC_SPARK, at, 16, 0.1, 0.25);
            Fx.burst(level, Fx.COLD.fading(1.4), at, 14, 0.25, 0);
            Fx.burst(level, BONE_CHIPS, at, 8, 0.1, 0.1);
            Fx.sound(level, at, SoundEvents.AMETHYST_BLOCK_BREAK, 2, 0.6);
            Fx.sound(level, at, SoundEvents.SHIELD_BLOCK, 1, 1.6);
        }
        return let;
    }

    /** Shot or thrown, which is what a ward is against. */
    static boolean isShot(DamageSource source) {
        return source.is(DamageTypeTags.IS_PROJECTILE)
                || source.getDirectEntity() instanceof Projectile;
    }

    /** Shows the ward and keeps the guards close. */
    private static void guard(Mob mob, Values values) {
        List<Mob> guards = Summons.of(mob);
        // The modifier keeps arrows from pushing him, and remembers that the ward was up.
        AttributeInstance steady = mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
        if (steady == null) {
            return;
        }
        ServerLevel level = (ServerLevel) mob.level();
        Vec3 middle = mob.getBoundingBox().getCenter();
        if (guards.isEmpty()) {
            if (steady.removeModifier(WARD)) {
                Fx.burst(level, Fx.COLD.fading(2), middle, 50, 0.8, 0);
                Fx.burst(level, ParticleTypes.ELECTRIC_SPARK, middle, 40, 0.6, 0.4);
                Fx.sound(level, middle, SoundEvents.GLASS_BREAK, 3, 0.5);
                Fx.sound(level, middle, SoundEvents.SKELETON_HURT, 3, 0.5);
            }
            return;
        }
        if (!steady.hasModifier(WARD)) {
            steady.addTransientModifier(
                    new AttributeModifier(WARD, 1, AttributeModifier.Operation.ADD_VALUE));
            Fx.sound(level, middle, SoundEvents.BEACON_ACTIVATE, 2, 0.6);
        }
        // His own guards' stray arrows must not turn them on each other.
        if (guards.contains(mob.getTarget())) {
            mob.setTarget(null);
        }
        long time = level.getGameTime();
        double leash = values.get("guard_leash");
        for (Mob guard : guards) {
            if (guard.level() != level) {
                continue;
            }
            if (guard.getTarget() == mob || guard.getTarget() == null) {
                guard.setTarget(mob.getTarget());
            }
            Vec3 back = mob.position().subtract(guard.position()).multiply(1, 0, 1);
            if (back.length() > leash) {
                // Their own AI would walk them off, so the thread drags them back.
                Vec3 pull = back.normalize().scale(GUARD_PULL);
                guard.setDeltaMovement(guard.getDeltaMovement().add(pull));
                if (guard.horizontalCollision && guard.onGround()) {
                    guard.getJumpControl().jump();
                }
            }
            if (time % 4 == 0) {
                Vec3 to = guard.getBoundingBox().getCenter();
                Fx.line(level, Fx.COLD.dust(1), middle, to, 0.5);
                Fx.dot(level, ParticleTypes.SOUL_FIRE_FLAME, middle.lerp(to, (time % 20) / 20.0));
            }
        }
        if (time % 4 == 0) {
            double turn = time * 0.06;
            double wide = mob.getBbWidth() / 2 + 0.7;
            Fx.ring(level, Fx.COLD.dust(1.2), middle.add(0, -1, 0), wide * 0.75, 10, turn);
            Fx.ring(level, Fx.COLD.dust(1.2), middle, wide, 14, -turn);
            Fx.ring(level, Fx.COLD.dust(1.2), middle.add(0, 1, 0), wide * 0.75, 10, turn);
            Fx.ring(level, ParticleTypes.ELECTRIC_SPARK, middle.add(0, 0.5, 0), wide, 4, turn * 3);
        }
    }

    /** Where the nocked arrow is in the drawing pose, kept out of walls. */
    private static Vec3 bow(Mob mob) {
        Vec3 eye = mob.getEyePosition();
        Vec3 point = Aim.point(mob, 1, 2, 0);
        Vec3 open = Aim.stop(mob, eye, point);
        return open.equals(point) ? point : eye.lerp(open, 0.8);
    }

    /** Cold motes drawn into something, for every wind-up. */
    private static void gather(Attack attack, Vec3 to, double radius) {
        Fx.gather(attack.level(), ParticleTypes.SOUL_FIRE_FLAME, to, radius, 2);
    }

    /** An arrow that only hits foes, is never saved, and doesn't litter the ground for long. */
    static final class RoyalArrow extends Arrow {
        private final Mob caster;
        private final boolean harmless;
        private final int flightTicks;

        /**
         * @param flightTicks when it vanishes if it hasn't hit anything
         */
        RoyalArrow(Mob caster, Vec3 from, boolean harmless, int flightTicks) {
            super(caster.level(), caster, new ItemStack(Items.ARROW), null);
            this.caster = caster;
            this.harmless = harmless;
            this.flightTicks = flightTicks;
            setPos(from);
        }

        @Override
        protected boolean canHitEntity(Entity entity) {
            return !harmless
                    && entity instanceof LivingEntity living
                    && Foes.isFoe(caster, living)
                    && super.canHitEntity(entity);
        }

        @Override
        public boolean shouldBeSaved() {
            return false;
        }

        @Override
        public void tick() {
            super.tick();
            if (level() instanceof ServerLevel level && !inGround) {
                // Without a trail, a falling arrow is too thin to see.
                Fx.dot(level, Fx.COLD.dust(0.7), position());
            }
            if (!level().isClientSide && (inGround ? inGroundTime > 40 : tickCount > flightTicks)) {
                discard();
            }
        }
    }

    private static final class AimedArrow extends Move {
        private static final int LOCK_TICKS = 6;

        private AimedArrow() {
            super("aimed_arrow", 16);
        }

        @Override
        boolean isBasic() {
            return true;
        }

        @Override
        boolean suits(Mob mob, LivingEntity target, Values values) {
            return mob.distanceTo(target) <= values.get("aimed_arrow_range");
        }

        @Override
        void begin(Attack attack) {
            if (attack.target != null) {
                attack.spot = attack.target.getBoundingBox().getCenter();
            } else {
                attack.spot = bow(attack.mob).add(attack.aim.scale(10));
            }
            attack.mob.playSound(SoundEvents.CROSSBOW_LOADING_START.value(), 1.5F, 0.5F);
        }

        @Override
        boolean facesTarget(Attack attack, int tick) {
            return tick <= attack.windUp - LOCK_TICKS;
        }

        @Override
        void warn(Attack attack, int tick) {
            if (tick <= attack.windUp - LOCK_TICKS && attack.reachable()) {
                attack.spot = attack.target.getBoundingBox().getCenter();
            }
            Vec3 from = bow(attack.mob);
            gather(attack, from, 1.5);
            if (tick == attack.windUp - LOCK_TICKS) {
                attack.mob.playSound(SoundEvents.CROSSBOW_LOADING_END.value(), 2, 0.6F);
            }
            if (tick % 2 == 0) {
                for (Vec3 way : ways(attack, from)) {
                    Vec3 to = from.add(way.scale(from.distanceTo(attack.spot)));
                    Fx.line(
                            attack.level(),
                            Fx.COLD.dust(0.5),
                            from,
                            Aim.stop(attack.mob, from, to),
                            0.7);
                }
            }
        }

        /** The directions of the arrows: one, or a fan of them when enraged. */
        private static Vec3[] ways(Attack attack, Vec3 from) {
            int count =
                    MoveSet.isEnraged(attack.mob) ? Math.max(1, attack.whole("enraged_count")) : 1;
            Vec3 ahead = attack.spot.subtract(from).normalize();
            Vec3[] ways = new Vec3[count];
            for (int i = 0; i < count; i++) {
                ways[i] = Aim.fan(ahead, (i - (count - 1) / 2.0) * attack.get("spread_degrees"));
            }
            return ways;
        }

        @Override
        void strike(Attack attack) {
            Mob mob = attack.mob;
            Vec3 from = bow(mob);
            double speed = Math.max(0.5, attack.get("speed"));
            double distance = from.distanceTo(attack.spot);
            // Arrows fall 0.05 blocks a tick faster every tick. Aim that much high.
            double flight = distance / speed;
            double drop = 0.025 * flight * flight;
            for (Vec3 way : ways(attack, from)) {
                Vec3 to = way.scale(distance).add(0, drop, 0);
                RoyalArrow arrow = new RoyalArrow(mob, from, false, 100);
                arrow.shoot(to.x, to.y, to.z, (float) speed, 0);
                // An arrow's damage is its base damage times its speed.
                arrow.setBaseDamage(attack.get("damage") / speed);
                arrow.setCritArrow(false);
                attack.level().addFreshEntity(arrow);
            }
            Fx.sound(attack.level(), from, SoundEvents.SKELETON_SHOOT, 2, 0.5);
            Fx.sound(attack.level(), from, SoundEvents.TRIDENT_THROW.value(), 1.5, 0.7);
            Fx.burst(attack.level(), ParticleTypes.SOUL_FIRE_FLAME, from, 12, 0.1, 0.08);
            Fx.burst(attack.level(), Fx.COLD.fading(1.5), from, 10, 0.3, 0);
        }
    }

    private static final class RoyalGuard extends Move {
        private RoyalGuard() {
            super("royal_guard", 16);
        }

        @Override
        boolean suits(Mob mob, LivingEntity target, Values values) {
            return Summons.of(mob).size() < values.whole("royal_guard_max");
        }

        @Override
        void begin(Attack attack) {
            attack.mob.playSound(SoundEvents.SOUL_ESCAPE.value(), 3, 0.5F);
            attack.mob.playSound(SoundEvents.WITHER_AMBIENT, 1.5F, 0.6F);
        }

        @Override
        void warn(Attack attack, int tick) {
            ServerLevel level = attack.level();
            Vec3 foot = attack.mob.position().add(0, 0.15, 0);
            if (tick % 3 == 0) {
                double turn = tick * 0.08;
                Fx.ring(level, Fx.COLD.fading(1.5), foot, 3, 28, turn);
                Fx.star(level, Fx.COLD.dust(0.8), foot, 3, 7, 3, 0.7, -turn);
            }
            // Graves stir where the guard may rise.
            Vec3 grave = Fx.around(foot, 2.5, level.getRandom().nextDouble() * Math.PI * 2);
            Fx.burst(level, ParticleTypes.SOUL, grave, 1, 0.2, 0.02);
            Fx.debris(level, grave, 4, 0.3);
            if (tick % 8 == 0) {
                Fx.sound(level, foot, SoundEvents.SOUL_SAND_BREAK, 2, 0.5);
            }
        }

        @Override
        void strike(Attack attack) {
            ServerLevel level = attack.level();
            List<Skeleton> guards =
                    Summons.call(
                            attack.mob,
                            EntityType.SKELETON,
                            attack.whole("count"),
                            attack.whole("max"),
                            guard -> {
                                // Against daylight, and not to be farmed.
                                guard.setItemSlot(
                                        EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
                                guard.setDropChance(EquipmentSlot.HEAD, 0);
                            });
            for (Skeleton guard : guards) {
                Vec3 at = guard.position();
                Fx.column(level, ParticleTypes.SOUL_FIRE_FLAME, at, 2.4, 0.6, 30, 0.02);
                Fx.column(level, BONE_CHIPS, at, 1, 0.8, 20, 0.1);
                Fx.ring(level, Fx.COLD.fading(1.5), at.add(0, 0.15, 0), 0.9, 14, 0);
            }
            Vec3 middle = attack.mob.getBoundingBox().getCenter();
            Fx.sound(level, middle, SoundEvents.SKELETON_CONVERTED_TO_STRAY, 3, 0.6);
            Fx.shockwave(
                    level,
                    ParticleTypes.SOUL_FIRE_FLAME,
                    attack.mob.position().add(0, 0.2, 0),
                    24,
                    0.25);
        }
    }

    /** Arrows fall on a marked circle, a few waves of them. */
    static final class ArrowRain extends Move {
        private static final int LOCK_TICKS = 12;

        private ArrowRain() {
            super("arrow_rain", 16);
        }

        @Override
        boolean suits(Mob mob, LivingEntity target, Values values) {
            double distance = mob.distanceTo(target);
            return distance >= values.get("arrow_rain_min_range")
                    && distance <= values.get("arrow_rain_range");
        }

        @Override
        void begin(Attack attack) {
            attack.spot = Aim.ground(attack.mob, attack.spot);
            attack.mob.playSound(SoundEvents.CROSSBOW_LOADING_START.value(), 2, 0.5F);
        }

        @Override
        void warn(Attack attack, int tick) {
            if (tick <= attack.windUp - LOCK_TICKS && attack.reachable()) {
                attack.spot = Aim.ground(attack.mob, attack.target.position());
            }
            ServerLevel level = attack.level();
            double radius = attack.get("radius");
            Vec3 mark = attack.spot.add(0, 0.15, 0);
            gather(attack, bow(attack.mob).add(0, 0.6, 0), 1.5);
            if (tick % 3 == 0) {
                Fx.ring(level, Fx.COLD.dust(1.3), mark, radius, (int) (radius * 9), tick * 0.05);
                // Closes in as the arrows come.
                double left = 1 - (double) tick / attack.windUp;
                Fx.ring(level, Fx.COLD.dust(0.7), mark, radius * left, 16, -tick * 0.1);
                Fx.burst(level, ParticleTypes.SOUL_FIRE_FLAME, mark.add(0, 4, 0), 4, radius / 3, 0);
            }
            if (tick % 10 == 1) {
                Fx.sound(level, mark, SoundEvents.SOUL_ESCAPE.value(), 2, 0.6);
            }
        }

        @Override
        void strike(Attack attack) {
            Mob mob = attack.mob;
            ServerLevel level = attack.level();
            Vec3 from = bow(mob).add(0, 0.4, 0);
            RandomSource random = mob.getRandom();
            // The volley leaves the bow. It is only for show: what falls on the mark hurts.
            for (int i = 0; i < 7; i++) {
                RoyalArrow arrow = new RoyalArrow(mob, from, true, 14);
                arrow.shoot(
                        (random.nextDouble() - 0.5) * 0.3,
                        1,
                        (random.nextDouble() - 0.5) * 0.3,
                        1.8F,
                        0);
                level.addFreshEntity(arrow);
            }
            Fx.sound(level, from, SoundEvents.SKELETON_SHOOT, 3, 0.5);
            Fx.sound(level, from, SoundEvents.ARROW_SHOOT, 3, 0.5);
            Fx.burst(level, ParticleTypes.SOUL_FIRE_FLAME, from.add(0, 0.8, 0), 20, 0.2, 0.1);
            Spells.cast(
                    mob,
                    new Downpour(
                            mob,
                            attack.spot,
                            attack.get("radius"),
                            attack.get("damage"),
                            attack.whole("waves"),
                            1,
                            true));
        }

        /** The waves that fall on a marked circle. Also the skeleton's lesser rain. */
        static final class Downpour implements Spells.Spell {
            private static final int WAVE_TICKS = 10; // no shorter than a victim's hurt time
            private static final int FALL_TICKS = 6;
            private static final double HEIGHT = 9;
            // Anything this close over a head shelters it. Higher ceilings have room for arrows.
            private static final double ROOF = 3;

            private final Mob caster;
            private final ServerLevel level;
            private final Vec3 center;
            private final double radius;
            private final double damage;
            private final int waves;
            private final double size;
            private final boolean isHit;
            private int age;

            /**
             * @param size how large its particles are and how loud it is, 1 for the boss
             * @param isHit whether a wave sets off the mob's hit keywords
             */
            Downpour(
                    Mob caster,
                    Vec3 center,
                    double radius,
                    double damage,
                    int waves,
                    double size,
                    boolean isHit) {
                this.caster = caster;
                this.level = (ServerLevel) caster.level();
                this.center = center;
                this.radius = radius;
                this.damage = damage;
                this.waves = waves;
                this.size = size;
                this.isHit = isHit;
            }

            @Override
            public boolean tick() {
                age++;
                Vec3 mark = center.add(0, 0.15, 0);
                if (age % 3 == 0) {
                    Fx.ring(level, Fx.COLD.dust(1.3 * size), mark, radius, (int) (radius * 8), 0);
                }
                int wave = age / WAVE_TICKS;
                if (age % WAVE_TICKS == WAVE_TICKS - FALL_TICKS && wave < waves) {
                    loose();
                }
                if (age % WAVE_TICKS == 0) {
                    land();
                }
                return age < waves * WAVE_TICKS;
            }

            private void loose() {
                RandomSource random = caster.getRandom();
                for (int i = 0; i < (int) (radius * 4); i++) {
                    Vec3 under =
                            Fx.around(
                                    center,
                                    radius * Math.sqrt(random.nextDouble()),
                                    random.nextDouble() * Math.PI * 2);
                    // Below a roof, if there is one.
                    Vec3 low = under.add(0, 0.5, 0);
                    Vec3 top = Aim.stop(caster, low, under.add(0, HEIGHT, 0)).subtract(0, 0.2, 0);
                    RoyalArrow arrow = new RoyalArrow(caster, top, true, 30);
                    arrow.shoot(0, -1, 0, 1.5F, 3);
                    level.addFreshEntity(arrow);
                }
                Fx.sound(level, center, SoundEvents.ARROW_SHOOT, 2 * size, 0.6);
            }

            private void land() {
                Fx.sound(level, center, SoundEvents.ARROW_HIT, 2.5 * size, 0.5);
                Fx.burst(
                        level,
                        ParticleTypes.SOUL,
                        center.add(0, 0.4, 0),
                        (int) (10 * size),
                        radius / 2.5,
                        0.02);
                Fx.burst(
                        level,
                        Fx.COLD.fading(1.5 * size),
                        center.add(0, 0.6, 0),
                        (int) (20 * size),
                        radius / 2.5,
                        0);
                Fx.debris(level, center, (int) (25 * size), radius / 2.5);
                for (LivingEntity victim : Foes.within(caster, center, radius, 3)) {
                    Vec3 head = victim.getEyePosition();
                    if (Aim.stop(caster, head, head.add(0, ROOF, 0)).y >= head.y + ROOF - 0.01) {
                        Foes.hurt(caster, victim, damage, isHit);
                    }
                }
            }
        }
    }

    /**
     * A sniper's shot: a thin line follows the target, visibly locks, and then one ray pierces
     * everything along it. Any block in the way stops it.
     */
    private static final class SoulLance extends Move {
        private SoulLance() {
            super("soul_lance", 18);
        }

        @Override
        boolean suits(Mob mob, LivingEntity target, Values values) {
            double distance = mob.distanceTo(target);
            return distance >= values.get("soul_lance_min_range")
                    && distance <= values.get("soul_lance_range");
        }

        private static int lockTick(Attack attack) {
            return Math.max(0, attack.windUp - attack.ticks("lock_seconds"));
        }

        /** Where the ray ends from here: a little past its range, or at the first block. */
        private static Vec3 end(Attack attack, Vec3 from) {
            Vec3 far = from.add(attack.aim.scale(attack.get("range") * 1.25));
            return Aim.stop(attack.mob, from, far);
        }

        @Override
        void begin(Attack attack) {
            attack.spot = bow(attack.mob); // where the shot will leave from
            attack.mob.playSound(SoundEvents.WARDEN_SONIC_CHARGE, 2, 1.2F);
            attack.mob.playSound(SoundEvents.CROSSBOW_LOADING_START.value(), 2, 0.5F);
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
            gather(attack, from, 1.5);
            if (tick < lock) {
                if (tick % 2 == 0) {
                    Fx.line(level, Fx.COLD.dust(0.5), from, to, 0.6);
                }
                return;
            }
            if (tick == lock) {
                // The moment to get out of the line: a flash and two sharp sounds.
                Fx.sound(level, from, SoundEvents.CROSSBOW_LOADING_END.value(), 3, 0.6);
                Fx.sound(level, to, SoundEvents.AMETHYST_BLOCK_HIT, 3, 1.6);
                Fx.burst(level, ParticleTypes.END_ROD, from, 8, 0.05, 0.08);
                Fx.burst(level, ParticleTypes.ELECTRIC_SPARK, to, 20, 0.2, 0.3);
            }
            if (tick % 2 == 0) {
                Fx.line(level, ParticleTypes.ELECTRIC_SPARK, from, to, 0.5);
                Fx.line(level, Fx.COLD.dust(1), from, to, 0.5);
            }
        }

        @Override
        void strike(Attack attack) {
            Mob mob = attack.mob;
            ServerLevel level = attack.level();
            Vec3 from = attack.spot;
            Vec3 to = end(attack, from);
            Fx.line(level, ParticleTypes.SOUL_FIRE_FLAME, from, to, 0.25);
            Fx.line(level, ParticleTypes.END_ROD, from, to, 1.2);
            Fx.helix(level, Fx.COLD.fading(1), from, to, 0.35, 0.8, 2, 0);
            Fx.burst(level, ParticleTypes.SNOWFLAKE, to, 30, 0.1, 0.2);
            Fx.burst(level, ParticleTypes.SCULK_SOUL, to, 8, 0.2, 0.05);
            Fx.burst(level, ParticleTypes.SOUL_FIRE_FLAME, from, 20, 0.1, 0.15);
            Fx.sound(level, from, SoundEvents.WARDEN_SONIC_BOOM, 3, 1.6);
            Fx.sound(level, to, SoundEvents.GLASS_BREAK, 2, 0.5);

            double width = attack.get("width") / 2;
            for (LivingEntity victim : Foes.in(mob, new AABB(from, to).inflate(width + 1))) {
                AABB box = victim.getBoundingBox().inflate(width);
                if ((box.contains(from) || box.clip(from, to).isPresent())
                        && Foes.hurt(mob, victim, attack.get("damage"), true)) {
                    Effects.give(
                            victim,
                            MobEffects.MOVEMENT_SLOWDOWN,
                            attack.ticks("slow_seconds"),
                            attack.whole("slow_level"),
                            mob);
                    if (victim.canFreeze()) {
                        // The frosted screen, without the freezing damage of powder snow.
                        victim.setTicksFrozen(victim.getTicksRequiredToFreeze() - 1);
                    }
                }
            }
        }
    }

    /**
     * For whoever gets close: a ring of ribs bursts around them with a gap in it, and the king
     * steps back out of reach. Those on the ring are hurt, those inside are slowed and held in
     * until it snaps shut.
     */
    private static final class BonePrison extends Move {
        private static final int LOCK_TICKS = 12;
        private static final double BAND = 0.6;

        private BonePrison() {
            super("bone_prison", 16);
        }

        @Override
        boolean suits(Mob mob, LivingEntity target, Values values) {
            return mob.distanceTo(target) <= values.get("bone_prison_trigger_range");
        }

        @Override
        void begin(Attack attack) {
            attack.spot = Aim.ground(attack.mob, attack.spot);
            // Where the gap will be. Any side, so it has to be looked for.
            double angle = attack.mob.getRandom().nextDouble() * Math.PI * 2;
            attack.aim = new Vec3(Math.cos(angle), 0, Math.sin(angle));
            if (MoveSet.isEnraged(attack.mob)) {
                attack.hurt.add(attack.mob); // so the gap stays as marked, even if it heals
            }
            attack.mob.playSound(SoundEvents.SKELETON_AMBIENT, 2, 0.5F);
        }

        @Override
        void warn(Attack attack, int tick) {
            if (tick <= attack.windUp - LOCK_TICKS && attack.reachable()) {
                attack.spot = Aim.ground(attack.mob, attack.target.position());
            }
            ServerLevel level = attack.level();
            double radius = attack.get("radius");
            Vec3 mark = attack.spot.add(0, 0.15, 0);
            gather(attack, Aim.point(attack.mob, 0.8, 0.3, 0.5), 1.2);
            if (tick % 3 == 0) {
                int points = (int) (radius * 12);
                for (int i = 0; i < points; i++) {
                    double angle = Math.PI * 2 * i / points;
                    if (!inGap(angle, attack.aim, gapDegrees(attack))) {
                        Fx.dot(level, BONE, Fx.around(mark, radius, angle));
                        if (i % 2 == 0) {
                            Fx.dot(level, Fx.COLD.dust(1), Fx.around(mark, radius - BAND, angle));
                        }
                    }
                }
            }
            double angle = level.getRandom().nextDouble() * Math.PI * 2;
            if (!inGap(angle, attack.aim, gapDegrees(attack))) {
                Fx.debris(level, Fx.around(attack.spot, radius, angle), 6, 0.2);
            }
            if (tick % 7 == 1) {
                Fx.sound(level, mark, SoundEvents.BONE_BLOCK_BREAK, 2, 0.5);
            }
        }

        /** Enraged, the way out is narrower. */
        private static double gapDegrees(Attack attack) {
            return attack.get(
                    attack.hurt.contains(attack.mob) ? "enraged_gap_degrees" : "gap_degrees");
        }

        private static boolean inGap(double angle, Vec3 gap, double degrees) {
            double off = Mth.wrapDegrees(Math.toDegrees(angle - Math.atan2(gap.z, gap.x)));
            return Math.abs(off) < degrees / 2;
        }

        @Override
        void strike(Attack attack) {
            Mob mob = attack.mob;
            ServerLevel level = attack.level();
            Cage cage = new Cage(attack);
            double radius = attack.get("radius");
            for (LivingEntity victim : Foes.within(mob, attack.spot, radius + BAND, 2.5)) {
                Vec3 off = victim.position().subtract(attack.spot);
                double distance = off.horizontalDistance();
                if (distance >= radius - BAND) {
                    if (inGap(Math.atan2(off.z, off.x), attack.aim, gapDegrees(attack))) {
                        continue;
                    }
                    Foes.hurt(mob, victim, attack.get("damage"), true);
                }
                cage.trap(victim);
            }
            cage.draw(radius, 1);
            for (int i = 0; i < 12; i++) {
                double angle = Math.PI * 2 * i / 12;
                if (!inGap(angle, attack.aim, gapDegrees(attack))) {
                    Fx.column(
                            level,
                            BONE_CHIPS,
                            Fx.around(attack.spot, radius, angle),
                            2,
                            0.3,
                            12,
                            0.2);
                }
            }
            Fx.burst(level, ParticleTypes.SOUL, attack.spot.add(0, 0.5, 0), 20, radius / 2, 0.04);
            Fx.sound(level, attack.spot, SoundEvents.BONE_BLOCK_PLACE, 3, 0.5);
            Fx.sound(level, attack.spot, SoundEvents.SKELETON_HORSE_DEATH, 2, 0.5);
            Fx.sound(level, attack.spot, SoundEvents.EVOKER_FANGS_ATTACK, 3, 0.6);
            Spells.cast(mob, cage);
            stepBack(attack);
        }

        /**
         * Away from the attacker to open ground: as far as fits, never through a wall or over a
         * drop.
         */
        private static void stepBack(Attack attack) {
            Mob mob = attack.mob;
            ServerLevel level = attack.level();
            Vec3 from = mob.position();
            Vec3 away = from.subtract(attack.spot).multiply(1, 0, 1).normalize();
            if (away.lengthSqr() < 0.5) {
                away = Vec3.directionFromRotation(0, mob.getYRot()).reverse();
            }
            for (double distance = attack.get("step_back"); distance >= 2; distance--) {
                for (int turn : new int[] {0, 35, -35, 70, -70}) {
                    Vec3 to = landing(mob, from.add(Aim.fan(away, turn).scale(distance)));
                    if (to == null) {
                        continue;
                    }
                    Fx.column(level, ParticleTypes.SOUL, from, 2.4, 0.7, 14, 0.02);
                    Fx.column(level, Fx.COLD.fading(1.8), from, 2.4, 0.7, 30, 0);
                    Fx.line(level, ParticleTypes.SOUL_FIRE_FLAME, from, to, 0.4);
                    mob.teleportTo(to.x, to.y, to.z);
                    mob.getNavigation().stop();
                    Fx.column(level, ParticleTypes.LARGE_SMOKE, to, 1.5, 0.6, 12, 0.02);
                    Fx.sound(level, to, SoundEvents.SOUL_ESCAPE.value(), 3, 0.8);
                    Fx.sound(level, to, SoundEvents.PHANTOM_FLAP, 2, 0.5);
                    return;
                }
            }
        }

        /** Where it would stand near this spot, or null if it can't or may not. */
        @Nullable
        private static Vec3 landing(Mob mob, Vec3 spot) {
            Vec3 ground = Aim.ground(mob, spot);
            // No ground found, or a step too high or low.
            if (Math.abs(ground.y - mob.getY()) > 1.6
                    || mob.level()
                            .noCollision(new AABB(ground, ground).inflate(0.1).move(0, -0.2, 0))) {
                return null;
            }
            AABB body = mob.getBoundingBox().move(ground.subtract(mob.position()));
            Vec3 up = new Vec3(0, 1.5, 0);
            boolean open =
                    mob.level().noCollision(mob, body)
                            && !mob.level().containsAnyLiquid(body.move(0, -0.5, 0))
                            && Aim.stop(mob, mob.position().add(up), ground.add(up))
                                    .equals(ground.add(up));
            return open ? ground : null;
        }

        private static final class Cage implements Spells.Spell {
            private static final int RISE_TICKS = 4;
            private static final int SNAP_TICKS = 5;

            private final Mob caster;
            private final ServerLevel level;
            private final Vec3 center;
            private final Vec3 gap;
            private final double gapDegrees;
            private final double radius;
            private final double damage;
            private final int life;
            private final int slowLevel;
            private final Set<LivingEntity> trapped = new HashSet<>();
            private int age;

            private Cage(Attack attack) {
                caster = attack.mob;
                level = attack.level();
                center = attack.spot;
                gap = attack.aim;
                gapDegrees = gapDegrees(attack);
                radius = attack.get("radius");
                damage = attack.get("collapse_damage");
                life = Math.max(SNAP_TICKS + 1, attack.ticks("seconds"));
                slowLevel = attack.whole("slow_level");
            }

            private void trap(LivingEntity victim) {
                trapped.add(victim);
                Effects.give(victim, MobEffects.MOVEMENT_SLOWDOWN, life - age, slowLevel, caster);
            }

            /** Ribs that lean inward at the top. */
            private void draw(double at, double height) {
                int ribs = (int) (radius * 5);
                for (int i = 0; i < ribs; i++) {
                    double angle = Math.PI * 2 * i / ribs;
                    if (inGap(angle, gap, gapDegrees)) {
                        continue;
                    }
                    for (int step = 0; step <= 6; step++) {
                        double up = step / 6.0;
                        Vec3 point =
                                Fx.around(center, at * (1 - 0.4 * up * up * up), angle)
                                        .add(0, up * 2.4 * height + 0.1, 0);
                        Fx.dot(level, step == 6 ? Fx.COLD.dust(1.2) : BONE, point);
                    }
                }
            }

            @Override
            public boolean tick() {
                age++;
                int left = life - age;
                if (left > SNAP_TICKS) {
                    hold();
                    if (age % 3 == 0) {
                        draw(radius, Math.min(1, (double) age / RISE_TICKS));
                    }
                    if (age % 3 == 0) {
                        Fx.burst(
                                level,
                                ParticleTypes.SOUL,
                                center.add(0, 0.2, 0),
                                2,
                                radius / 2.5,
                                0.02);
                    }
                    if (left == SNAP_TICKS + 15) {
                        Fx.sound(level, center, SoundEvents.SKELETON_HURT, 3, 0.5);
                        Fx.sound(level, center, SoundEvents.WARDEN_TENDRIL_CLICKS, 3, 0.5);
                    }
                } else if (left > 0) {
                    draw(radius * left / SNAP_TICKS, 1);
                } else {
                    snap();
                }
                return left > 0;
            }

            /** The ribs don't let anyone pass, except through the gap. */
            private void hold() {
                for (LivingEntity foe : Foes.within(caster, center, radius - BAND, 2.5)) {
                    if (!trapped.contains(foe)) {
                        trap(foe);
                    }
                }
                trapped.removeIf(victim -> {
                    Vec3 off = victim.position().subtract(center);
                    double distance = off.horizontalDistance();
                    if (!Effects.canAffect(victim)
                            || victim.level() != level
                            || distance > radius + BAND) {
                        return true;
                    }
                    if (distance > radius - BAND
                            && !inGap(Math.atan2(off.z, off.x), gap, gapDegrees)) {
                        Vec3 in = off.multiply(-1, 0, -1).normalize().scale(0.2);
                        victim.setDeltaMovement(in.x, victim.getDeltaMovement().y, in.z);
                        victim.hurtMarked = true;
                    }
                    return false;
                });
            }

            private void snap() {
                for (LivingEntity victim : Foes.within(caster, center, radius, 2.5)) {
                    Foes.hurt(caster, victim, damage, true);
                }
                Vec3 middle = center.add(0, 1, 0);
                Fx.column(level, BONE_CHIPS, center, 2.4, 1.2, 60, 0.3);
                Fx.burst(level, ParticleTypes.SCULK_SOUL, middle, 12, 0.5, 0.06);
                Fx.burst(level, Fx.COLD.fading(2), middle, 30, 0.7, 0);
                Fx.shockwave(level, ParticleTypes.SOUL_FIRE_FLAME, center.add(0, 0.2, 0), 20, 0.2);
                Fx.sound(level, center, SoundEvents.BONE_BLOCK_BREAK, 3, 0.5);
                Fx.sound(level, center, SoundEvents.SKELETON_DEATH, 3, 0.5);
            }
        }
    }

    /** The enrage: a king's scream, and souls torn from the ground around it. */
    private static final class Crowning extends Enrage {
        private Crowning() {
            super(Fx.COLD, SoundEvents.SKELETON_HORSE_DEATH, 0.5, 16);
        }

        @Override
        void warn(Attack attack, int tick) {
            super.warn(attack, tick);
            Vec3 crown = attack.mob.position().add(0, attack.mob.getBbHeight() + 0.5, 0);
            Fx.gather(attack.level(), ParticleTypes.SOUL_FIRE_FLAME, crown, 2, 4);
            if (tick == 1) {
                attack.mob.playSound(SoundEvents.SOUL_ESCAPE.value(), 3, 0.5F);
            }
        }

        @Override
        void strike(Attack attack) {
            super.strike(attack);
            ServerLevel level = attack.level();
            Vec3 foot = attack.mob.position();
            Fx.sound(level, foot, SoundEvents.WITHER_SPAWN, 1, 1.4);
            for (int i = 0; i < 10; i++) {
                Vec3 at = Fx.around(foot, 3, Math.PI * 2 * i / 10);
                Fx.column(level, ParticleTypes.SOUL_FIRE_FLAME, at, 2.5, 0.2, 12, 0.02);
                Fx.column(level, ParticleTypes.SOUL, at, 2, 0.3, 3, 0.02);
            }
        }
    }
}
