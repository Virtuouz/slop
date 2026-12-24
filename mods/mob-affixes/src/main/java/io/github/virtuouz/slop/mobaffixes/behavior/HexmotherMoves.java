package io.github.virtuouz.slop.mobaffixes.behavior;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The Hexmother: a witch whose curses pile up and feed her. Each hit marks its victim, the marks
 * make her hits worse and keep her alive, and milk washes them off.
 */
final class HexmotherMoves extends MoveSet {
    static final double SIZE = 1.15;

    // Soot black, for crows and smoke.
    static final Fx.Theme SOOT = new Fx.Theme(0x17131C, 0x050507);
    // The other two hexes, beside the green of poison.
    static final Fx.Theme WEAK = new Fx.Theme(0x8E8697, 0x2A2630);
    private static final Fx.Theme SLOW = new Fx.Theme(0x6E4FA8, 0x1B1230);

    HexmotherMoves() {
        super(
                SIZE,
                new Cackle(),
                List.of(
                        new PotionBolt(),
                        new TripleHex(),
                        new SmokeStep(),
                        new LanternRay(),
                        new CrowSwarm()));
    }

    @Override
    public void tick(Mob mob, Values values) {
        if (mob instanceof Witch witch && witch.isDrinkingPotion()) {
            stopDrinking(witch);
        }
        super.tick(mob, values);
        long time = mob.level().getGameTime();
        if (time % Curse.SHOW_TICKS == 0) {
            Curse.haunt(mob, values, time);
        }
    }

    /**
     * A witch heals herself with potions, which her model doesn't show. The Hexmother feeds on her
     * curses instead, so that washing them off is what stops her healing.
     */
    private static void stopDrinking(Witch witch) {
        witch.setUsingItem(false);
        witch.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        AttributeInstance speed = witch.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            speed.removeModifier(ResourceLocation.withDefaultNamespace("drinking"));
        }
    }

    /**
     * The curse marks. They are the time left of a Bad Luck effect, so that they wear off one by
     * one, are saved with the player, and go when milk takes the effect away. The witch's lesser
     * abilities lay the same ones.
     */
    static final class Curse {
        static final int SHOW_TICKS = 4;
        private static final int HEAL_TICKS = 20;

        /**
         * @param most as many as are counted
         * @param each ticks that one lasts
         */
        static int marks(LivingEntity victim, int most, int each) {
            MobEffectInstance curse = victim.getEffect(MobEffects.UNLUCK);
            if (curse == null) {
                return 0;
            }
            return curse.isInfiniteDuration()
                    ? most
                    : Math.min(most, Mth.positiveCeilDiv(curse.getDuration(), Math.max(1, each)));
        }

        private static int marks(LivingEntity victim, Values values) {
            return marks(victim, values.whole("curse_max"), values.ticks("curse_mark_seconds"));
        }

        /** Damage that grows with the marks already there, then adds one more. */
        private static boolean hit(
                Mob mob, LivingEntity victim, double damage, boolean isHit, Values values) {
            double worse = 1 + marks(victim, values) * values.get("curse_damage_per_mark");
            if (!Foes.hurt(mob, victim, damage * worse, isHit)) {
                return false;
            }
            add(mob, victim, values.whole("curse_max"), values.ticks("curse_mark_seconds"), 1);
            return true;
        }

        /**
         * One more mark, up to the most. It never takes marks away.
         *
         * @param size how loud and bright it is
         */
        static void add(Mob mob, LivingEntity victim, int most, int each, double size) {
            int before = marks(victim, most, each);
            int marks = Math.min(before + 1, most);
            if (marks <= 0 || !victim.isAlive()) {
                return;
            }
            victim.addEffect(
                    new MobEffectInstance(MobEffects.UNLUCK, marks * each, 0, false, false, true),
                    mob);
            if (marks > before) {
                ServerLevel level = (ServerLevel) victim.level();
                Vec3 middle = victim.getBoundingBox().getCenter();
                Fx.burst(
                        level,
                        ParticleTypes.ENCHANT,
                        middle.add(0, 1, 0),
                        (int) (20 * size),
                        0.3,
                        0.5);
                // Lower with every mark, so that the pile can be heard.
                Fx.sound(
                        level,
                        middle,
                        SoundEvents.ELDER_GUARDIAN_CURSE,
                        0.5 * size,
                        2 - marks * 0.25);
            }
        }

        /** The runes that circle the cursed, one for each mark. */
        static void runes(ServerLevel level, LivingEntity victim, int marks, int most) {
            long time = level.getGameTime();
            Vec3 middle = victim.position().add(0, victim.getBbHeight() * 0.55, 0);
            for (int i = 0; i < marks; i++) {
                double angle = time * 0.12 + Math.PI * 2 * i / most;
                Vec3 rune = Fx.around(middle, victim.getBbWidth() + 0.35, angle);
                Fx.dot(level, Fx.TOXIC.dust(1.1), rune);
                Fx.dot(level, Fx.TOXIC.dust(0.8), rune.add(0, 0.22, 0));
                Fx.dot(level, ParticleTypes.ENCHANT, rune.add(0, 0.5, 0));
            }
        }

        /** Runes circle the cursed, and she draws life from every mark on those nearby. */
        private static void haunt(Mob mob, Values values, long time) {
            double range = values.get("curse_heal_range");
            ServerLevel level = (ServerLevel) mob.level();
            double heal = 0;
            for (LivingEntity victim : Foes.in(mob, mob.getBoundingBox().inflate(range))) {
                int marks = marks(victim, values);
                if (marks == 0 || mob.distanceTo(victim) > range) {
                    continue;
                }
                runes(level, victim, marks, values.whole("curse_max"));
                heal += marks * values.get("curse_heal_per_mark");
            }
            if (heal > 0 && time % HEAL_TICKS == 0 && mob.getHealth() < mob.getMaxHealth()) {
                mob.heal((float) heal);
                Fx.burst(level, ParticleTypes.WITCH, mob.getEyePosition(), 10, 0.3, 0);
            }
        }
    }

    private static boolean within(Mob mob, LivingEntity target, Values values, String range) {
        return mob.distanceTo(target) <= values.get(range);
    }

    /** Whether nothing solid is between two points. */
    private static boolean clear(Entity from, Vec3 start, Vec3 end) {
        return from.level().clip(Aim.clip(start, end, from)).getType() == HitResult.Type.MISS;
    }

    /** A point by her body, pulled back to this side of any wall it would be beyond. */
    static Vec3 reach(Mob mob, double ahead, double up, double right) {
        Vec3 eyes = mob.getEyePosition();
        Vec3 point = Aim.point(mob, ahead, up, right);
        Vec3 stop = Aim.stop(mob, eyes, point);
        return stop.equals(point) ? point : stop.lerp(eyes, 0.1);
    }

    // Straight away from the target first, then more and more to the side.
    private static final double[] ANGLES = {0, 35, -35, 70, -70, 105, -105};
    private static final double[] SHARES = {1, 0.75, 0.5};
    private static final int[] HEIGHTS = {0, 1, -1, 2, -2};

    /** A safe place farther from the target that she could also have walked to in a line. */
    static Optional<Vec3> away(Mob mob, LivingEntity target, double distance) {
        Vec3 back = mob.position().subtract(target.position()).multiply(1, 0, 1).normalize();
        if (back.lengthSqr() == 0) {
            back = Vec3.directionFromRotation(0, mob.getYRot()).scale(-1);
        }
        double now = mob.distanceTo(target);
        for (double share : SHARES) {
            for (double angle : ANGLES) {
                Vec3 way = Aim.fan(back, angle).scale(distance * share);
                for (int height : HEIGHTS) {
                    Vec3 spot =
                            new Vec3(
                                    mob.getX() + way.x,
                                    mob.getBlockY() + height,
                                    mob.getZ() + way.z);
                    if (spot.distanceTo(target.position()) >= now + 2 && safe(mob, spot)) {
                        return Optional.of(spot);
                    }
                }
            }
        }
        return Optional.empty();
    }

    private static boolean safe(Mob mob, Vec3 spot) {
        Level level = mob.level();
        BlockPos below = BlockPos.containing(spot.x, spot.y - 0.5, spot.z);
        AABB box = mob.getDimensions(Pose.STANDING).makeBoundingBox(spot);
        Vec3 eyes = spot.add(0, mob.getEyeHeight(), 0);
        return level.getWorldBorder().isWithinBounds(box)
                && level.getBlockState(below).isFaceSturdy(level, below, Direction.UP)
                && level.noCollision(mob, box)
                && !level.containsAnyLiquid(box)
                && clear(mob, mob.getEyePosition(), eyes);
    }

    private static final class Cackle extends Enrage {
        private Cackle() {
            super(Fx.TOXIC, SoundEvents.WITCH_CELEBRATE, 0.5, 16);
        }

        @Override
        void warn(Attack attack, int tick) {
            super.warn(attack, tick);
            Mob mob = attack.mob;
            if (tick % 5 == 1) {
                mob.playSound(SoundEvents.WITCH_AMBIENT, 2, 0.5F + tick * 0.02F);
                Fx.burst(attack.level(), ParticleTypes.WITCH, mob.getEyePosition(), 6, 0.4, 0);
            }
        }

        @Override
        void strike(Attack attack) {
            super.strike(attack);
            Mob mob = attack.mob;
            ServerLevel level = attack.level();
            Vec3 middle = mob.getBoundingBox().getCenter();
            Fx.sound(level, middle, SoundEvents.ELDER_GUARDIAN_CURSE, 1.5, 0.7);
            Fx.burst(level, ParticleTypes.SQUID_INK, middle, 40, 0.3, 0.4);
            Fx.column(level, ParticleTypes.WITCH, mob.position(), 4, 1.5, 60, 0);
        }

        @Override
        void follow(Attack attack, int tick) {
            super.follow(attack, tick);
            if (tick == 5 || tick == 9) {
                attack.mob.playSound(SoundEvents.WITCH_CELEBRATE, 2, tick == 5 ? 0.6F : 0.7F);
            }
        }
    }

    /** A real splash potion, lobbed at a marked spot. */
    private static final class PotionBolt extends Move {
        private static final int LOCK_TICKS = 8;

        private PotionBolt() {
            super("potion_bolt", 16);
        }

        @Override
        boolean isBasic() {
            return true;
        }

        @Override
        boolean suits(Mob mob, LivingEntity target, Values values) {
            return within(mob, target, values, "potion_bolt_range");
        }

        @Override
        void begin(Attack attack) {
            attack.mob.playSound(SoundEvents.WITCH_DRINK, 2, 0.5F);
        }

        @Override
        void warn(Attack attack, int tick) {
            Mob mob = attack.mob;
            ServerLevel level = attack.level();
            if (tick <= attack.windUp - LOCK_TICKS && attack.reachable()) {
                attack.spot = attack.target.position();
            }
            if (tick % 3 == 1) {
                Fx.burst(level, ParticleTypes.WITCH, Aim.point(mob, 0, 2.2, 0.5), 4, 0.2, 0);
                Vec3 mark = Aim.ground(mob, attack.spot).add(0, 0.15, 0);
                Fx.ring(level, Fx.TOXIC.dust(0.9), mark, attack.get("radius"), 16, tick * 0.1);
            }
            if (tick == attack.windUp - 6) {
                mob.playSound(SoundEvents.WITCH_THROW, 2, 0.5F);
            }
        }

        @Override
        void strike(Attack attack) {
            Mob mob = attack.mob;
            Vec3 from = reach(mob, 0.5, 1.9, 0.4);
            HexPotion potion = new HexPotion(mob, attack.values);
            potion.setPos(from);
            potion.lob(attack.spot.add(0, 0.3, 0).subtract(from));
            attack.level().addFreshEntity(potion);
            Fx.sound(attack.level(), from, SoundEvents.SPLASH_POTION_THROW, 2, 0.6);
        }
    }

    /**
     * Looks like any splash potion, but does the move's damage where it breaks. Should it be saved
     * and loaded again it is a potion without effects, so it can't do harm.
     */
    private static final class HexPotion extends ThrownPotion {
        // What a thrown potion loses and falls each tick.
        private static final double DRAG = 0.99;
        private static final double GRAVITY = 0.05;
        private static final double SPEED = 0.75;

        private final Mob caster;
        private final Values values;

        private HexPotion(Mob caster, Values values) {
            super(caster.level(), caster);
            this.caster = caster;
            this.values = values;
            ItemStack item = new ItemStack(Items.SPLASH_POTION);
            item.set(
                    DataComponents.POTION_CONTENTS,
                    new PotionContents(Optional.empty(), Optional.of(Fx.TOXIC.glow()), List.of()));
            setItem(item);
        }

        /** Throws it so that it comes down this far from where it is. */
        private void lob(Vec3 way) {
            int ticks = Mth.clamp((int) (way.horizontalDistance() / SPEED), 8, 26);
            double carry = (1 - Math.pow(DRAG, ticks)) / (1 - DRAG);
            double fallen = GRAVITY * (ticks - carry) / (1 - DRAG);
            setDeltaMovement(way.x / carry, (way.y + fallen) / carry, way.z / carry);
        }

        @Override
        public void tick() {
            super.tick();
            if (level() instanceof ServerLevel level && !isRemoved()) {
                Fx.dot(level, Fx.TOXIC.fading(1.2), position());
                Fx.dot(level, ParticleTypes.WITCH, position());
            }
        }

        @Override
        protected boolean canHitEntity(Entity entity) {
            return entity instanceof LivingEntity living && Foes.isFoe(caster, living);
        }

        @Override
        protected void onHit(HitResult hit) {
            if (!(level() instanceof ServerLevel level)) {
                return;
            }
            discard();
            if (!caster.isAlive() || caster.level() != level) {
                return;
            }
            double radius = values.get("potion_bolt_radius");
            // Off the surface it broke on, so that the block itself doesn't shield anyone.
            Vec3 at = hit.getLocation().add(getDeltaMovement().normalize().scale(-0.2));
            Fx.sound(level, at, SoundEvents.SPLASH_POTION_BREAK, 2, 0.6);
            Fx.burst(level, Fx.TOXIC.fading(2), at, 30, radius / 3, 0);
            Fx.burst(level, ParticleTypes.ITEM_SLIME, at, 20, radius / 3, 0);
            Fx.burst(level, ParticleTypes.SNEEZE, at, 12, radius / 4, 0.08);
            int poison = values.ticks("potion_bolt_poison_seconds");
            for (LivingEntity victim : Foes.in(caster, new AABB(at, at).inflate(radius))) {
                Vec3 middle = victim.getBoundingBox().getCenter();
                if (victim.getBoundingBox().distanceToSqr(at) <= radius * radius
                        && clear(caster, at, middle)
                        && Curse.hit(
                                caster, victim, values.get("potion_bolt_damage"), true, values)) {
                    Effects.give(victim, MobEffects.POISON, poison, 1, caster);
                }
            }
        }
    }

    /** Weakness, Slowness and Poison in a marked circle. Enraged, there are two. */
    private static final class TripleHex extends Move {
        private static final int LOCK_TICKS = 24;
        private static final double HEIGHT = 3;

        private TripleHex() {
            super("triple_hex", 16);
        }

        @Override
        boolean suits(Mob mob, LivingEntity target, Values values) {
            return within(mob, target, values, "triple_hex_range");
        }

        @Override
        void begin(Attack attack) {
            if (MoveSet.isEnraged(attack.mob)) {
                // Beside the first one, so that the way out has to be chosen.
                double side = attack.mob.getRandom().nextBoolean() ? 1 : -1;
                attack.aim = Fx.side(attack.aim.multiply(1, 0, 1).normalize()).scale(side);
                attack.hurt.add(attack.mob); // marks that there are two
            }
            mark(attack);
            Fx.sound(attack.level(), attack.spot, SoundEvents.EVOKER_PREPARE_WOLOLO, 2, 0.5);
            attack.mob.playSound(SoundEvents.WITCH_AMBIENT, 2, 0.5F);
        }

        /** Puts the circles where the target is now. */
        private static void mark(Attack attack) {
            if (attack.reachable()) {
                attack.spot = attack.target.position();
            }
            attack.spots.clear();
            attack.spots.add(Aim.ground(attack.mob, attack.spot));
            if (attack.hurt.contains(attack.mob)) {
                Vec3 beside = attack.spot.add(attack.aim.scale(attack.get("radius") * 1.6));
                attack.spots.add(Aim.ground(attack.mob, beside));
            }
        }

        @Override
        void warn(Attack attack, int tick) {
            if (tick <= attack.windUp - LOCK_TICKS) {
                mark(attack);
            }
            ServerLevel level = attack.level();
            double radius = attack.get("radius");
            // The lantern stirs a ring of light over her.
            Vec3 over = attack.mob.position().add(0, 3.2, 0);
            if (tick % 2 == 0) {
                Fx.dot(level, Fx.TOXIC.dust(1.3), Fx.around(over, 0.9, tick * 0.5));
                Fx.dot(level, ParticleTypes.WITCH, Fx.around(over, 0.9, tick * 0.5 + Math.PI));
            }
            if (tick % 4 == 1) {
                double turn = tick * 0.06;
                for (Vec3 spot : attack.spots) {
                    Vec3 mark = spot.add(0, 0.15, 0);
                    Fx.ring(level, Fx.TOXIC.dust(1.4), mark, radius, (int) (radius * 7), turn);
                    Fx.star(level, WEAK.dust(1), mark, radius, 3, 1, 0.7, turn);
                    for (int i = 0; i < 3; i++) {
                        Vec3 rune = Fx.around(mark, radius * 0.5, -turn * 2 + Math.PI * 2 * i / 3);
                        ParticleOptions hex = (i == 0 ? Fx.TOXIC : i == 1 ? SLOW : WEAK).dust(1.2);
                        Fx.ring(level, hex, rune, 0.5, 6, turn);
                    }
                    Fx.burst(level, ParticleTypes.WITCH, mark, 4, radius / 2, 0);
                }
            }
            if (tick % 8 == 0) {
                for (Vec3 spot : attack.spots) {
                    Fx.sound(
                            level,
                            spot,
                            SoundEvents.AMETHYST_BLOCK_CHIME,
                            2,
                            0.5 + (double) tick / attack.windUp);
                }
            }
        }

        @Override
        void strike(Attack attack) {
            ServerLevel level = attack.level();
            Mob mob = attack.mob;
            double radius = attack.get("radius");
            int effects = attack.ticks("effect_seconds");
            for (Vec3 spot : attack.spots) {
                Fx.sound(level, spot, SoundEvents.ILLUSIONER_CAST_SPELL, 2, 0.5);
                Fx.sound(level, spot, SoundEvents.ZOMBIE_VILLAGER_CURE, 1, 1.6);
                for (int i = 0; i < 3; i++) {
                    Vec3 foot = Fx.around(spot, radius * 0.55, Math.PI * 2 * i / 3);
                    Fx.Theme hex = i == 0 ? Fx.TOXIC : i == 1 ? SLOW : WEAK;
                    Fx.column(level, hex.fading(2.2), foot, 3.5, 0.6, 30, 0);
                }
                Fx.ring(level, Fx.TOXIC.fading(2), spot.add(0, 0.3, 0), radius, 32, 0);
                Fx.burst(level, ParticleTypes.WITCH, spot.add(0, 1, 0), 40, radius / 2, 0);
                for (LivingEntity victim : Foes.within(mob, spot, radius, HEIGHT)) {
                    if (attack.hurt.add(victim)
                            && Curse.hit(mob, victim, attack.get("damage"), true, attack.values)) {
                        Effects.give(victim, MobEffects.WEAKNESS, effects, 1, mob);
                        Effects.give(victim, MobEffects.MOVEMENT_SLOWDOWN, effects, 1, mob);
                        Effects.give(victim, MobEffects.POISON, effects, 1, mob);
                    }
                }
            }
        }

        @Override
        void follow(Attack attack, int tick) {
            if (tick % 3 == 0) {
                for (Vec3 spot : attack.spots) {
                    Fx.burst(
                            attack.level(),
                            ParticleTypes.SMOKE,
                            spot.add(0, 0.4, 0),
                            8,
                            attack.get("radius") / 2,
                            0.02);
                }
            }
        }
    }

    /** She goes up in smoke and is somewhere else, leaving a choking cloud behind. */
    private static final class SmokeStep extends Move {
        private SmokeStep() {
            super("smoke_step", 16);
        }

        @Override
        boolean suits(Mob mob, LivingEntity target, Values values) {
            return !mob.isPassenger()
                    && within(mob, target, values, "smoke_step_range")
                    && away(mob, target, values.get("smoke_step_distance")).isPresent();
        }

        @Override
        void begin(Attack attack) {
            attack.mob.playSound(SoundEvents.FIRE_EXTINGUISH, 1.5F, 0.5F);
        }

        @Override
        void warn(Attack attack, int tick) {
            Vec3 foot = attack.mob.position();
            Fx.gather(attack.level(), ParticleTypes.SMOKE, foot.add(0, 0.6, 0), 1.6, 5);
            if (tick % 3 == 1) {
                double radius = attack.get("radius");
                Fx.ring(attack.level(), SOOT.dust(1.4), foot.add(0, 0.15, 0), radius, 16, tick);
            }
        }

        @Override
        void strike(Attack attack) {
            Mob mob = attack.mob;
            ServerLevel level = attack.level();
            if (!attack.reachable() || mob.isPassenger()) {
                return;
            }
            Vec3 from = mob.position();
            Optional<Vec3> spot = away(mob, attack.target, attack.get("distance"));
            if (spot.isEmpty()) {
                return;
            }
            mob.getNavigation().stop();
            mob.teleportTo(spot.get().x, spot.get().y, spot.get().z);
            mob.lookAt(attack.target, 180, 30);
            mob.setYHeadRot(mob.getYRot());
            mob.setYBodyRot(mob.getYRot());
            puff(level, from);
            puff(level, spot.get());
            new Cloud(mob, from, attack).open();
        }

        private static void puff(ServerLevel level, Vec3 foot) {
            Fx.column(level, ParticleTypes.LARGE_SMOKE, foot, 2.4, 1, 40, 0.02);
            Fx.column(level, ParticleTypes.WITCH, foot, 2.4, 1, 20, 0);
            Fx.burst(level, ParticleTypes.SQUID_INK, foot.add(0, 1, 0), 15, 0.3, 0.12);
            Fx.sound(level, foot, SoundEvents.ILLUSIONER_MIRROR_MOVE, 2, 0.6);
        }
    }

    /** The smoke she leaves: it stings the eyes and lungs. */
    private static final class Cloud extends Zone {
        private final double damage;
        private final int blindness;
        private final Values values;
        // It marks each only once, or standing in it would fill them up.
        private final Set<LivingEntity> marked = new HashSet<>();

        private Cloud(Mob caster, Vec3 center, Attack attack) {
            super(caster, center, attack.get("radius"), attack.ticks("seconds"), 15);
            this.damage = attack.get("damage");
            this.blindness = attack.ticks("blindness_seconds");
            this.values = attack.values;
        }

        @Override
        protected void show() {
            if (age % 4 == 0) {
                Fx.burst(
                        level, ParticleTypes.LARGE_SMOKE, center.add(0, 0.8, 0), 14, radius / 2, 0);
                Fx.ring(level, SOOT.dust(1.6), center.add(0, 0.15, 0), radius, 14, age * 0.1);
                Fx.burst(level, ParticleTypes.WITCH, center.add(0, 0.6, 0), 3, radius / 2, 0);
            }
        }

        @Override
        protected void touch(LivingEntity victim) {
            boolean hurt =
                    marked.contains(victim)
                            ? Foes.hurt(caster, victim, damage, false)
                            : Curse.hit(caster, victim, damage, false, values);
            if (hurt) {
                marked.add(victim);
                Effects.give(victim, MobEffects.BLINDNESS, blindness, 1, caster);
            }
        }
    }

    /**
     * A tether from the lantern that drains its victim and feeds her. It can't be sidestepped: only
     * getting out of its reach or out of her sight breaks it.
     */
    private static final class LanternRay extends Move {
        private static final int TAIL = 14;

        private LanternRay() {
            super("lantern_ray", TAIL);
        }

        /** Where the lantern is while the staff is held out. */
        private static Vec3 lantern(Mob mob) {
            return reach(mob, 1.35, 1.95, -0.12);
        }

        private static boolean reaches(Attack attack) {
            return attack.reachable()
                    && attack.mob.distanceTo(attack.target) <= attack.get("range")
                    && attack.mob.hasLineOfSight(attack.target);
        }

        private static boolean latched(Attack attack) {
            return attack.hurt.contains(attack.target) && attack.spots.isEmpty();
        }

        @Override
        boolean suits(Mob mob, LivingEntity target, Values values) {
            // Not at the very edge of its reach, where one step would break it.
            return mob.distanceTo(target) <= values.get("lantern_ray_range") * 0.8;
        }

        @Override
        void begin(Attack attack) {
            attack.mob.playSound(SoundEvents.BEACON_ACTIVATE, 2, 0.5F);
            attack.mob.playSound(SoundEvents.WITCH_AMBIENT, 2, 0.5F);
        }

        @Override
        void warn(Attack attack, int tick) {
            ServerLevel level = attack.level();
            Vec3 lantern = lantern(attack.mob);
            Fx.gather(level, ParticleTypes.SNEEZE, lantern, 1.4, 3);
            double size = 0.5 + 2.0 * tick / attack.windUp;
            Fx.burst(level, Fx.TOXIC.dust(size), lantern, 2, 0.1, 0);
            if (tick % 3 == 1 && reaches(attack)) {
                // A thread feels for the victim, and a ring closes around their feet.
                Vec3 feet = attack.target.position().add(0, 0.15, 0);
                Fx.line(level, Fx.TOXIC.dust(0.5), lantern, attack.target.getEyePosition(), 0.8);
                double closing = 2.5 - 1.8 * tick / attack.windUp;
                Fx.ring(level, Fx.TOXIC.dust(1.1), feet, closing, 16, tick * 0.2);
            }
            if (tick == attack.windUp - 10) {
                attack.mob.playSound(SoundEvents.WARDEN_SONIC_CHARGE, 2, 0.8F);
            }
        }

        @Override
        void strike(Attack attack) {
            if (!reaches(attack)) {
                snap(attack, 0);
                return;
            }
            attack.hurt.add(attack.target);
            attack.mob.playSound(SoundEvents.ELDER_GUARDIAN_CURSE, 1.5F, 1.4F);
            drain(attack);
            show(attack, 0);
        }

        @Override
        boolean facesTarget(Attack attack, int tick) {
            return tick < attack.windUp || latched(attack);
        }

        @Override
        int recovery(Attack attack) {
            int held =
                    attack.spots.isEmpty() ? attack.ticks("seconds") : (int) attack.spots.get(0).x;
            return held + TAIL;
        }

        @Override
        void follow(Attack attack, int tick) {
            if (!latched(attack) || tick >= attack.ticks("seconds")) {
                return;
            }
            if (!reaches(attack)) {
                snap(attack, tick);
                return;
            }
            if (tick % Math.max(10, attack.ticks("interval_seconds")) == 0) {
                drain(attack);
            }
            show(attack, tick);
        }

        /** It is over early. The tick is kept in the spots, to end the move from there. */
        private static void snap(Attack attack, int tick) {
            attack.spots.add(new Vec3(tick, 0, 0));
            ServerLevel level = attack.level();
            Vec3 lantern = lantern(attack.mob);
            Fx.burst(level, ParticleTypes.LARGE_SMOKE, lantern, 12, 0.2, 0.05);
            Fx.burst(level, Fx.TOXIC.fading(1.5), lantern, 16, 0.4, 0);
            Fx.sound(level, lantern, SoundEvents.ITEM_BREAK, 2, 0.5);
            Fx.sound(level, lantern, SoundEvents.FIRE_EXTINGUISH, 1.5, 0.7);
        }

        /** Takes health from the victim and gives her a share of what was really lost. */
        private static void drain(Attack attack) {
            Mob mob = attack.mob;
            LivingEntity victim = attack.target;
            float before = victim.getHealth() + victim.getAbsorptionAmount();
            if (!Curse.hit(mob, victim, attack.get("damage"), false, attack.values)) {
                return;
            }
            float taken = before - victim.getHealth() - victim.getAbsorptionAmount();
            mob.heal((float) (Math.max(0, taken) * attack.get("heal_share")));
            ServerLevel level = attack.level();
            Vec3 middle = victim.getBoundingBox().getCenter();
            Fx.burst(level, ParticleTypes.DAMAGE_INDICATOR, middle, 4, 0.2, 0.1);
            Fx.sound(level, middle, SoundEvents.SOUL_ESCAPE.value(), 2, 0.6);
        }

        private static void show(Attack attack, int tick) {
            cord(attack.level(), lantern(attack.mob), attack.target, tick, 1);
        }
    }

    /**
     * A sagging cord, with beads of life running along it back to where it came from.
     *
     * @param tick since it latched
     */
    static void cord(ServerLevel level, Vec3 from, LivingEntity victim, int tick, double size) {
        if (tick % 2 != 0) {
            return;
        }
        Vec3 to = victim.getBoundingBox().getCenter();
        int points = Math.max(2, (int) (from.distanceTo(to) / 0.4));
        int bead = Math.floorMod(-tick / 2, 6);
        for (int i = 0; i <= points; i++) {
            double along = (double) i / points;
            double sag = Math.sin(along * Math.PI) * (0.5 + 0.1 * Math.sin(tick * 0.6 + i));
            Vec3 at = from.lerp(to, along).add(0, -sag, 0);
            Fx.dot(level, i % 6 == bead ? Fx.TOXIC.dust(2 * size) : Fx.TOXIC.shade(1.2 * size), at);
        }
        Fx.burst(level, ParticleTypes.WITCH, from, 3, 0.2, 0);
        if (tick % 10 == 0) {
            Fx.sound(level, to, SoundEvents.SCULK_CATALYST_BLOOM, 2 * size, 0.5);
        }
    }

    /**
     * Ragged crows burst from her and wheel overhead. One after another they dive at where the
     * target stands, so who keeps moving escapes. A crow that hits tears away a good effect.
     */
    private static final class CrowSwarm extends Move {
        private CrowSwarm() {
            super("crow_swarm", 16);
        }

        @Override
        boolean suits(Mob mob, LivingEntity target, Values values) {
            return within(mob, target, values, "crow_swarm_range");
        }

        @Override
        void begin(Attack attack) {
            attack.mob.playSound(SoundEvents.PARROT_IMITATE_PHANTOM, 2, 0.6F);
        }

        @Override
        void warn(Attack attack, int tick) {
            Vec3 chest = attack.mob.position().add(0, 1.4, 0);
            Fx.gather(attack.level(), ParticleTypes.SMOKE, chest, 2, 4);
            Fx.burst(attack.level(), ParticleTypes.ASH, chest, 8, 0.8, 0);
            if (tick % 6 == 1) {
                attack.mob.playSound(SoundEvents.BAT_TAKEOFF, 2, 0.5F);
                Fx.burst(attack.level(), SOOT.dust(1.5), chest, 8, 0.5, 0);
            }
        }

        @Override
        void strike(Attack attack) {
            Mob mob = attack.mob;
            ServerLevel level = attack.level();
            Vec3 chest = mob.position().add(0, 1.6, 0);
            Fx.burst(level, ParticleTypes.SQUID_INK, chest, 30, 0.2, 0.25);
            Fx.burst(level, ParticleTypes.LARGE_SMOKE, chest, 20, 0.4, 0.1);
            Fx.sound(level, chest, SoundEvents.PHANTOM_FLAP, 2, 0.6);
            Fx.sound(level, chest, SoundEvents.PARROT_HURT, 2, 0.5);
            if (!attack.reachable()) {
                return;
            }
            String more = MoveSet.isEnraged(mob) ? "enraged_count" : "count";
            int count = attack.whole(more);
            for (int i = 0; i < count; i++) {
                Spells.cast(mob, new Roost(attack, i, count));
            }
        }
    }

    /** A crow circling her head until it is its turn to dive. */
    private static final class Roost implements Spells.Spell {
        private final Mob caster;
        private final ServerLevel level;
        private final LivingEntity target;
        private final double angle;
        private final int dive;
        private final double damage;
        private final double speed;
        private final Values values;
        private int age;

        private Roost(Attack attack, int place, int count) {
            this.caster = attack.mob;
            this.level = attack.level();
            this.target = attack.target;
            this.angle = Math.PI * 2 * place / count;
            this.dive = attack.ticks("circle_seconds") + place * attack.ticks("interval_seconds");
            this.damage = attack.get("damage");
            this.speed = attack.get("speed");
            this.values = attack.values;
        }

        @Override
        public boolean tick() {
            age++;
            double out = Math.min(2, 0.4 + age * 0.18);
            double height = 2.3 + Math.min(age, 10) * 0.1 + Math.sin(age * 0.3 + angle) * 0.2;
            double round = angle + age * 0.12;
            Vec3 at = Fx.around(caster.position().add(0, height, 0), out, round);
            // As fast as it goes round the circle.
            Vec3 way = new Vec3(-Math.sin(round), 0, Math.cos(round)).scale(out * 0.12);
            if (age < dive) {
                crow(level, at, way, age);
                return true;
            }
            if (target.level() != level || !Effects.canAffect(target)) {
                Fx.burst(level, ParticleTypes.SMOKE, at, 10, 0.2, 0.02);
                return false;
            }
            // At where the target is now. It doesn't turn after that.
            new Crow(caster, at, Aim.at(at, target).scale(speed), damage, values).launch();
            Fx.sound(level, at, SoundEvents.PARROT_HURT, 1.5, 0.5);
            return false;
        }
    }

    /**
     * An ink blot for a body, which flies along with the crow, and two beating wings in dust. The
     * dust lingers, so this isn't drawn on every tick or the crows would run together.
     */
    private static void crow(ServerLevel level, Vec3 at, Vec3 velocity, int age) {
        Fx.fling(level, ParticleTypes.SQUID_INK, at, velocity);
        if (age % 3 != 0) {
            return;
        }
        Vec3 ahead = velocity.normalize();
        Vec3 side = Fx.side(ahead);
        // Alternately raised and lowered, so that the wings are seen to beat.
        double beat = age % 6 == 0 ? 0.5 : -0.25;
        Fx.dot(level, Fx.TOXIC.dust(0.45), at.add(ahead.scale(0.3)).add(0, 0.08, 0));
        for (int i = 1; i <= 3; i++) {
            double out = i * 0.22;
            Vec3 along = at.add(ahead.scale(-0.04 * i * i)).add(0, beat * out, 0);
            Fx.dot(level, SOOT.dust(1.2 - i * 0.15), along.add(side.scale(out)));
            Fx.dot(level, SOOT.dust(1.2 - i * 0.15), along.add(side.scale(-out)));
        }
    }

    private static final class Crow extends Bolt {
        private final double damage;
        private final Values values;

        private Crow(Mob caster, Vec3 from, Vec3 velocity, double damage, Values values) {
            super(caster, from, velocity);
            this.damage = damage;
            this.values = values;
            this.radius = 0.25;
            this.life = 45;
        }

        @Override
        protected void trail(Vec3 from, Vec3 to) {
            crow(level, to, velocity, age);
            Fx.dot(level, ParticleTypes.ASH, from);
        }

        @Override
        protected void hit(LivingEntity victim) {
            if (Curse.hit(caster, victim, damage, true, values)) {
                rob(victim);
            }
            Fx.sound(level, position, SoundEvents.PARROT_HURT, 1.5, 0.7);
            fade();
        }

        /** Tears away one of its good effects. */
        private void rob(LivingEntity victim) {
            for (MobEffectInstance effect : List.copyOf(victim.getActiveEffects())) {
                if (effect.getEffect().value().getCategory() == MobEffectCategory.BENEFICIAL) {
                    victim.removeEffect(effect.getEffect());
                    Vec3 middle = victim.getBoundingBox().getCenter();
                    int color = effect.getEffect().value().getColor();
                    Fx.burst(level, new Fx.Theme(color, color).dust(1.5), middle, 20, 0.5, 0);
                    Fx.sound(level, middle, SoundEvents.ARMOR_EQUIP_LEATHER.value(), 2, 0.5);
                    Fx.sound(level, middle, SoundEvents.ITEM_BREAK, 1, 1.4);
                    return;
                }
            }
        }

        /** It bursts into ash and feathers. */
        @Override
        protected void fade() {
            Fx.burst(level, ParticleTypes.SQUID_INK, position, 8, 0.1, 0.08);
            Fx.burst(level, ParticleTypes.ASH, position, 16, 0.3, 0);
        }
    }
}
