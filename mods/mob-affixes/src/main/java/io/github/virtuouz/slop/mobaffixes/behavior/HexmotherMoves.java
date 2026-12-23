package io.github.virtuouz.slop.mobaffixes.behavior;

import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** The Hexmother: a witch who keeps her distance behind curses, crows and foul brew. */
final class HexmotherMoves extends MoveSet {
    static final double SIZE = 1.15;

    // Soot black, for crows, smoke and the mud of the bog.
    private static final Fx.Theme SOOT = new Fx.Theme(0x17131C, 0x050507);
    // The other two hexes, beside the green of poison.
    private static final Fx.Theme WEAK = new Fx.Theme(0x8E8697, 0x2A2630);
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
                        new CrowSwarm(),
                        new WitchBog()));
    }

    private static boolean within(Mob mob, LivingEntity target, Values values, String range) {
        return mob.distanceTo(target) <= values.get(range);
    }

    /** Whether nothing solid is between two points. */
    private static boolean clear(Entity from, Vec3 start, Vec3 end) {
        return from.level().clip(Aim.clip(start, end, from)).getType() == HitResult.Type.MISS;
    }

    /** A point by her body, pulled back to this side of any wall it would be beyond. */
    private static Vec3 reach(Mob mob, double ahead, double up, double right) {
        Vec3 eyes = mob.getEyePosition();
        Vec3 point = Aim.point(mob, ahead, up, right);
        Vec3 stop = Aim.stop(mob, eyes, point);
        return stop.equals(point) ? point : stop.lerp(eyes, 0.1);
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
                        && Foes.hurt(caster, victim, values.get("potion_bolt_damage"), true)) {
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
                            && Foes.hurt(mob, victim, attack.get("damage"), true)) {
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
        // Straight away from the target first, then more and more to the side.
        private static final double[] ANGLES = {0, 35, -35, 70, -70, 105, -105};
        private static final double[] SHARES = {1, 0.75, 0.5};
        private static final int[] HEIGHTS = {0, 1, -1, 2, -2};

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

        /** A safe place farther from the target that she could also have walked to in a line. */
        private static Optional<Vec3> away(Mob mob, LivingEntity target, double distance) {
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
    }

    /** The smoke she leaves: it stings the eyes and lungs. */
    private static final class Cloud extends Zone {
        private final double damage;
        private final int blindness;

        private Cloud(Mob caster, Vec3 center, Attack attack) {
            super(caster, center, attack.get("radius"), attack.ticks("seconds"), 15);
            this.damage = attack.get("damage");
            this.blindness = attack.ticks("blindness_seconds");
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
            if (Foes.hurt(caster, victim, damage, false)) {
                Effects.give(victim, MobEffects.BLINDNESS, blindness, 1, caster);
            }
        }
    }

    /** A sickly ray from the lantern that feeds her with what it takes. */
    private static final class LanternRay extends BeamMove {
        private LanternRay() {
            super("lantern_ray", 14);
        }

        /** Where the lantern is while the staff is held out. */
        @Override
        Vec3 origin(Mob mob) {
            return reach(mob, 1.35, 1.95, -0.12);
        }

        @Override
        void begin(Attack attack) {
            attack.mob.playSound(SoundEvents.BEACON_ACTIVATE, 2, 0.5F);
            attack.mob.playSound(SoundEvents.WITCH_AMBIENT, 2, 0.5F);
        }

        @Override
        void warn(Attack attack, int tick) {
            super.warn(attack, tick);
            Vec3 lantern = origin(attack.mob);
            Fx.gather(attack.level(), ParticleTypes.SNEEZE, lantern, 1.4, 3);
            Fx.burst(
                    attack.level(),
                    Fx.TOXIC.dust(0.5 + 2.0 * tick / attack.windUp),
                    lantern,
                    2,
                    0.1,
                    0);
            if (tick == attack.windUp - 10) {
                attack.mob.playSound(SoundEvents.WARDEN_SONIC_CHARGE, 2, 0.8F);
            }
        }

        @Override
        void showAim(Attack attack, Vec3 from, Vec3 to, int tick) {
            Fx.line(attack.level(), Fx.TOXIC.dust(0.6), from, to, 0.6);
        }

        @Override
        void strike(Attack attack) {
            attack.mob.playSound(SoundEvents.ELDER_GUARDIAN_CURSE, 1.5F, 1.4F);
            drain(attack, () -> super.strike(attack));
        }

        @Override
        void follow(Attack attack, int tick) {
            drain(attack, () -> super.follow(attack, tick));
        }

        /** Runs a step of the beam and heals her for a share of the health it took. */
        private static void drain(Attack attack, Runnable step) {
            Mob mob = attack.mob;
            double reach = attack.get("range") * 1.5;
            List<LivingEntity> near = Foes.in(mob, mob.getBoundingBox().inflate(reach));
            float before = health(near);
            step.run();
            float taken = before - health(near);
            if (taken > 0) {
                mob.heal((float) (taken * attack.get("heal_share")));
            }
        }

        private static float health(List<LivingEntity> victims) {
            float total = 0;
            for (LivingEntity victim : victims) {
                total += victim.getHealth() + victim.getAbsorptionAmount();
            }
            return total;
        }

        @Override
        void show(Attack attack, Vec3 from, Vec3 to, int tick) {
            ServerLevel level = attack.level();
            Fx.line(level, Fx.TOXIC.fading(1.8), from, to, 0.45);
            if (tick % 2 == 0) {
                Fx.helix(level, SOOT.dust(0.9), from, to, 0.3, 1, 2, -tick * 0.5);
                Fx.burst(level, ParticleTypes.SNEEZE, to, 6, 0.1, 0.08);
                Fx.burst(level, ParticleTypes.WITCH, from, 4, 0.2, 0);
            }
            if (tick % 8 == 0) {
                Fx.sound(level, from, SoundEvents.SCULK_CATALYST_BLOOM, 2, 0.5);
                Fx.sound(level, to, SoundEvents.SOUL_ESCAPE.value(), 2, 0.6);
            }
        }

        @Override
        void burned(Attack attack, LivingEntity victim) {
            ServerLevel level = attack.level();
            Vec3 middle = victim.getBoundingBox().getCenter();
            Vec3 lantern = origin(attack.mob);
            Fx.burst(level, ParticleTypes.DAMAGE_INDICATOR, middle, 4, 0.2, 0.1);
            // The life she takes, running back along the ray.
            for (int i = 0; i < 6; i++) {
                Vec3 at = middle.offsetRandom(level.getRandom(), 0.8F);
                Fx.fling(level, ParticleTypes.SCULK_SOUL, at, lantern.subtract(at).scale(0.07));
            }
        }
    }

    /** Ragged crows burst from her, wheel overhead and dive one after another. */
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
        private final double turn;
        private int age;

        private Roost(Attack attack, int place, int count) {
            this.caster = attack.mob;
            this.level = attack.level();
            this.target = attack.target;
            this.angle = Math.PI * 2 * place / count;
            this.dive = attack.ticks("circle_seconds") + place * attack.ticks("interval_seconds");
            this.damage = attack.get("damage");
            this.speed = attack.get("speed");
            this.turn = attack.get("turn_degrees");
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
            new Crow(caster, target, at, Aim.at(at, target).scale(speed), damage, turn).launch();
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

        private Crow(
                Mob caster,
                LivingEntity target,
                Vec3 from,
                Vec3 velocity,
                double damage,
                double turn) {
            super(caster, from, velocity);
            this.damage = damage;
            this.homing = target;
            this.turn = turn;
            this.radius = 0.35;
            this.life = 45;
        }

        @Override
        protected void trail(Vec3 from, Vec3 to) {
            crow(level, to, velocity, age);
            Fx.dot(level, ParticleTypes.ASH, from);
        }

        @Override
        protected void hit(LivingEntity victim) {
            Foes.hurt(caster, victim, damage, true);
            Fx.sound(level, position, SoundEvents.PARROT_HURT, 1.5, 0.7);
            fade();
        }

        /** It bursts into ash and feathers. */
        @Override
        protected void fade() {
            Fx.burst(level, ParticleTypes.SQUID_INK, position, 8, 0.1, 0.08);
            Fx.burst(level, ParticleTypes.ASH, position, 16, 0.3, 0);
        }
    }

    /** Spreads a bubbling bog under the target. */
    private static final class WitchBog extends Move {
        private static final int LOCK_TICKS = 14;

        private WitchBog() {
            super("witch_bog", 16);
        }

        @Override
        boolean suits(Mob mob, LivingEntity target, Values values) {
            return target.onGround() && within(mob, target, values, "witch_bog_range");
        }

        @Override
        void begin(Attack attack) {
            attack.spot = Aim.ground(attack.mob, attack.spot);
            attack.mob.playSound(SoundEvents.WITCH_AMBIENT, 2, 0.6F);
            Fx.sound(attack.level(), attack.spot, SoundEvents.BREWING_STAND_BREW, 2, 0.5);
        }

        @Override
        void warn(Attack attack, int tick) {
            ServerLevel level = attack.level();
            if (tick <= attack.windUp - LOCK_TICKS && attack.reachable()) {
                attack.spot = Aim.ground(attack.mob, attack.target.position());
            }
            if (tick % 3 == 1) {
                double radius = attack.get("radius");
                Vec3 mark = attack.spot.add(0, 0.15, 0);
                Fx.ring(level, Fx.TOXIC.dust(1.4), mark, radius, (int) (radius * 7), tick * 0.05);
                // Seeps out from the middle to show where it will reach.
                Fx.ring(level, SOOT.dust(1.8), mark, radius * tick / attack.windUp, 14, -tick);
                Fx.burst(level, ParticleTypes.ITEM_SLIME, mark, 5, radius / 3, 0);
            }
            if (tick % 6 == 0) {
                Fx.sound(level, attack.spot, SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT, 2, 0.5);
            }
        }

        @Override
        void strike(Attack attack) {
            ServerLevel level = attack.level();
            double radius = attack.get("radius");
            Fx.sound(level, attack.spot, SoundEvents.SLIME_SQUISH, 2, 0.5);
            Fx.sound(level, attack.spot, SoundEvents.GENERIC_SPLASH, 1.5, 0.5);
            Fx.burst(level, ParticleTypes.ITEM_SLIME, attack.spot, 40, radius / 2, 0);
            Fx.burst(level, Fx.TOXIC.fading(2.5), attack.spot.add(0, 0.4, 0), 30, radius / 2, 0);
            new Bog(attack).open();
        }
    }

    private static final class Bog extends Zone {
        private static final int TOUCH_TICKS = 10;

        private final double damage;
        private final int slowness;
        private final int poison;

        private Bog(Attack attack) {
            super(
                    attack.mob,
                    attack.spot,
                    attack.get("radius"),
                    attack.ticks("seconds"),
                    TOUCH_TICKS);
            this.damage = attack.get("damage");
            this.slowness = attack.whole("slowness_level");
            this.poison = attack.ticks("poison_seconds");
        }

        @Override
        protected void show() {
            if (age % 3 != 0) {
                return;
            }
            Vec3 surface = center.add(0, 0.15, 0);
            Fx.ring(level, Fx.TOXIC.dust(1.2), surface, radius, (int) (radius * 6), age * 0.03);
            for (int i = 0; i < 10; i++) {
                double out = radius * Math.sqrt(level.getRandom().nextDouble());
                Vec3 at = Fx.around(surface, out, level.getRandom().nextDouble() * Math.PI * 2);
                Fx.dot(level, (i < 6 ? Fx.TOXIC.shade(2.5) : SOOT.dust(2.5)), at);
            }
            Fx.burst(level, ParticleTypes.ITEM_SLIME, surface, 4, radius / 2, 0);
            Fx.burst(level, ParticleTypes.SNEEZE, surface, 2, radius / 2, 0.02);
            Fx.burst(level, ParticleTypes.WITCH, surface, 2, radius / 2, 0);
            if (age % 12 == 0) {
                Fx.sound(level, center, SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, 2, 0.5);
                Fx.sound(level, center, SoundEvents.SLIME_SQUISH_SMALL, 0.6, 0.5);
            }
        }

        @Override
        protected void touch(LivingEntity victim) {
            Effects.give(victim, MobEffects.MOVEMENT_SLOWDOWN, TOUCH_TICKS * 2, slowness, caster);
            // Refreshing poison before it has ticked would keep it from ever hurting.
            if (!victim.hasEffect(MobEffects.POISON)) {
                Effects.give(victim, MobEffects.POISON, poison, 1, caster);
            }
            if (age % (TOUCH_TICKS * 2) == 0) {
                Foes.hurt(caster, victim, damage, false);
            }
        }
    }
}
