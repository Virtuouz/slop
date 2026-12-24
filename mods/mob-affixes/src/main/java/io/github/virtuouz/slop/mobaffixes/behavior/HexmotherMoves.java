package io.github.virtuouz.slop.mobaffixes.behavior;

import com.mojang.serialization.Codec;
import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.miniboss.BossPoses;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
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
import org.jetbrains.annotations.Nullable;

/**
 * The Hexmother: a witch whose curses pile up and feed her. Each hit marks its victim, the marks
 * make her hits worse and keep her alive, and milk washes them off. Her lantern dims with each
 * special move, and when it dies every curse comes home to her: {@link Reckoning}.
 */
final class HexmotherMoves extends MoveSet {
    static final double SIZE = 1.15;

    // Soot black, for crows and smoke.
    static final Fx.Theme SOOT = new Fx.Theme(0x17131C, 0x050507);
    // The other two hexes, beside the green of poison.
    static final Fx.Theme WEAK = new Fx.Theme(0x8E8697, 0x2A2630);
    private static final Fx.Theme SLOW = new Fx.Theme(0x6E4FA8, 0x1B1230);

    // The health her curses have given back.
    private static final AttachmentType<Float> HEALED =
            AttachmentRegistry.createPersistent(SlopMobAffixes.id("hexmother_healed"), Codec.FLOAT);

    /**
     * Where things are on the two bosses that have their own model, for effects to start there.
     * Each place is how far ahead, up and to her right in blocks, on a boss of its default size, as
     * the animations pose her: see art/scripts/witch_boss_anims.mjs.
     *
     * @param ray the lantern while the ray burns
     * @param raised the throwing hand at its highest, and {@code thrown} as it lets go
     * @param casting where each of the three hexes gathers, one after another
     * @param arrival ticks she takes to appear, 0 for none
     */
    private record Body(
            double scale,
            Vec3 lantern,
            Vec3 ray,
            Vec3 raised,
            Vec3 thrown,
            List<Vec3> casting,
            Vec3 face,
            Vec3 chest,
            int arrival) {
        private static final Body MATRON =
                new Body(
                        2.1,
                        new Vec3(0.85, 3.7, -0.8),
                        new Vec3(0.5, 3.7, -0.85),
                        new Vec3(-0.15, 3.9, 1.3),
                        new Vec3(2.5, 2.5, -0.35),
                        List.of(
                                new Vec3(-0.9, 4.2, -0.8),
                                new Vec3(-1.9, 3.6, 0.6),
                                new Vec3(0.6, 3.2, -0.1)),
                        new Vec3(0.6, 3.2, -0.1),
                        new Vec3(-0.7, 3.5, -0.1),
                        0);
        private static final Body MOTHER =
                new Body(
                        3.2,
                        new Vec3(1.8, 2.6, -0.35),
                        new Vec3(0.55, 5.4, -0.95),
                        new Vec3(-1.15, 5.35, 1.05),
                        new Vec3(2.7, 1.75, -0.05),
                        // the mouths of the hound, the boar and the reptile
                        List.of(
                                new Vec3(0.4, 4.9, 2.0),
                                new Vec3(0.5, 3.3, 1.5),
                                new Vec3(0.8, 3.2, -1.2)),
                        new Vec3(0.75, 3.5, 0.2),
                        new Vec3(0.7, 2.8, 0.15),
                        60);

        /** Null for a witch that has no model of her own, such as one of a lower tier. */
        static @Nullable Body of(Mob mob) {
            if (!(mob instanceof Witch)) {
                return null;
            }
            return switch (AffixedMobs.get(mob).tier()) {
                case NETHERITE -> MATRON;
                case NETHER_STAR -> MOTHER;
                default -> null;
            };
        }

        /** The place in the world, grown with her and turned with her. */
        Vec3 at(Mob mob, Vec3 place) {
            double made = SIZE / scale;
            return Aim.point(mob, place.x * made, place.y * made, place.z * made);
        }
    }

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
        if (isExposed(mob)) {
            return; // nothing feeds her, and the state draws its own lantern
        }
        if (time % Curse.SHOW_TICKS == 0) {
            Curse.haunt(mob, values, time);
        }
        if (!isAttacking(mob)) {
            Lantern.smoulder(mob, time);
        }
    }

    @Override
    protected int arrivalTicks(Mob mob) {
        Body body = Body.of(mob);
        return body == null ? 0 : body.arrival();
    }

    @Override
    protected void arriving(Mob mob) {
        ServerLevel level = (ServerLevel) mob.level();
        Vec3 foot = mob.position();
        Fx.sound(level, foot, SoundEvents.ELDER_GUARDIAN_CURSE, 3, 0.5);
        Fx.sound(level, foot, SoundEvents.WITCH_CELEBRATE, 3, 0.5);
        Fx.ring(level, Fx.TOXIC.dust(2), foot.add(0, 0.2, 0), 3, 40, 0);
        Fx.column(level, ParticleTypes.LARGE_SMOKE, foot, 1.5, 3, 80, 0.02);
    }

    @Override
    protected Exposure newExposure() {
        return new Reckoning();
    }

    @Override
    protected void specialFinished(Mob mob, Values values, int done, int limit) {
        Lantern.dim(mob, done, limit);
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
            // What she threw before may still land, but her curses have all come home.
            if (exposure(mob, Reckoning.class) != null) {
                return;
            }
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

        /**
         * Heals her from her curses, which the lantern's tether draws on too. What they can give is
         * capped for the whole of her life, so that she can be beaten without washing them off.
         */
        private static boolean feed(Mob mob, Values values, float amount) {
            float healed = mob.getAttachedOrElse(HEALED, 0F);
            double left = mob.getMaxHealth() * values.get("curse_heal_cap_percent") / 100 - healed;
            float before = mob.getHealth();
            mob.heal((float) Math.clamp(left, 0, amount));
            if (mob.getHealth() <= before) {
                return false;
            }
            mob.setAttached(HEALED, healed + mob.getHealth() - before);
            return true;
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
            if (heal > 0
                    && time % HEAL_TICKS == 0
                    && feed(mob, values, Fight.flatHeal(mob, heal))) {
                Fx.burst(level, ParticleTypes.WITCH, mob.getEyePosition(), 10, 0.3, 0);
            }
        }
    }

    /** The more curses, the more marked. */
    @Override
    protected double mark(Mob mob, LivingEntity foe, Values values) {
        return Curse.marks(foe, values);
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

    /** A safe place farther from the threat that she could also have walked to in a line. */
    static Optional<Vec3> away(Mob mob, Vec3 threat, double distance) {
        Vec3 back = mob.position().subtract(threat).multiply(1, 0, 1).normalize();
        if (back.lengthSqr() == 0) {
            back = Vec3.directionFromRotation(0, mob.getYRot()).scale(-1);
        }
        double now = mob.position().distanceTo(threat);
        for (double share : SHARES) {
            for (double angle : ANGLES) {
                Vec3 way = Aim.fan(back, angle).scale(distance * share);
                for (int height : HEIGHTS) {
                    Vec3 spot =
                            new Vec3(
                                    mob.getX() + way.x,
                                    mob.getBlockY() + height,
                                    mob.getZ() + way.z);
                    if (spot.distanceTo(threat) >= now + 2 && safe(mob, spot)) {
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
            // Not the show the others put on: it would hide her from whoever stands beside her.
            Mob mob = attack.mob;
            ServerLevel level = attack.level();
            Vec3 middle = mob.getBoundingBox().getCenter();
            Fx.sound(level, middle, SoundEvents.WITCH_CELEBRATE, 3, 0.5);
            Fx.sound(level, middle, SoundEvents.ELDER_GUARDIAN_CURSE, 1.5, 0.7);
            Fx.shockwave(level, ParticleTypes.LARGE_SMOKE, mob.position().add(0, 0.2, 0), 32, 0.45);
            Fx.burst(level, theme.fading(1.2), middle, 8, 1.2, 0);
            Fx.burst(level, ParticleTypes.SQUID_INK, mob.position().add(0, 0.3, 0), 6, 1.5, 0.1);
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
                Body body = Body.of(mob);
                Vec3 hand =
                        body == null ? Aim.point(mob, 0, 2.2, 0.5) : body.at(mob, body.raised());
                Fx.burst(level, ParticleTypes.WITCH, hand, 4, 0.2, 0);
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
            Body body = Body.of(mob);
            Vec3 from =
                    body == null
                            ? reach(mob, 0.5, 1.9, 0.4)
                            : Aim.stop(mob, mob.getEyePosition(), body.at(mob, body.thrown()));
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
            // Shared, a circle for each player.
            List<LivingEntity> players = attack.shared();
            if (players.size() > 1) {
                if (attack.reachable()) {
                    attack.spots.clear();
                    for (LivingEntity player :
                            players.subList(0, Math.min(players.size(), Picks.SPREAD_MOST))) {
                        attack.spots.add(Aim.ground(attack.mob, player.position()));
                    }
                }
                return;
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
            Body body = Body.of(attack.mob);
            if (tick % 2 == 0 && body == null) {
                // The lantern stirs a ring of light over her.
                Vec3 over = attack.mob.position().add(0, 3.2, 0);
                Fx.dot(level, Fx.TOXIC.dust(1.3), Fx.around(over, 0.9, tick * 0.5));
                Fx.dot(level, ParticleTypes.WITCH, Fx.around(over, 0.9, tick * 0.5 + Math.PI));
            } else if (tick % 2 == 0) {
                // One hex after another gathers where her body shows it.
                int gathered = Math.min(3, 1 + 3 * tick / attack.windUp);
                for (int i = 0; i < gathered; i++) {
                    Vec3 at = body.at(attack.mob, body.casting().get(i));
                    Fx.burst(level, Fx.TOXIC.dust(1.3), at, 3, 0.2, 0);
                    Fx.dot(level, ParticleTypes.WITCH, at);
                }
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
            // She gets away from whoever is nearest, not only from her target.
            LivingEntity near = Picks.nearest(mob, target);
            return !mob.isPassenger()
                    && within(mob, near, values, "smoke_step_range")
                    && away(mob, near.position(), values.get("smoke_step_distance")).isPresent();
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
            LivingEntity near = Picks.nearest(mob, attack.target);
            Optional<Vec3> spot = away(mob, near.position(), attack.get("distance"));
            if (spot.isEmpty()) {
                return;
            }
            mob.getNavigation().stop();
            mob.teleportTo(spot.get().x, spot.get().y, spot.get().z);
            mob.lookAt(near, 180, 30);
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
            Body body = Body.of(mob);
            if (body == null) {
                return reach(mob, 1.35, 1.95, -0.12);
            }
            return Aim.stop(mob, mob.getEyePosition(), body.at(mob, body.ray()));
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
            float share = Fight.flatHeal(mob, Math.max(0, taken) * attack.get("heal_share"));
            Curse.feed(mob, attack.values, share);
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
            Body body = Body.of(attack.mob);
            Vec3 chest =
                    body == null
                            ? attack.mob.position().add(0, 1.4, 0)
                            : body.at(attack.mob, body.chest());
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
            Body body = Body.of(mob);
            Vec3 chest = body == null ? mob.position().add(0, 1.6, 0) : body.at(mob, body.chest());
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
            // Over a large body, or they would circle inside it.
            double over = Body.of(caster) == null ? 2.3 : caster.getBbHeight();
            double height = over + Math.min(age, 10) * 0.1 + Math.sin(age * 0.3 + angle) * 0.2;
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

    /**
     * Where her lantern hangs for those who see a plain witch: a green flame by her right shoulder.
     * It burns lower with each special move, so that the Reckoning can be seen coming.
     */
    private static final class Lantern {
        private static final AttachmentType<Float> BRIGHTNESS =
                AttachmentRegistry.create(SlopMobAffixes.id("hex_lantern"));
        private static final int SHOW_TICKS = 3;
        // Below this, one move or none is left.
        private static final float GUTTERING = 0.35F;
        private static final float LOWEST = 0.15F;

        static Vec3 at(Mob mob) {
            Body body = Body.of(mob);
            // A point grows with the boss by itself.
            return body == null ? Aim.point(mob, 0.2, 2.5, 0.8) : body.at(mob, body.lantern());
        }

        /** How much of it is left, from 0 when one more move puts it out to 1 when full. */
        private static double left(float brightness) {
            return (brightness - LOWEST) / (1 - LOWEST);
        }

        static void dim(Mob mob, int done, int limit) {
            float share = Math.min(1, (float) done / Math.max(1, limit));
            float brightness = 1 - share * (1 - LOWEST);
            mob.setAttached(BRIGHTNESS, brightness);
            BossPoses.glow(mob, brightness);
            ServerLevel level = (ServerLevel) mob.level();
            Vec3 at = at(mob);
            Fx.burst(level, ParticleTypes.SMOKE, at, 12, 0.15, 0.03);
            Fx.burst(level, Fx.TOXIC.fading(1.5), at, 8, 0.2, 0);
            Fx.sound(level, at, SoundEvents.FIRE_EXTINGUISH, 1, 0.6 + brightness);
        }

        /** It burns, full, as soon as she is in a fight. */
        static void smoulder(Mob mob, long time) {
            float brightness =
                    mob.getAttachedOrElse(BRIGHTNESS, mob.getTarget() != null ? 1F : -1F);
            if (brightness < 0 || time % SHOW_TICKS != 0) {
                return;
            }
            boolean gutters = brightness < GUTTERING;
            if (gutters && time % 30 == 0) {
                mob.playSound(SoundEvents.CANDLE_EXTINGUISH, 2, 0.5F);
            }
            // A dying flame flickers.
            double flicker = gutters && mob.getRandom().nextBoolean() ? 0.4 : 1;
            flame((ServerLevel) mob.level(), at(mob), left(brightness) * flicker);
            if (gutters) {
                Fx.burst((ServerLevel) mob.level(), ParticleTypes.SMOKE, at(mob), 2, 0.1, 0);
            }
        }

        /**
         * A tongue of flame, whose height and width tell how much is left. Small motes, many of
         * them: large ones linger for seconds and would hide that it has shrunk.
         */
        static void flame(ServerLevel level, Vec3 at, double left) {
            double height = 0.12 + 0.95 * left * Math.sqrt(left);
            double width = 0.05 + 0.2 * left;
            for (double up = 0; up <= height; up += 0.14) {
                double spread = width * (1 - up / (height + 0.1));
                Fx.burst(level, Fx.TOXIC.dust(1.2), at.add(0, up, 0), 4, spread * 0.6, 0);
            }
        }

        static void relit(Mob mob) {
            mob.removeAttached(BRIGHTNESS);
        }
    }

    /**
     * Her weak state. The lantern is dark: every curse on those nearby tears loose and flies back
     * to her, and the more there are, the harder she is hit. She only flees until she has relit it.
     */
    private static final class Reckoning extends Exposure {
        private static final int FLIGHT_TICKS = 20;
        private static final int TRAIL_TICKS = 30;
        private static final int MOST_SHOWN = 20;
        private static final double FLEE_SPEED = 1.25;

        /** A curse on its way back. */
        private record Wisp(Vec3 from, int leaves) {}

        /** The smoke from where she was to where she went. */
        private record Trail(Vec3 from, Vec3 to, int born) {}

        private final List<Wisp> wisps = new ArrayList<>();
        private final List<Trail> trails = new ArrayList<>();
        private final List<Entity> orbs = new ArrayList<>();
        // Those that came back and are still on her.
        private int curses;
        private double groupNeed;
        // How many shares of her health she has lost.
        private int shares;
        // Until this age she stands, out of breath from a step.
        private int breathUntil;
        // She can't heal above this.
        private float ceiling;

        private int relightTicks() {
            return Math.min(length(), values.ticks("reckoning_relight_seconds"));
        }

        private boolean relighting() {
            return remaining() <= relightTicks();
        }

        @Override
        Control control() {
            return relighting() || age() < breathUntil ? Control.HELD : Control.STEERED;
        }

        /** She runs from whoever is nearest, whoever hurt her. */
        @Override
        boolean followsAggro() {
            return false;
        }

        @Override
        double damageMultiplier(DamageSource source) {
            double opening =
                    values.get("vulnerable_damage_multiplier")
                            + curses * values.get("reckoning_per_curse");
            return Math.min(values.get("reckoning_max_multiplier"), opening);
        }

        @Override
        void begin() {
            groupNeed = Fight.threshold(mob);
            ceiling = mob.getHealth();
            double range = values.get("reckoning_range");
            for (LivingEntity victim : Foes.in(mob, mob.getBoundingBox().inflate(range))) {
                int marks = Curse.marks(victim, values);
                if (marks == 0 || mob.distanceTo(victim) > range) {
                    continue;
                }
                victim.removeEffect(MobEffects.UNLUCK);
                // Over their head, so that their view stays free.
                Vec3 over = victim.position().add(0, victim.getBbHeight() + 0.6, 0);
                for (int i = 0; i < marks; i++) {
                    wisps.add(new Wisp(over, i * 3));
                }
                curses += marks;
                Fx.burst(level(), Fx.TOXIC.fading(1), over, 5, 0.1, 0);
                Fx.sound(level(), over, SoundEvents.SOUL_ESCAPE.value(), 3, 0.6);
            }
            Lantern.relit(mob);
            loop("reckoning");
            glow(0);
            Vec3 lantern = lantern();
            Fx.burst(level(), ParticleTypes.SMOKE, lantern, 10, 0.15, 0.03);
            Fx.sound(level(), lantern, SoundEvents.FIRE_EXTINGUISH, 2, 0.5);
            Fx.sound(level(), lantern, SoundEvents.ELDER_GUARDIAN_CURSE, 2, 0.5);
        }

        @Override
        void tick(int age) {
            // Nothing heals her now.
            if (mob.getHealth() > ceiling) {
                mob.setHealth(ceiling);
            }
            ceiling = mob.getHealth();
            fly(age);
            circle(age);
            if (age % 3 == 0) {
                showTrails(age);
            }
            if (relighting()) {
                relight();
            } else {
                flee(age);
            }
        }

        private Vec3 lantern() {
            return Lantern.at(mob);
        }

        private Vec3 middle() {
            return mob.position().add(0, grown(1.2), 0);
        }

        private void fly(int age) {
            for (Wisp wisp : wisps) {
                double along = (double) (age - wisp.leaves()) / FLIGHT_TICKS;
                if (along < 0 || along > 1) {
                    continue;
                }
                Vec3 at = wisp.from().lerp(middle(), along).add(0, Math.sin(along * Math.PI), 0);
                Fx.dot(level(), Fx.TOXIC.fading(1), at);
                if (age % 4 == 0 && along > 0.3) {
                    Fx.dot(level(), ParticleTypes.SCULK_SOUL, at);
                }
                if (age - wisp.leaves() == FLIGHT_TICKS) {
                    Fx.burst(level(), ParticleTypes.ENCHANT, at, 12, 0.3, 0.5);
                    Fx.sound(level(), at, SoundEvents.AMETHYST_BLOCK_CHIME, 2, 0.5 + age / 40.0);
                }
            }
        }

        /**
         * The curses circle her, so that the size of the opening can be seen. They are things, not
         * particles, which would blur into one cloud: each can be counted.
         */
        private void circle(int age) {
            int flying =
                    (int) wisps.stream().filter(wisp -> age - wisp.leaves() < FLIGHT_TICKS).count();
            int count = Math.max(0, Math.min(MOST_SHOWN, curses - flying));
            while (orbs.size() > count) {
                Entity orb = orbs.removeLast();
                Fx.burst(level(), ParticleTypes.ITEM_SLIME, orb.position(), 8, 0.1, 0);
                orb.discard();
            }
            while (orbs.size() < count) {
                orbs.add(place(orb()));
            }
            for (int i = 0; i < count; i++) {
                double angle = age * 0.08 + Math.PI * 2 * i / count;
                // About her head, where they stand out against the sky.
                Vec3 round = mob.position().add(0, grown(i % 2 == 0 ? 2.2 : 2.7), 0);
                orbs.get(i).setPos(Fx.around(round, grown(1.5), angle));
            }
        }

        private Entity orb() {
            CompoundTag item = new CompoundTag();
            item.putString("id", "minecraft:slime_ball");
            item.putInt("count", 1);
            CompoundTag light = new CompoundTag();
            light.putInt("sky", 15);
            light.putInt("block", 15);
            CompoundTag data = new CompoundTag();
            data.put("item", item);
            data.put("brightness", light);
            data.putString("billboard", "center");
            data.putString("item_display", "ground");
            // So that it glides from place to place instead of jumping.
            data.putInt("teleport_duration", 2);
            Display.ItemDisplay orb = EntityType.ITEM_DISPLAY.create(level());
            orb.load(data);
            orb.setPos(middle());
            return orb;
        }

        private void flee(int age) {
            LivingEntity threat = null;
            double range = values.get("reckoning_range");
            for (LivingEntity foe : Foes.in(mob, mob.getBoundingBox().inflate(range))) {
                if (threat == null || mob.distanceToSqr(foe) < mob.distanceToSqr(threat)) {
                    threat = foe;
                }
            }
            if (threat == null) {
                mob.getNavigation().stop();
                return;
            }
            if (age % 25 == 5) {
                mob.playSound(SoundEvents.WITCH_HURT, 2.5F, 1.5F);
            }
            if (age < breathUntil) {
                if (breathUntil - age == values.ticks("reckoning_breath_seconds") / 2) {
                    pant();
                }
                return;
            }
            // The first comes halfway, so that whoever is beside her gets a blow in first.
            int every = Math.max(1, values.ticks("reckoning_step_seconds"));
            if (age % every == every / 2 && step(threat.position(), age)) {
                return;
            }
            if (age % 10 == 1 || mob.getNavigation().isDone()) {
                // She walks only where she could also step to, so never toward a drop.
                away(mob, threat.position(), grown(values.get("reckoning_step_range")))
                        .ifPresent(to -> mob.getNavigation().moveTo(to.x, to.y, to.z, FLEE_SPEED));
            }
        }

        private boolean step(Vec3 threat, int age) {
            Optional<Vec3> spot =
                    mob.isPassenger()
                            ? Optional.empty()
                            : away(mob, threat, grown(values.get("reckoning_step_range")));
            if (spot.isEmpty()) {
                return false; // cornered
            }
            Vec3 from = mob.position();
            mob.getNavigation().stop();
            mob.teleportTo(spot.get().x, spot.get().y, spot.get().z);
            // Or her run would carry her on while she should stand.
            mob.setDeltaMovement(Vec3.ZERO);
            // Lighter than the move's puff, which would hide her from whoever follows.
            smoke(from);
            smoke(spot.get());
            mob.playSound(SoundEvents.WITCH_HURT, 3, 1.7F);
            trails.add(new Trail(from, spot.get(), age));
            // The opening for whoever follows her: she has to catch her breath.
            breathUntil = age + values.ticks("reckoning_breath_seconds");
            if (breathUntil > age) {
                pant();
            }
            return true;
        }

        private void pant() {
            mob.playSound(SoundEvents.WOLF_PANT, 3, 0.6F);
            Body body = Body.of(mob);
            // Her head hangs. White breath, as green would look like her lantern burning.
            Vec3 mouth =
                    body == null
                            ? Aim.point(mob, 0.6, 1.7, 0)
                            : body.at(mob, body.face().multiply(1.5, 0.6, 1));
            Fx.burst(level(), ParticleTypes.CLOUD, mouth, 5, 0.1, 0.02);
        }

        private void smoke(Vec3 foot) {
            Fx.column(level(), ParticleTypes.SMOKE, foot, 2.4, 1, 30, 0.02);
            Fx.column(level(), ParticleTypes.WITCH, foot, 2.4, 1, 10, 0);
            Fx.sound(level(), foot, SoundEvents.ILLUSIONER_MIRROR_MOVE, 2, 0.6);
        }

        /** A line of smoke with a green head, which points where she went. */
        private void showTrails(int age) {
            trails.removeIf(trail -> age - trail.born() > TRAIL_TICKS);
            for (Trail trail : trails) {
                Vec3 from = trail.from().add(0, 0.4, 0);
                Vec3 to = trail.to().add(0, 0.4, 0);
                Fx.line(level(), SOOT.dust(1.4), from, to, 0.45);
                Fx.line(level(), ParticleTypes.SMOKE, from, to, 0.7);
                Vec3 back = from.subtract(to).multiply(1, 0, 1).normalize();
                Vec3 tip = to.add(back.scale(1));
                for (int side : new int[] {-35, 35}) {
                    Vec3 end = tip.add(Aim.fan(back, side).scale(1.2));
                    Fx.line(level(), Fx.TOXIC.dust(1.4), tip, end, 0.25);
                }
            }
        }

        private void relight() {
            int ticks = relightTicks();
            int done = ticks - remaining();
            Vec3 lantern = lantern();
            if (done == 0) {
                mob.getNavigation().stop();
                play("relight", ticks * 4 / 5, ticks + 5);
                mob.playSound(SoundEvents.FLINTANDSTEEL_USE, 3, 0.5F);
                mob.playSound(SoundEvents.WITCH_AMBIENT, 2, 0.6F);
            }
            double brightness = (double) done / ticks;
            glow((float) brightness);
            if (done % 3 == 0) {
                Lantern.flame(level(), lantern, brightness);
                Fx.burst(level(), ParticleTypes.SOUL_FIRE_FLAME, lantern, 2, 0.1, 0.01);
                Fx.gather(level(), ParticleTypes.SNEEZE, lantern, 1.5, 4);
            }
            if (done % 10 == 5) {
                Fx.sound(level(), lantern, SoundEvents.FLINTANDSTEEL_USE, 2, 0.6 + brightness);
            }
        }

        /** Each share of her health knocks a curse off her, and makes her drop a potion. */
        @Override
        void hurt(DamageSource source, float lost) {
            double share = mob.getMaxHealth() * values.get("reckoning_health_step") * groupNeed;
            int now = share > 0 ? (int) (taken() / share) : 0;
            if (now <= shares) {
                return;
            }
            curses = Math.max(0, curses - (now - shares));
            shares = now;
            Fx.burst(level(), Fx.TOXIC.fading(2), middle(), 20, 0.5, 0);
            Fx.sound(level(), middle(), SoundEvents.ITEM_BREAK, 2, 0.6);
            new Spill(mob, mob.position(), grown(values.get("reckoning_cloud_radius")), values)
                    .open();
        }

        @Override
        void end(Ending ending) {
            Lantern.relit(mob);
            if (ending != Ending.CUT_SHORT) {
                Vec3 lantern = lantern();
                Fx.burst(level(), Fx.TOXIC.fading(2.5), lantern, 30, 0.4, 0);
                Fx.burst(level(), ParticleTypes.SOUL_FIRE_FLAME, lantern, 16, 0.1, 0.05);
                Fx.sound(level(), lantern, SoundEvents.FIRECHARGE_USE, 2, 0.8);
                Fx.sound(level(), lantern, SoundEvents.WITCH_CELEBRATE, 2, 0.6);
            }
        }
    }

    /** The potion she drops when hit hard: it starts to burn a second after it breaks. */
    private static final class Spill extends Zone {
        private static final int BITE_TICKS = 20;

        private final double damage;

        private Spill(Mob caster, Vec3 center, double radius, Values values) {
            super(caster, center, radius, values.ticks("reckoning_cloud_seconds"), BITE_TICKS);
            this.damage = values.get("reckoning_cloud_damage");
            Fx.sound(level, center, SoundEvents.SPLASH_POTION_BREAK, 2, 0.5);
            Fx.burst(level, ParticleTypes.ITEM_SLIME, center.add(0, 0.3, 0), 20, radius / 3, 0);
        }

        @Override
        protected void show() {
            if (age % 4 == 1) {
                Vec3 ground = center.add(0, 0.15, 0);
                Fx.ring(level, Fx.TOXIC.dust(1.5), ground, radius, (int) (radius * 8), age * 0.1);
                // Thin until it bites.
                int puffs = age < BITE_TICKS ? 3 : 14;
                Fx.burst(level, Fx.TOXIC.fading(2), center.add(0, 0.6, 0), puffs, radius / 2, 0);
                Fx.burst(
                        level,
                        ParticleTypes.WITCH,
                        center.add(0, 0.5, 0),
                        puffs / 3,
                        radius / 2,
                        0);
            }
            if (age == BITE_TICKS) {
                Fx.sound(level, center, SoundEvents.BREWING_STAND_BREW, 2, 0.6);
            }
        }

        @Override
        protected void touch(LivingEntity victim) {
            Foes.hurt(caster, victim, damage, false);
        }
    }
}
