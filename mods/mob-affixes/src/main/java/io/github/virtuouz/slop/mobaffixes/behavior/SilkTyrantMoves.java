package io.github.virtuouz.slop.mobaffixes.behavior;

import com.mojang.serialization.Codec;
import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.miniboss.BossPoses;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.MobLooks;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Silk Tyrant: a hunter of whoever is caught. A foe standing in a cobweb or slowed by her silk
 * is prey: pale threads cling to it, she goes for it first, and her slash and pounce hurt it more.
 * Her weak state is a {@link Cocoon} she spins to heal.
 */
final class SilkTyrantMoves extends MoveSet {
    static final double SIZE = 1.2;

    // On the foe, while the slowness from her silk lasts.
    private static final String SNARED = "silk_tyrant.snared";
    private static final String CAUGHT_CUE = "silk_tyrant.caught";
    private static final int PREY_TICKS = 4;
    // The Maw's arrival, as long as its animation.
    private static final int ARRIVAL_TICKS = 50;
    // As long as her body takes to rise again, which her strand has to follow.
    private static final int REEL_TICKS = 10;
    private static final String REEL_CUE = "silk_tyrant.reel";
    private static final int TAP_TICKS = 6;
    private static final AttachmentType<Boolean> LOWERED =
            AttachmentRegistry.create(SlopMobAffixes.id("silk_tyrant_lowered"));
    private static final AttachmentType<Boolean> REELING =
            AttachmentRegistry.create(SlopMobAffixes.id("silk_tyrant_reeling"));
    // The health her cocoons have given back, which is capped for the whole of her life.
    private static final AttachmentType<Float> COCOON_HEALED =
            AttachmentRegistry.createPersistent(SlopMobAffixes.id("cocoon_healed"), Codec.FLOAT);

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
                        new Ambush()));
    }

    @Override
    protected Exposure newExposure() {
        return new Cocoon();
    }

    @Override
    public void tick(Mob mob, Values values) {
        if (mob.tickCount % PREY_TICKS == 0) {
            hunt(mob, values);
        }
        super.tick(mob, values);
        if (isMaw(mob)) {
            reel(mob);
            tap(mob);
        }
    }

    @Override
    protected int arrivalTicks(Mob mob) {
        return isMaw(mob) ? ARRIVAL_TICKS : 0;
    }

    @Override
    protected void arriving(Mob mob) {
        Fx.sound((ServerLevel) mob.level(), mob.position(), SoundEvents.SPIDER_AMBIENT, 3, 0.4);
    }

    /** The one that stands on stilts, whose body and model differ from the Matriarch's. */
    private static boolean isMaw(Mob mob) {
        return AffixedMobs.get(mob).tier() == Tier.NETHER_STAR;
    }

    /** Her body rises as soon as a move ends, and her strand is drawn in with it. */
    private static void reel(Mob mob) {
        if (Behaviors.isAttacking(mob) || Behaviors.isExposed(mob)) {
            mob.setAttached(LOWERED, true);
            if (mob.removeAttached(REELING) != null) {
                BossPoses.loop(mob, "");
            }
        } else if (mob.removeAttached(LOWERED) != null) {
            mob.setAttached(REELING, true);
            Cooldowns.start(mob, REEL_CUE, REEL_TICKS);
            BossPoses.loop(mob, "reel");
        } else if (mob.hasAttached(REELING) && Cooldowns.ready(mob, REEL_CUE)) {
            mob.removeAttached(REELING);
            BossPoses.loop(mob, "");
        }
    }

    /** Eight thin feet: many light taps, where the other bosses have one heavy step. */
    private static void tap(Mob mob) {
        if (mob.onGround() && mob.walkAnimation.speed() > 0.1F && mob.tickCount % TAP_TICKS < 3) {
            double pitch = 1.3 + mob.getRandom().nextDouble() * 0.5;
            Fx.sound(
                    (ServerLevel) mob.level(), mob.position(), SoundEvents.SPIDER_STEP, 0.6, pitch);
        }
    }

    @Override
    protected double mark(Mob mob, LivingEntity foe, Values values) {
        return isPrey(foe) ? 1 : 0;
    }

    /** Whoever is caught comes first, except for the spit that catches them. */
    @Override
    protected boolean prefersMarked(Move move) {
        return !move.name().equals("silk_spit");
    }

    /** Whether it is caught. Milk ends the slowness, and with it this. */
    private static boolean isPrey(LivingEntity foe) {
        if (!Cooldowns.ready(foe, SNARED) && foe.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)) {
            return true;
        }
        return BlockPos.betweenClosedStream(foe.getBoundingBox().deflate(1.0E-4))
                .anyMatch(pos -> foe.level().getBlockState(pos).is(Blocks.COBWEB));
    }

    /** What to multiply the damage of a slash or a pounce on this foe by. */
    private static double preyBonus(LivingEntity foe, Values values) {
        return isPrey(foe) ? values.get("prey_damage_multiplier") : 1;
    }

    /** Shows who is caught, and turns to the nearest of them. */
    private static void hunt(Mob mob, Values values) {
        ServerLevel level = (ServerLevel) mob.level();
        LivingEntity nearest = null;
        AABB around = mob.getBoundingBox().inflate(values.get("prey_range"));
        for (LivingEntity foe : Foes.in(mob, around)) {
            if (!isPrey(foe)) {
                continue;
            }
            cling(level, foe, mob.tickCount);
            if (Cooldowns.use(foe, CAUGHT_CUE, 60)) {
                Fx.sound(level, foe.position(), SoundEvents.TRIPWIRE_CLICK_ON, 2, 0.5);
                Fx.sound(level, foe.position(), SoundEvents.SPIDER_AMBIENT, 1.5, 1.6);
            }
            if (mob.hasLineOfSight(foe)
                    && (nearest == null || mob.distanceToSqr(foe) < mob.distanceToSqr(nearest))) {
                nearest = foe;
            }
        }
        // In the middle of a move she doesn't turn yet, but the claim stays.
        if (nearest != null) {
            LivingEntity prey = nearest;
            Aggro.claim(mob, prey, PREY_TICKS, () -> isPrey(prey));
        }
    }

    /** Pale threads that tie it to the ground. */
    private static void cling(ServerLevel level, LivingEntity foe, int tick) {
        Vec3 foot = foe.position().add(0, 0.05, 0);
        Vec3 middle = foot.add(0, foe.getBbHeight() * 0.6, 0);
        for (int i = 0; i < 3; i++) {
            double angle = tick * 0.02 + Math.PI * 2 * i / 3;
            Fx.line(level, SILK.dust(1.1), middle, Fx.around(foot, 1.2, angle), 0.25);
        }
        Fx.burst(level, ParticleTypes.WHITE_ASH, middle, 4, 0.3, 0);
    }

    /** Where its fangs are. */
    private static Vec3 mouth(Mob mob) {
        // The Maw's faces, with her body lowered as it is when she spits.
        return isMaw(mob) ? Aim.point(mob, 0.4, 0.4, 0) : Aim.point(mob, 1.0, 0.55, 0);
    }

    /** Where the cocoons sit, and where its threads come from. */
    private static Vec3 back(Mob mob) {
        // For the Maw, the top of the knot.
        return isMaw(mob) ? Aim.point(mob, 0, 0.9, 0) : Aim.point(mob, -0.8, 1.2, 0);
    }

    private static void sound(Attack attack, SoundEvent sound, double volume, double pitch) {
        Fx.sound(attack.level(), attack.mob.position(), sound, volume, pitch);
    }

    /**
     * The player in the fight she minds most: for now the nearest, or else her target. In a method
     * of its own, so that it can ask for more than distance later.
     */
    private static @Nullable LivingEntity threat(Mob mob, Values values) {
        return Foes.in(mob, mob.getBoundingBox().inflate(values.get("prey_range"))).stream()
                .min(Comparator.comparingDouble(mob::distanceToSqr))
                .orElse(mob.getTarget());
    }

    /**
     * She wraps herself up to heal. Damage from anyone, added up, tears her out onto her back. Left
     * alone the cocoon bursts, throws webs and she attacks at once.
     */
    private static final class Cocoon extends Exposure {
        private enum Stage {
            SPINNING,
            WOUND,
            TORN
        }

        private static final String WRAPPED = "wrapped";
        private static final String SPLIT_1 = "cocoon_split_1";
        private static final String SPLIT_2 = "cocoon_split_2";
        private static final int BACK_TICKS = 20;
        private static final int HEAL_TICKS = 20;
        // How long before it bursts she starts to break out. She can still be torn out of it.
        private static final int HATCH_TICKS = 24;
        // How bright her cocoon's veins are between heals, and while they can't happen.
        private static final float RESTING = 0.15F;
        private static final float STALLED = 0;

        private Stage stage = Stage.SPINNING;
        private Vec3 back = Vec3.ZERO;
        private float torn;
        // Set as she starts, so that it doesn't move while players tear at her.
        private double groupNeed;
        private float flare;
        private int healIn = HEAL_TICKS;
        private int paused;
        private boolean hatching;

        @Override
        Control control() {
            return Control.HELD;
        }

        @Override
        int length() {
            return values.ticks("cocoon_spin_seconds") + values.ticks("vulnerable_seconds");
        }

        @Override
        double damageMultiplier(DamageSource source) {
            return switch (stage) {
                case SPINNING -> 1;
                case WOUND -> values.get("vulnerable_damage_multiplier");
                case TORN -> values.get("cocoon_stun_damage_multiplier");
            };
        }

        /** How much damage tears it open. The only place, so that it can grow with a group. */
        private float breakDamage() {
            return (float)
                    (mob.getMaxHealth() * values.get("cocoon_break_percent") / 100 * groupNeed);
        }

        @Override
        void begin() {
            groupNeed = Fight.threshold(mob);
            LivingEntity threat = threat(mob, values);
            Vec3 away = Vec3.directionFromRotation(0, mob.getYRot()).scale(-1);
            if (threat != null) {
                face(threat.position());
                away = mob.position().subtract(threat.position()).multiply(1, 0, 1).normalize();
            }
            back = away.scale(grown(values.get("cocoon_back_blocks")) / BACK_TICKS);
            int spin = values.ticks("cocoon_spin_seconds");
            play("cocoon_spin", spin, spin);
            loop("cocoon");
            glow(RESTING);
            sound(SoundEvents.SPIDER_AMBIENT, 2, 0.5);
        }

        @Override
        void tick(int age) {
            int spin = values.ticks("cocoon_spin_seconds");
            if (stage == Stage.SPINNING) {
                spin(age, spin);
            } else if (stage == Stage.WOUND) {
                stay();
            } else if (age % 5 == 0) {
                dazed();
            }
        }

        private void spin(int age, int spin) {
            if (age <= BACK_TICKS) {
                backAway();
            }
            // The thread winds up around her.
            double up = Math.min(1, (double) age / spin);
            for (int i = 0; i < 3; i++) {
                double angle = age * 0.6 + Math.PI * 2 * i / 3;
                Fx.dot(level(), SILK.dust(1.6), shell(angle, up * 2 - 1));
            }
            if (age % 4 == 0) {
                sound(SoundEvents.WOOL_PLACE, 2, 0.6 + up * 0.6);
                sound(SoundEvents.TRIPWIRE_CLICK_ON, 1.5, 0.5 + up);
            }
            if (age >= spin) {
                stage = Stage.WOUND;
                // A look with a cocoon of its own draws that in her place.
                MobLooks.mark(mob, WRAPPED, true);
                sound(SoundEvents.WOOL_BREAK, 2, 0.5);
                Fx.burst(level(), COBWEB, middle(), 30, mob.getBbWidth() * 0.4, 0.05);
                drawShell();
            }
        }

        /** Backwards along the ground, and never over a drop. */
        private void backAway() {
            Vec3 ahead = mob.position().add(back).add(back.normalize().scale(mob.getBbWidth() / 2));
            if (overGround(mob, ahead)) {
                mob.move(MoverType.SELF, back);
            }
        }

        /** The cocoon bulges and one leg comes through, as a warning of the burst. */
        private void hatch() {
            hatching = true;
            // The cocoon and what comes out of it are now drawn together.
            MobLooks.mark(mob, WRAPPED, false);
            play("cocoon_hatch", HATCH_TICKS, HATCH_TICKS);
            sound(SoundEvents.SPIDER_AMBIENT, 2.5, 0.4);
        }

        private void stay() {
            if (!hatching && remaining() <= HATCH_TICKS) {
                hatch();
            }
            if (hatching && remaining() % 6 == 0) {
                sound(SoundEvents.WOOL_BREAK, 2, 0.5 + 0.02 * (HATCH_TICKS - remaining()));
                Fx.burst(level(), COBWEB, middle(), 14, mob.getBbWidth() * 0.4, 0.1);
            }
            boolean burning = mob.isOnFire();
            if (age() % 10 == 0) {
                drawShell();
                // The heartbeat of the thing inside.
                sound(SoundEvents.WARDEN_HEARTBEAT, 1.5, 1.2);
            }
            if (burning && age() % 4 == 0) {
                Fx.burst(level(), ParticleTypes.FLAME, middle(), 6, mob.getBbWidth() * 0.4, 0.02);
                Fx.burst(
                        level(),
                        ParticleTypes.LARGE_SMOKE,
                        middle().add(0, mob.getBbHeight() / 2, 0),
                        4,
                        0.4,
                        0.02);
            }
            boolean healing = false;
            if (paused > 0) {
                paused--;
            } else if (!burning) {
                healing = true;
                if (--healIn <= 0) {
                    healIn = HEAL_TICKS;
                    heal();
                }
            }
            if (age() % 3 == 0) {
                flare = Math.max(0, flare - 0.25F);
                float base = healing && mayHeal() > 0 ? RESTING : STALLED;
                glow(base + (1 - base) * flare);
            }
        }

        /** The health her cocoons may still give back. */
        private float mayHeal() {
            double cap = mob.getMaxHealth() * values.get("cocoon_heal_cap_percent") / 100;
            return (float) Math.max(0, cap - mob.getAttachedOrElse(COCOON_HEALED, 0F));
        }

        private void heal() {
            float amount = (float) (mob.getMaxHealth() * values.get("cocoon_heal_percent") / 100);
            amount = Math.min(Math.min(amount, mayHeal()), mob.getMaxHealth() - mob.getHealth());
            if (amount <= 0) {
                return;
            }
            mob.heal(amount);
            mob.setAttached(COCOON_HEALED, mob.getAttachedOrElse(COCOON_HEALED, 0F) + amount);
            flare = 1;
            glow(1);
            if (!hatching) {
                play("cocoon_heal", 4, 14);
            }
            sound(SoundEvents.AMETHYST_BLOCK_CHIME, 3, 0.5);
            sound(SoundEvents.BEACON_AMBIENT, 2, 1.8);
            for (int i = 0; i < 16; i++) {
                double angle = Math.PI * i / 8;
                Fx.dot(level(), SILK.dust(2), shell(angle, -0.6));
            }
            Fx.burst(
                    level(),
                    ParticleTypes.END_ROD,
                    middle().add(0, mob.getBbHeight() * 0.4, 0),
                    8,
                    mob.getBbWidth() * 0.35,
                    0.04);
        }

        @Override
        void hurt(DamageSource source, float lost) {
            if (stage != Stage.WOUND) {
                return;
            }
            paused = values.ticks("cocoon_hit_pause_seconds");
            double weight = mob.isOnFire() ? values.get("cocoon_fire_hit_factor") : 1;
            torn += (float) (lost * weight);
            double part = Math.min(1, torn / breakDamage());
            // Scraps fly and the sound climbs the closer it is to giving way.
            Fx.burst(level(), COBWEB, middle(), 8 + (int) (20 * part), 0.6, 0.1);
            sound(SoundEvents.WOOL_BREAK, 2, 0.6 + part);
            sound(SoundEvents.TRIPWIRE_CLICK_OFF, 2, 0.5 + part);
            if (part >= 1) {
                tear();
                return;
            }
            MobLooks.mark(mob, SPLIT_1, part >= 1 / 3.0);
            MobLooks.mark(mob, SPLIT_2, part >= 2 / 3.0);
            if (part >= 0.5) {
                loop("cocoon_frayed");
            }
        }

        private void tear() {
            stage = Stage.TORN;
            unwrap();
            setRemaining(values.ticks("cocoon_stun_seconds"));
            play("cocoon_torn", 8, 32);
            loop("cocoon_back");
            glow(1);
            sound(SoundEvents.SPIDER_DEATH, 2, 0.6);
            sound(SoundEvents.WOOL_BREAK, 3, 0.5);
            sound(SoundEvents.TURTLE_EGG_CRACK, 3, 0.5);
            Fx.burst(level(), COBWEB, middle(), 120, mob.getBbWidth() * 0.5, 0.3);
            Fx.burst(level(), ParticleTypes.POOF, middle(), 25, mob.getBbWidth() * 0.4, 0.1);
        }

        /** She is drawn again. The cocoon goes first, so that no frame shows it whole again. */
        private void unwrap() {
            MobLooks.mark(mob, WRAPPED, false);
            MobLooks.mark(mob, SPLIT_1, false);
            MobLooks.mark(mob, SPLIT_2, false);
        }

        /** Stars over her while she can't get up. */
        private void dazed() {
            Vec3 above = mob.position().add(0, mob.getBbHeight() + 0.5, 0);
            for (int i = 0; i < 3; i++) {
                double angle = age() * 0.2 + Math.PI * 2 * i / 3;
                Fx.dot(
                        level(),
                        ParticleTypes.CRIT,
                        Fx.around(above, mob.getBbWidth() * 0.4, angle));
            }
            if (age() % 20 == 0) {
                sound(SoundEvents.SPIDER_HURT, 1.5, 1.5);
            }
        }

        private Vec3 middle() {
            return mob.position().add(0, mob.getBbHeight() * 0.55, 0);
        }

        /** A point on the egg of silk around her. Height runs from -1 at the foot to 1. */
        private Vec3 shell(double angle, double height) {
            double wide = mob.getBbWidth() * 0.9 * Math.sqrt(1 - height * height * 0.7);
            return Fx.around(middle(), wide, angle).add(0, height * mob.getBbHeight() * 0.9, 0);
        }

        /** The cocoon as players without the mod see it. */
        private void drawShell() {
            for (int ring = -1; ring <= 1; ring++) {
                for (int i = 0; i < 8; i++) {
                    double angle = Math.PI * i / 4 + ring * 0.4 + age() * 0.03;
                    Fx.dot(level(), SILK.dust(0.9), shell(angle, ring * 0.7));
                }
            }
            Fx.dot(level(), SILK.dust(1.2), shell(0, 1));
            Fx.burst(level(), ParticleTypes.ITEM_COBWEB, middle(), 4, 0.5, 0);
        }

        private void sound(SoundEvent sound, double volume, double pitch) {
            Fx.sound(level(), mob.position(), sound, volume, pitch);
        }

        private void face(Vec3 at) {
            Vec3 way = at.subtract(mob.position());
            float yaw = (float) Math.toDegrees(Math.atan2(-way.x, way.z));
            mob.setYRot(yaw);
            mob.setYHeadRot(yaw);
            mob.setYBodyRot(yaw);
        }

        @Override
        void end(Ending ending) {
            unwrap();
            if (ending == Ending.CUT_SHORT) {
                return;
            }
            if (stage == Stage.TORN) {
                playAfter("cocoon_rise", 12, 28);
                sound(SoundEvents.SPIDER_AMBIENT, 2, 0.6);
                return;
            }
            burst();
            playAfter("cocoon_burst", 2, 30);
            LivingEntity threat = threat(mob, values);
            if (threat != null) {
                mob.setTarget(threat);
                face(threat.position());
            }
        }

        private void burst() {
            sound(SoundEvents.GENERIC_EXPLODE.value(), 1, 1.8);
            sound(SoundEvents.WOOL_BREAK, 3, 0.5);
            sound(SoundEvents.RAVAGER_ROAR, 1.5, 1.7);
            Fx.burst(level(), COBWEB, middle(), 100, mob.getBbWidth() * 0.5, 0.4);
            Fx.shockwave(level(), ParticleTypes.POOF, mob.position().add(0, 0.3, 0), 30, 0.4);
            List<BlockPos> spots = webSpots();
            Util.shuffle(spots, mob.getRandom());
            int left = values.whole("cocoon_burst_webs");
            for (BlockPos pos : spots) {
                if (left > 0
                        && TemporaryWebs.place(level(), pos, values.ticks("cocoon_web_seconds"))) {
                    Vec3 at = Vec3.atCenterOf(pos);
                    Fx.line(level(), SILK.dust(0.9), middle(), at, 0.4);
                    Fx.burst(level(), COBWEB, at, 10, 0.3, 0.05);
                    left--;
                }
            }
        }

        /** Air with a floor under it, around her but not inside her. */
        private List<BlockPos> webSpots() {
            double far = grown(values.get("cocoon_burst_radius"));
            double near = mob.getBbWidth() / 2 + 0.5;
            List<BlockPos> spots = new ArrayList<>();
            int reach = (int) Math.ceil(far);
            BlockPos feet = BlockPos.containing(mob.position().add(0, 0.1, 0));
            for (int x = -reach; x <= reach; x++) {
                for (int z = -reach; z <= reach; z++) {
                    BlockPos column = feet.offset(x, 0, z);
                    double out =
                            Vec3.atBottomCenterOf(column)
                                    .subtract(mob.position())
                                    .horizontalDistance();
                    if (out < near || out > far) {
                        continue;
                    }
                    for (int y = 1; y >= -2; y--) {
                        BlockPos pos = column.above(y);
                        BlockPos floor = pos.below();
                        if (level().getBlockState(pos).isAir()
                                && level().getBlockState(floor)
                                        .isFaceSturdy(level(), floor, Direction.UP)) {
                            spots.add(pos);
                            break;
                        }
                    }
                }
            }
            return spots;
        }
    }

    /** The two forelegs, cutting whatever is in front. */
    private static final class Slash extends Move {
        private static final int LOCK_TICKS = 3;
        // The cosine of how far to the side the blades reach.
        private static final double ARC = 0.35;
        private static final int MAW_RECOVERY = 30;

        private Slash() {
            super("slash", 24);
        }

        /** The Maw heaves far more weight about, and is slower and harder for it. */
        private static String name(Mob mob, String value) {
            return isMaw(mob) ? "slash_maw_" + value : "slash_" + value;
        }

        @Override
        int windUp(Mob mob, Values values) {
            return values.ticks(name(mob, "windup_seconds"));
        }

        @Override
        int recovery(Attack attack) {
            return isMaw(attack.mob)
                    ? (int) Math.round(MAW_RECOVERY / attack.speed)
                    : super.recovery(attack);
        }

        /** How hard it cuts this foe, as a share of her attack damage. */
        private static double damage(Mob mob, LivingEntity foe, Values values) {
            double damage = values.get(name(mob, "damage"));
            if (isMaw(mob) && isPrey(foe)) {
                return damage * values.get("slash_maw_prey_damage_multiplier");
            }
            return damage * preyBonus(foe, values);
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
                        // Or under her, such as right after an ambush.
                        && (to.dot(front) >= ARC
                                || foe.getBoundingBox().intersects(mob.getBoundingBox()))
                        && mob.hasLineOfSight(foe)
                        && AreaAttacks.melee(mob, foe, damage(mob, foe, attack.values))) {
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
            super("web_pounce", 30);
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
            if (tick % 3 == 1) {
                mark(level, attack.spot, attack.get("radius"));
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
            // It digs in where it lands, and doesn't slide on past the mark.
            mob.setDeltaMovement(0, mob.getDeltaMovement().y, 0);
            slam(attack, "web_pounce");
        }
    }

    /** Comes down on whatever is within this move's radius of where she is. */
    private static void slam(Attack attack, String move) {
        Mob mob = attack.mob;
        ServerLevel level = attack.level();
        Vec3 foot = mob.position();
        double radius = attack.values.get(move + "_radius");
        sound(attack, SoundEvents.RAVAGER_STEP, 2, 0.6);
        sound(attack, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 2, 0.5);
        Fx.debris(level, foot, 50, radius * 0.5);
        Fx.ring(level, SILK.fading(1.8), foot.add(0, 0.2, 0), radius, 28, 0);
        Fx.shockwave(level, ParticleTypes.POOF, foot.add(0, 0.2, 0), 20, 0.3);
        Fx.burst(level, COBWEB, foot.add(0, 0.4, 0), 30, radius * 0.4, 0.1);
        for (LivingEntity victim : Foes.within(mob, foot, radius, 2)) {
            double damage = attack.values.get(move + "_damage") * preyBonus(victim, attack.values);
            if (mob.hasLineOfSight(victim) && Foes.hurt(mob, victim, damage, true)) {
                Foes.push(victim, foot, 0.5, 0.25);
            }
        }
    }

    /** A spider's web drawn on the ground. */
    private static void mark(ServerLevel level, Vec3 spot, double radius) {
        Vec3 mark = spot.add(0, 0.15, 0);
        Fx.ring(level, SILK.dust(1.2), mark, radius, 24, 0);
        Fx.ring(level, SILK.shade(1), mark, radius * 0.55, 12, 0);
        for (int i = 0; i < 8; i++) {
            Vec3 end = Fx.around(mark, radius, Math.PI * i / 4);
            Fx.line(level, SILK.dust(0.7), mark, end, radius / 4);
        }
    }

    /** Whether there is a floor under a spot, so that she never goes over a drop. */
    static boolean overGround(Mob mob, Vec3 spot) {
        return mob.level()
                        .clip(Aim.clip(spot.add(0, 0.5, 0), spot.subtract(0, 3, 0), mob))
                        .getType()
                != HitResult.Type.MISS;
    }

    /** One heavy glob of silk that drags at whoever it hits. */
    private static final class SilkSpit extends Move {
        private static final int LOCK_TICKS = 6;

        private SilkSpit() {
            super("silk_spit", 24);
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
                Cooldowns.start(victim, SNARED, slowTicks);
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

    /** A razor strand that sweeps an arc just above the ground. Jump over it. */
    private static final class SilkLash extends Move {
        private static final int LOCK_TICKS = 8;
        private static final double STRAND_HEIGHT = 0.35;

        private SilkLash() {
            // The animation recovers for a second after the sweep.
            super("silk_lash", 0);
        }

        @Override
        int recovery(Attack attack) {
            return attack.ticks("seconds") + 20;
        }

        @Override
        boolean suits(Mob mob, LivingEntity target, Values values) {
            double distance = mob.distanceTo(target);
            return distance >= values.get("silk_lash_min_range")
                    && distance <= values.get("silk_lash_range") - 1;
        }

        @Override
        void begin(Attack attack) {
            lock(attack);
            sound(attack, SoundEvents.SPIDER_AMBIENT, 2, 0.5);
        }

        /** Holds the middle of the arc, level, as a direction. */
        private static void lock(Attack attack) {
            Vec3 way =
                    attack.reachable()
                            ? attack.target.position().subtract(attack.mob.position())
                            : attack.aim;
            attack.aim = way.multiply(1, 0, 1).normalize();
        }

        @Override
        boolean facesTarget(Attack attack, int tick) {
            return tick <= attack.windUp - LOCK_TICKS;
        }

        @Override
        void warn(Attack attack, int tick) {
            if (tick <= attack.windUp - LOCK_TICKS) {
                lock(attack);
            }
            Fx.gather(attack.level(), ParticleTypes.END_ROD, mouth(attack.mob), 1.5, 1);
            if (tick % 6 == 1) {
                // The strand being drawn tighter.
                sound(attack, SoundEvents.TRIPWIRE_CLICK_ON, 2, 0.5 + tick * 0.04);
            }
            if (tick % 4 != 0) {
                return;
            }
            // The strand waits at the edge it starts from, and the ground shows how far it goes.
            double half = attack.get("sweep_degrees") / 2;
            double range = attack.get("range");
            strand(attack, -half, SILK.dust(1.4), 0.4);
            strand(attack, half, SILK.dust(0.9), 0.7);
            for (double turn = -half; turn <= half; turn += 7) {
                Vec3 end = attack.mob.position().add(Aim.fan(attack.aim, turn).scale(range));
                Fx.dot(attack.level(), SILK.dust(1.8), low(attack.mob, end));
            }
        }

        /** A point at strand height over the ground there. */
        private static Vec3 low(Mob mob, Vec3 at) {
            return Aim.ground(mob, at).add(0, STRAND_HEIGHT, 0);
        }

        /** The strand, at this many degrees from the middle of the arc. */
        private static void strand(
                Attack attack, double turn, ParticleOptions particle, double spacing) {
            Mob mob = attack.mob;
            Vec3 way = Aim.fan(attack.aim, turn);
            Vec3 start = mob.position().add(way.scale(1)).add(0, STRAND_HEIGHT, 0);
            Vec3 last = start;
            // In pieces of a block, so that it follows the ground.
            for (double out = 2; out <= attack.get("range"); out++) {
                Vec3 next = low(mob, mob.position().add(way.scale(out)));
                if (attack.level().clip(Aim.clip(last, next, mob)).getType()
                        != HitResult.Type.MISS) {
                    break;
                }
                Fx.line(attack.level(), particle, last, next, spacing);
                last = next;
            }
        }

        @Override
        void strike(Attack attack) {
            sound(attack, SoundEvents.TRIDENT_RIPTIDE_1.value(), 1.5, 1.6);
            sound(attack, SoundEvents.PLAYER_ATTACK_SWEEP, 2, 0.5);
            sweep(attack, 0);
        }

        @Override
        void follow(Attack attack, int tick) {
            if (tick <= attack.ticks("seconds")) {
                if (tick % 6 == 0) {
                    sound(attack, SoundEvents.PLAYER_ATTACK_SWEEP, 1.5, 0.7);
                }
                sweep(attack, tick);
            }
        }

        /** From its own right to its left. Cuts whoever the strand passed over in this tick. */
        private static void sweep(Attack attack, int tick) {
            Mob mob = attack.mob;
            ServerLevel level = attack.level();
            double arc = attack.get("sweep_degrees");
            int ticks = Math.max(1, attack.ticks("seconds"));
            double turn = arc * ((double) tick / ticks - 0.5);
            double before = tick == 0 ? -arc : arc * ((double) (tick - 1) / ticks - 0.5);
            strand(attack, turn, SILK.dust(1.1), 0.35);
            double range = attack.get("range");
            Vec3 tip = low(mob, mob.position().add(Aim.fan(attack.aim, turn).scale(range * 0.8)));
            Fx.burst(level, ParticleTypes.SWEEP_ATTACK, tip, 1, 0, 0);
            Fx.burst(level, COBWEB, tip, 4, 0.2, 0.05);

            for (LivingEntity victim : Foes.in(mob, mob.getBoundingBox().inflate(range + 1))) {
                Vec3 to = victim.position().subtract(mob.position()).multiply(1, 0, 1);
                double out = to.horizontalDistance();
                // The angle from the middle, growing toward its left like the sweep does.
                double angle =
                        Math.toDegrees(
                                Math.atan2(
                                        attack.aim.z * to.x - attack.aim.x * to.z,
                                        attack.aim.dot(to)));
                // The edges of the arc count for a target that is only partly inside.
                double edge = Math.toDegrees(Math.atan2(victim.getBbWidth() / 2, out));
                if (Math.abs(angle) > arc / 2 + edge) {
                    continue;
                }
                angle = Mth.clamp(angle, -arc / 2, arc / 2);
                if (out > range || angle <= before || angle > turn) {
                    continue;
                }
                Vec3 ground = Aim.ground(mob, victim.position());
                boolean over = victim.getY() - ground.y >= attack.get("jump_height");
                Vec3 from = mob.position().add(0, 0.5, 0);
                boolean covered =
                        level.clip(Aim.clip(from, ground.add(0, STRAND_HEIGHT, 0), mob)).getType()
                                != HitResult.Type.MISS;
                if (!over && !covered && Foes.hurt(mob, victim, attack.get("damage"), true)) {
                    Vec3 shins = victim.position().add(0, 0.3, 0);
                    Fx.burst(level, ParticleTypes.DAMAGE_INDICATOR, shins, 8, 0.25, 0.15);
                    sound(attack, SoundEvents.TRIDENT_HIT, 1.5, 1.4);
                }
            }
        }
    }

    /**
     * Runs up a thread and vanishes. After {@code hidden_seconds} of creaking she drops on a mark,
     * which is the {@code ambush_drop} animation.
     */
    private static final class Ambush extends Move {
        // She shows again this long before she lands, as the animation starts to fall.
        private static final int FALL_TICKS = 8;
        private static final int LANDING = 26;
        // Her leap is seen before she is gone. It is part of the hidden time.
        private static final int RISE_TICKS = 8;

        private Ambush() {
            super("ambush", 0);
        }

        /** Ticks after the strike before the drop begins. */
        private static int hidden(Attack attack) {
            String time = isEnraged(attack.mob) ? "enraged_hidden_seconds" : "hidden_seconds";
            return Math.max(1, attack.ticks(time));
        }

        private static int drop(Attack attack) {
            return Math.max(FALL_TICKS + 1, attack.values.ticks("ambush_drop_windup_seconds"));
        }

        @Override
        int recovery(Attack attack) {
            // Enraging in the middle must not change the plan, so it is decided at the strike.
            return attack.spots.size() < 2
                    ? Integer.MAX_VALUE / 2
                    : (int) attack.spots.get(1).x + drop(attack) + LANDING;
        }

        @Override
        boolean suits(Mob mob, LivingEntity target, Values values) {
            return mob.onGround() && mob.distanceTo(target) <= values.get("ambush_range");
        }

        @Override
        void begin(Attack attack) {
            sound(attack, SoundEvents.SPIDER_AMBIENT, 2, 1.4);
        }

        @Override
        void warn(Attack attack, int tick) {
            if (tick % 2 == 0) {
                thread(attack.level(), attack.mob.position(), 1 + tick * 0.4);
            }
            if (tick % 5 == 1) {
                sound(attack, SoundEvents.SPIDER_STEP, 2, 0.6 + tick * 0.04);
            }
        }

        private static void thread(ServerLevel level, Vec3 foot, double height) {
            Fx.line(level, SILK.dust(0.7), foot.add(0, 0.3, 0), foot.add(0, height, 0), 0.4);
        }

        @Override
        void strike(Attack attack) {
            // Where it went up, and how long it stays there.
            attack.spots.add(attack.mob.position());
            attack.spots.add(new Vec3(hidden(attack), 0, 0));
            sound(attack, SoundEvents.FISHING_BOBBER_RETRIEVE, 2, 0.5);
            Vec3 middle = attack.mob.getBoundingBox().getCenter();
            Fx.burst(attack.level(), ParticleTypes.POOF, middle, 20, 0.6, 0.03);
            Fx.burst(attack.level(), COBWEB, middle, 30, 0.7, 0.1);
        }

        @Override
        void follow(Attack attack, int tick) {
            Mob mob = attack.mob;
            ServerLevel level = attack.level();
            int hidden = (int) attack.spots.get(1).x;
            int land = hidden + drop(attack);
            int lock = land - Math.max(FALL_TICKS, attack.values.ticks("ambush_drop_lock_seconds"));
            if (tick > land) {
                return;
            }
            // Its effects changing would show it again.
            mob.setInvisible(tick >= Math.min(RISE_TICKS, hidden) && tick < land - FALL_TICKS);

            if (tick < hidden) {
                Vec3 up = attack.spots.getFirst();
                if (tick % 3 == 0) {
                    thread(level, up, 9);
                    Vec3 high = up.add(0, 5, 0);
                    Fx.burst(level, ParticleTypes.WHITE_ASH, high, 8, 0.6, 0);
                }
                if (tick % 8 == 1) {
                    Fx.sound(level, up.add(0, 4, 0), SoundEvents.LADDER_STEP, 3, 0.5);
                    Fx.sound(level, up.add(0, 4, 0), SoundEvents.SPIDER_STEP, 2, 0.5);
                }
                return;
            }
            if (tick == hidden) {
                attack.spot = Aim.ground(mob, mob.position());
                BossPoses.play(mob, "ambush_drop", drop(attack));
                sound(attack, SoundEvents.SPIDER_AMBIENT, 2, 0.5);
            }
            if (tick <= lock && attack.reachable()) {
                Vec3 under = Aim.ground(mob, attack.target.position());
                if (overGround(mob, under)) {
                    attack.spot = under;
                }
            }
            if (tick == lock) {
                moveOver(mob, attack.spot);
                attack.spot = mob.position();
                sound(attack, SoundEvents.TRIPWIRE_CLICK_OFF, 3, 0.5);
                Fx.sound(level, attack.spot, SoundEvents.SPIDER_HURT, 2, 0.5);
            }
            if (tick % 2 == 0 && tick < land) {
                mark(level, attack.spot, attack.values.get("ambush_drop_radius"));
                // The thread she comes down on. It turns solid once the mark holds still.
                double spacing = tick < lock ? 1 : 0.4;
                Fx.line(
                        level,
                        SILK.dust(0.8),
                        attack.spot.add(0, 1, 0),
                        attack.spot.add(0, 9, 0),
                        spacing);
            }
            if (tick == land) {
                slam(attack, "ambush_drop");
            }
        }

        /** Puts her on the spot if she fits there. Otherwise she comes down where she went up. */
        private static void moveOver(Mob mob, Vec3 spot) {
            Vec3 way = spot.subtract(mob.position());
            if (mob.level().noCollision(mob, mob.getBoundingBox().move(way).deflate(0.01))) {
                mob.teleportTo(spot.x, spot.y, spot.z);
            }
        }

        @Override
        void end(Attack attack) {
            attack.mob.setInvisible(attack.mob.hasEffect(MobEffects.INVISIBILITY));
        }
    }

    private static final class Shriek extends Enrage {
        private Shriek() {
            super(Fx.SILK, SoundEvents.SPIDER_DEATH, 0.5, 26);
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
