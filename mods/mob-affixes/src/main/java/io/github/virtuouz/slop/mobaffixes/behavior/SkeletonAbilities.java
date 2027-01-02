package io.github.virtuouz.slop.mobaffixes.behavior;

import io.github.virtuouz.slop.core.api.combat.BossBlows;
import io.github.virtuouz.slop.mobaffixes.keyword.Keyword;
import io.github.virtuouz.slop.mobaffixes.miniboss.BossPoses;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.MobLooks;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * The skeleton's lesser abilities (#16): a student of magic who is losing his flesh to it. At Iron
 * he enchants his arrows and can't quite control it, at Diamond he casts without the bow and pays
 * for each spell with what is left of him. See {@link Ability} for how to add one.
 */
final class SkeletonAbilities {
    private SkeletonAbilities() {}

    static List<Ability> list() {
        return List.of(
                Ability.active(Tier.IRON, "skeleton", new RuneArrow(), 1.6, 10)
                        .value("damage", 5)
                        .value("min_range", 4)
                        .value("range", 20)
                        .value("lock_seconds", 0.5)
                        .value("speed", 1.4)
                        .build(),
                Ability.passive(Tier.IRON, "skeleton", UnsteadyMagic.ID, new UnsteadyMagic())
                        .value("arrow_damage_multiplier", 1.2)
                        .value("backfire_damage_multiplier", 1.5)
                        .value("stagger_seconds", 1.5)
                        .value("cooldown_seconds", 6)
                        .build(),
                Ability.active(Tier.DIAMOND, "skeleton", new RuneCircle(), 1.5, 12)
                        .value("damage", 5)
                        .value("range", 16)
                        .value("radius", 3.5)
                        .value("gap_degrees", 80)
                        .value("close_seconds", 2)
                        .build(),
                Ability.passive(Tier.DIAMOND, "skeleton", FleshPrice.ID, new FleshPrice())
                        .value("health_cost", 0.08)
                        .value("speed_bonus", 0.1)
                        .value("damage_bonus", 0.06)
                        .value("max_stacks", 4)
                        // It would grow back faster than he spends it.
                        .clashes("regenerating")
                        .build());
    }

    private static boolean isDrawingBow(Mob mob) {
        return mob.isUsingItem() && mob.getUseItem().is(Items.BOW);
    }

    /** A rune drifting in to a point, as at an enchanting table. */
    private static void rune(ServerLevel level, Vec3 to, double radius) {
        Vec3 from = Vec3.ZERO.offsetRandom(level.getRandom(), 2).normalize().scale(radius);
        Fx.fling(level, ParticleTypes.ENCHANT, to, from);
    }

    /**
     * An arrow that hangs over his head, gathers runes and then flies at where its target stood
     * when it locked.
     */
    private static final class RuneArrow extends Move {
        // When the arrow leaves the bow and stays in the air.
        private static final int LOOSE_TICK = 10;

        private RuneArrow() {
            super("rune_arrow", 10);
        }

        @Override
        boolean suits(Mob mob, LivingEntity target, Values values) {
            double distance = AreaAttacks.gap(mob, target);
            return distance >= values.get("rune_arrow_min_range")
                    && distance <= values.get("rune_arrow_range");
        }

        private static int lockTick(Attack attack) {
            return Math.max(0, attack.windUp - attack.ticks("lock_seconds"));
        }

        /** Where the arrow hangs, kept under a ceiling. */
        private static Vec3 hang(Mob mob) {
            return Aim.stop(
                    mob, mob.getEyePosition(), mob.position().add(0, mob.getBbHeight() + 0.7, 0));
        }

        @Override
        void begin(Attack attack) {
            Mob mob = attack.mob;
            // Without a target, such as from the command, it flies ahead.
            attack.spot =
                    attack.target == null
                            ? mob.getEyePosition().add(attack.aim.scale(8))
                            : attack.target.getBoundingBox().getCenter();
            mob.stopUsingItem();
            mob.setAggressive(true);
            for (InteractionHand hand : InteractionHand.values()) {
                if (mob.getItemInHand(hand).is(Items.BOW)) {
                    mob.startUsingItem(hand);
                    break;
                }
            }
            mob.playSound(SoundEvents.CROSSBOW_LOADING_START.value(), 1.2F, 0.7F);
            mob.playSound(SoundEvents.ENCHANTMENT_TABLE_USE, 1.2F, 0.7F);
        }

        @Override
        void warn(Attack attack, int tick) {
            ServerLevel level = attack.level();
            Mob mob = attack.mob;
            int lock = lockTick(attack);
            if (tick <= lock && attack.reachable()) {
                attack.spot = attack.target.getBoundingBox().getCenter();
            }
            Vec3 hang = hang(mob);
            rune(level, hang, 1.4);
            rune(level, hang, 1.4);
            if (tick < LOOSE_TICK) {
                return;
            }
            if (tick == LOOSE_TICK) {
                mob.stopUsingItem();
                Fx.sound(level, hang, SoundEvents.SKELETON_SHOOT, 1, 1.4);
                Fx.sound(level, hang, SoundEvents.AMETHYST_BLOCK_CHIME, 2, 0.6);
            }
            if (tick == lock) {
                // The moment to step off the mark.
                Fx.sound(level, hang, SoundEvents.AMETHYST_BLOCK_HIT, 2.5, 1.8);
                Fx.sound(level, attack.spot, SoundEvents.CROSSBOW_LOADING_END.value(), 2, 1.2);
                Fx.burst(level, ParticleTypes.ELECTRIC_SPARK, hang, 14, 0.1, 0.3);
            }
            if (tick % 2 == 0 || tick == lock) {
                Vec3 way = attack.spot.subtract(hang).normalize();
                Vec3 tail = hang.subtract(way.scale(0.55));
                Vec3 head = hang.add(way.scale(0.55));
                Fx.line(level, Fx.COLD.dust(0.8), tail, head, 0.12);
                Fx.dot(level, ParticleTypes.END_ROD, head);
                Vec3 across = Fx.side(way).scale(0.2);
                Fx.line(level, Fx.COLD.dust(0.6), tail.add(across), tail.subtract(across), 0.1);
                Vec3 mark = Aim.ground(mob, attack.spot).add(0, 0.15, 0);
                Fx.ring(level, Fx.COLD.dust(tick >= lock ? 1.2 : 0.7), mark, 0.7, 14, tick * 0.1);
                if (tick % 4 == 0 || tick >= lock) {
                    Fx.line(level, Fx.COLD.dust(0.4), head, attack.spot, 0.7);
                }
            }
        }

        @Override
        void strike(Attack attack) {
            Mob mob = attack.mob;
            Vec3 from = hang(mob);
            Vec3 way = attack.spot.subtract(from).normalize();
            double speed = Math.max(0.2, attack.get("speed"));
            Flight flight = new Flight(mob, from, way.scale(speed), attack.get("damage"));
            flight.life = (int) Math.ceil(attack.get("range") * 1.5 / speed);
            flight.launch();
            Fx.sound(attack.level(), from, SoundEvents.TRIDENT_THROW.value(), 1.5, 1.2);
        }

        @Override
        void end(Attack attack) {
            attack.mob.stopUsingItem();
            // Its bow goal doesn't raise it again by itself.
            attack.mob.setAggressive(attack.mob.getTarget() != null);
        }

        private static final class Flight extends Bolt {
            private final double damage;

            private Flight(Mob caster, Vec3 from, Vec3 velocity, double damage) {
                super(caster, from, velocity);
                this.damage = damage;
            }

            @Override
            protected void trail(Vec3 from, Vec3 to) {
                Fx.line(level, Fx.COLD.dust(0.9), from, to, 0.25);
                Fx.dot(level, ParticleTypes.END_ROD, to);
                Fx.dot(level, ParticleTypes.CRIT, from);
            }

            @Override
            protected void hit(LivingEntity victim) {
                Foes.hurt(caster, victim, damage, true);
                fade();
            }

            @Override
            protected void fade() {
                Fx.burst(level, Fx.COLD.fading(1), position, 8, 0.2, 0);
                Fx.sound(level, position, SoundEvents.AMETHYST_BLOCK_BREAK, 1.5, 0.8);
            }
        }
    }

    /**
     * He enchants every arrow he draws, and it hurts more. A hit while he draws sets it off in his
     * hands: the shot is lost, the hit hurts him more and he staggers.
     */
    static final class UnsteadyMagic implements Behavior {
        static final String ID = "unsteady_magic";
        private static final String BACKFIRE = ID + ".backfire";
        // How long its look takes to show the backfire.
        private static final int BACKFIRE_POSE_TICKS = 30;

        private static boolean backfires(Mob mob, DamageSource source) {
            return isDrawingBow(mob)
                    && Cooldowns.ready(mob, BACKFIRE)
                    && source.getEntity() instanceof LivingEntity attacker
                    && Foes.isFoe(mob, attacker);
        }

        @Override
        public double outgoingDamageMultiplier(
                Mob mob, LivingEntity victim, DamageSource source, Values values) {
            return source.getDirectEntity() instanceof AbstractArrow
                    ? values.get("arrow_damage_multiplier")
                    : 1;
        }

        @Override
        public double incomingDamageMultiplier(Mob mob, DamageSource source, Values values) {
            return backfires(mob, source) ? values.get("backfire_damage_multiplier") : 1;
        }

        @Override
        public void onHurt(Mob mob, DamageSource source, float damage, Values values) {
            if (damage <= 0 || !backfires(mob, source)) {
                return;
            }
            Cooldowns.start(mob, BACKFIRE, values.ticks("cooldown_seconds"));
            mob.stopUsingItem();
            AbilityMoves.hold(mob, values.ticks("stagger_seconds"));
            ServerLevel level = (ServerLevel) mob.level();
            // After the hold, which stops whatever he showed before.
            int pose = BossPoses.play(mob, ID, BACKFIRE_POSE_TICKS);
            Delayed.run(level, BACKFIRE_POSE_TICKS, () -> BossPoses.stop(mob, pose));
            Vec3 hands = hands(mob);
            Fx.burst(level, ParticleTypes.ENCHANTED_HIT, hands, 30, 0.2, 0.5);
            Fx.burst(level, ParticleTypes.ELECTRIC_SPARK, hands, 20, 0.2, 0.4);
            Fx.burst(level, Fx.COLD.fading(1.6), hands, 20, 0.4, 0);
            Fx.burst(level, ParticleTypes.LARGE_SMOKE, hands, 8, 0.2, 0.02);
            Fx.sound(level, hands, SoundEvents.GLASS_BREAK, 1.5, 0.7);
            Fx.sound(level, hands, SoundEvents.FIREWORK_ROCKET_BLAST, 1.5, 0.8);
            Fx.sound(level, hands, SoundEvents.SKELETON_HURT, 1.2, 0.6);
        }

        @Override
        public void tick(Mob mob, Values values) {
            // No glow while it can't backfire, so that the runes mean: hit him now.
            if (!isDrawingBow(mob) || !Cooldowns.ready(mob, BACKFIRE)) {
                return;
            }
            ServerLevel level = (ServerLevel) mob.level();
            Vec3 hands = hands(mob);
            rune(level, hands, 1);
            rune(level, hands, 1);
            if (mob.getTicksUsingItem() % 3 == 0) {
                Fx.burst(level, Fx.COLD.dust(0.7), hands, 3, 0.2, 0);
            }
            if (mob.getTicksUsingItem() == 2) {
                Fx.sound(level, hands, SoundEvents.AMETHYST_BLOCK_CHIME, 1.2, 1.4);
            }
        }

        private static Vec3 hands(Mob mob) {
            Vec3 front = Vec3.directionFromRotation(0, mob.getYHeadRot());
            return mob.position()
                    .add(front.scale(mob.getBbWidth() / 2 + 0.3))
                    .add(0, mob.getBbHeight() * 0.72, 0);
        }
    }

    /**
     * A ring of bone shards and runes around a marked place, with one side open, that closes in on
     * its middle. He casts it with empty hands.
     */
    private static final class RuneCircle extends Move {
        private static final int LOCK_TICKS = 12;
        private static final int GAP_TRIES = 12;

        private RuneCircle() {
            super("rune_circle", 14);
        }

        @Override
        boolean suits(Mob mob, LivingEntity target, Values values) {
            return AreaAttacks.gap(mob, target) <= values.get("rune_circle_range");
        }

        @Override
        void begin(Attack attack) {
            Vec3 at =
                    attack.target == null
                            ? attack.mob.position().add(attack.aim.scale(6))
                            : attack.spot;
            attack.spot = Aim.ground(attack.mob, at);
            // The bow hangs at his side: this needs none.
            attack.mob.stopUsingItem();
            attack.mob.setAggressive(false);
            attack.mob.playSound(SoundEvents.ENCHANTMENT_TABLE_USE, 1.5F, 0.5F);
            attack.mob.playSound(SoundEvents.SOUL_ESCAPE.value(), 1.5F, 0.8F);
        }

        @Override
        void warn(Attack attack, int tick) {
            if (tick <= attack.windUp - LOCK_TICKS && attack.reachable()) {
                attack.spot = Aim.ground(attack.mob, attack.target.position());
            }
            // The gap is chosen for where the ring holds still, so that it doesn't face a wall.
            if (tick == 1 || tick == attack.windUp - LOCK_TICKS) {
                openGap(attack, tick == 1);
            }
            Mob mob = attack.mob;
            ServerLevel level = attack.level();
            double radius = attack.get("radius");
            // A circle of runes turns over his head while he casts.
            Vec3 crown = mob.position().add(0, mob.getBbHeight() + 0.5, 0);
            rune(level, crown, 1.2);
            if (tick % 3 == 0) {
                Fx.ring(level, Fx.COLD.dust(0.7), crown, 0.6, 10, tick * 0.2);
                draw(level, attack.spot, attack.aim, attack.get("gap_degrees"), radius, tick);
                if (tick > attack.windUp - LOCK_TICKS) {
                    Fx.ring(level, Fx.COLD.dust(0.5), attack.spot.add(0, 0.15, 0), 0.4, 6, 0);
                }
            }
            for (int i = 0; i < 2; i++) {
                double angle = level.getRandom().nextDouble() * Math.PI * 2;
                if (!inGap(angle, attack.aim, attack.get("gap_degrees"))) {
                    rune(level, Fx.around(attack.spot.add(0, 1, 0), radius, angle), 0.8);
                }
            }
            if (tick % 8 == 1) {
                Fx.sound(
                        level, attack.spot, SoundEvents.AMETHYST_BLOCK_CHIME, 2, 0.5 + tick * 0.02);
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

        private static boolean inGap(double angle, Vec3 gap, double degrees) {
            double off = Math.toDegrees(angle - Math.atan2(gap.z, gap.x)) % 360;
            return Math.abs((off + 540) % 360 - 180) < degrees / 2;
        }

        /** Upright shards of bone, each with a rune's glow over it. */
        private static void draw(
                ServerLevel level, Vec3 middle, Vec3 gap, double degrees, double radius, int age) {
            // Not a constant: nothing made of particles may be made while abilities are listed.
            ParticleOptions bone =
                    new DustParticleOptions(Vec3.fromRGB24(0xD8D0B8).toVector3f(), 1.1F);
            int count = Math.max(6, (int) (radius * 7));
            for (int i = 0; i < count; i++) {
                double angle = Math.PI * 2 * i / count + age * 0.01;
                if (inGap(angle, gap, degrees)) {
                    continue;
                }
                Vec3 foot = Fx.around(middle, radius, angle);
                Fx.dot(level, bone, foot.add(0, 0.5, 0));
                Fx.dot(level, bone, foot.add(0, 0.8, 0));
                Fx.dot(level, bone, foot.add(0, 1.1, 0));
                Fx.dot(level, Fx.COLD.dust(0.9), foot.add(0, 1.45, 0));
            }
        }

        @Override
        void strike(Attack attack) {
            Mob mob = attack.mob;
            mob.swing(InteractionHand.MAIN_HAND);
            FleshPrice.pay(mob);
            Fx.sound(attack.level(), attack.spot, SoundEvents.EVOKER_CAST_SPELL, 1.5, 1.5);
            Fx.sound(attack.level(), attack.spot, SoundEvents.BONE_BLOCK_BREAK, 1.8, 0.6);
            Spells.cast(mob, new Closing(attack));
        }

        @Override
        void end(Attack attack) {
            attack.mob.setAggressive(attack.mob.getTarget() != null);
        }

        /** The ring on its way in. It ends with its caster. */
        private static final class Closing implements Spells.Spell {
            private static final double BAND = 0.4;

            private final Mob caster;
            private final ServerLevel level;
            private final Vec3 middle;
            private final Vec3 gap;
            private final double degrees;
            private final double radius;
            private final double damage;
            private final int ticks;
            private final Set<LivingEntity> hit = new HashSet<>();
            private int age;

            private final int warning;

            private Closing(Attack attack) {
                warning = attack.windUp;
                caster = attack.mob;
                level = attack.level();
                middle = attack.spot;
                gap = attack.aim;
                degrees = attack.get("gap_degrees");
                radius = attack.get("radius");
                damage = attack.get("damage");
                ticks = Math.max(1, attack.ticks("close_seconds"));
            }

            @Override
            public boolean tick() {
                age++;
                double at = radius * (1 - (double) age / ticks);
                if (age % 2 == 0) {
                    draw(level, middle, gap, degrees, at, age);
                }
                if (age % 8 == 0) {
                    Fx.sound(level, middle, SoundEvents.AMETHYST_BLOCK_HIT, 1.5, 0.6 + age * 0.02);
                }
                for (LivingEntity victim : Foes.within(caster, middle, at + BAND, 2)) {
                    Vec3 off = victim.position().subtract(middle);
                    // In the very middle all sides meet, so there is no gap to stand in.
                    boolean open =
                            off.horizontalDistance() > BAND
                                    && inGap(Math.atan2(off.z, off.x), gap, degrees);
                    if (off.horizontalDistance() >= at - BAND
                            && !open
                            && !hit.contains(victim)
                            && seen(victim)) {
                        hit.add(victim);
                        BossBlows.strike(
                                caster,
                                "affix:rune_circle",
                                warning,
                                () -> Foes.hurt(caster, victim, damage, true));
                    }
                }
                if (age < ticks) {
                    return true;
                }
                Fx.burst(level, Fx.COLD.fading(1.4), middle.add(0, 0.8, 0), 16, 0.3, 0);
                Fx.sound(level, middle, SoundEvents.GLASS_BREAK, 1.5, 0.6);
                return false;
            }

            /** A wall between them and the middle stops the shards. */
            private boolean seen(LivingEntity victim) {
                Vec3 from = middle.add(0, 0.7, 0);
                Vec3 to = victim.position().add(0, 0.7, 0);
                return Aim.stop(caster, from, to).equals(to);
            }
        }
    }

    /**
     * Each spell burns away some of his flesh: he loses health, and grows faster and stronger. It
     * never kills him.
     */
    static final class FleshPrice implements Behavior {
        static final String ID = "flesh_price";
        private static final String STACKS = "flesh_price_stacks";
        private static final ResourceLocation SPEED =
                ResourceLocation.fromNamespaceAndPath("slop_mob_affixes", "flesh_price");

        /** Called for each spell cast, whether or not the mob has this ability. */
        private static void pay(Mob mob) {
            for (Keyword keyword : AffixedMobs.get(mob).keywords()) {
                if (keyword.id().equals(ID)) {
                    pay(mob, new Values(keyword));
                }
            }
        }

        private static void pay(Mob mob, Values values) {
            double cost = mob.getMaxHealth() * values.get("health_cost");
            mob.setHealth((float) Math.max(1, mob.getHealth() - cost));
            if (Tally.get(mob, STACKS) < values.whole("max_stacks")) {
                Tally.add(mob, STACKS);
            }
            show(mob, Tally.get(mob, STACKS));
            ServerLevel level = (ServerLevel) mob.level();
            Vec3 middle = mob.getBoundingBox().getCenter();
            // What is left of his flesh drops off him.
            Fx.burst(level, Fx.BLOOD.shade(1.6), middle, 24, 0.25, 0);
            Fx.burst(level, Fx.BLOOD.dust(0.8), middle, 8, 0.25, 0);
            Fx.burst(level, ParticleTypes.SOUL, middle, 6, 0.3, 0.04);
            Fx.sound(level, middle, SoundEvents.SKELETON_HURT, 1.5, 0.5);
            Fx.sound(level, middle, SoundEvents.SOUL_ESCAPE.value(), 2, 1.2);
        }

        /** Its look loses a piece for each stack. */
        private static void show(Mob mob, int stacks) {
            for (int i = 1; i <= stacks; i++) {
                String mark = ID + "_" + i;
                if (!MobLooks.isMarked(mob, mark)) {
                    MobLooks.mark(mob, mark, true);
                }
            }
        }

        @Override
        public void tick(Mob mob, Values values) {
            int stacks = Tally.get(mob, STACKS);
            if (stacks == 0) {
                return;
            }
            // Marks aren't saved, so they are set again after loading.
            show(mob, stacks);
            AttributeInstance speed = mob.getAttribute(Attributes.MOVEMENT_SPEED);
            double bonus = stacks * values.get("speed_bonus");
            if (speed != null
                    && (speed.getModifier(SPEED) == null
                            || speed.getModifier(SPEED).amount() != bonus)) {
                speed.addOrUpdateTransientModifier(
                        new AttributeModifier(
                                SPEED, bonus, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            }
            // It burns brighter the less there is of him. Not while a Phantom one hides.
            if (mob.tickCount % 6 == 0 && !mob.isInvisible()) {
                ServerLevel level = (ServerLevel) mob.level();
                Fx.burst(
                        level,
                        ParticleTypes.SOUL_FIRE_FLAME,
                        mob.getBoundingBox().getCenter(),
                        stacks,
                        0.25,
                        0.01);
            }
        }

        @Override
        public double outgoingDamageMultiplier(
                Mob mob, LivingEntity victim, DamageSource source, Values values) {
            return 1 + Tally.get(mob, STACKS) * values.get("damage_bonus");
        }
    }
}
