package io.github.virtuouz.slop.bosses.bula;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.attack.AttackEffect;
import io.github.virtuouz.slop.bosses.attack.AttackEntry;
import io.github.virtuouz.slop.bosses.attack.Clip;
import io.github.virtuouz.slop.bosses.attack.FightFiles;
import io.github.virtuouz.slop.bosses.attack.Pass;
import io.github.virtuouz.slop.bosses.attack.Terrain;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.Bula;
import io.github.virtuouz.slop.bosses.entity.Bula.Instrument;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The Hand of Authority. He kneels, the shadow of a hand lies where it will come down, and it stays
 * there after the slam: that is when swords reach him. Enough blows against the hand break him. If
 * everyone stands close, he sweeps the hand over the ground instead, but never twice in a row.
 */
final class HandAttack extends BulaAttack<HandAttack.Numbers> {
    /**
     * @param radius of the slam
     * @param dustRadius how far the dust runs out from there; it can be jumped
     * @param lieSeconds the hand stays on the ground
     * @param breakShare of his health that the lying hand takes before he breaks
     * @param weakSeconds he is weak then
     * @param shotWorth what a shot or a spell from afar is worth until his hands bring him down
     * @param sweepReach he sweeps if all are this close, and as far as this
     */
    record Numbers(
            double radius,
            double damage,
            double dustRadius,
            double dustDamage,
            double lieSeconds,
            double breakShare,
            double weakSeconds,
            double sweepReach,
            double sweepDamage,
            double sweepThrow,
            double shotWorth) {
        static final Numbers USUAL = new Numbers(4.5, 40, 9, 14, 5, 0.08, 8, 9, 30, 1.6, 0.5);

        static final Codec<Numbers> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        number("radius", 1, 12, USUAL.radius)
                                                .forGetter(Numbers::radius),
                                        number("damage", 0, 1000, USUAL.damage)
                                                .forGetter(Numbers::damage),
                                        number("dust_radius", 1, 24, USUAL.dustRadius)
                                                .forGetter(Numbers::dustRadius),
                                        number("dust_damage", 0, 1000, USUAL.dustDamage)
                                                .forGetter(Numbers::dustDamage),
                                        number("lie_seconds", 1, 20, USUAL.lieSeconds)
                                                .forGetter(Numbers::lieSeconds),
                                        number("break_share", 0.001, 1, USUAL.breakShare)
                                                .forGetter(Numbers::breakShare),
                                        number("weak_seconds", 0, 60, USUAL.weakSeconds)
                                                .forGetter(Numbers::weakSeconds),
                                        number("sweep_reach", 2, 16, USUAL.sweepReach)
                                                .forGetter(Numbers::sweepReach),
                                        number("sweep_damage", 0, 1000, USUAL.sweepDamage)
                                                .forGetter(Numbers::sweepDamage),
                                        number("sweep_throw", 0, 5, USUAL.sweepThrow)
                                                .forGetter(Numbers::sweepThrow),
                                        number("shot_worth", 0, 1, USUAL.shotWorth)
                                                .forGetter(Numbers::shotWorth))
                                .apply(i, Numbers::new));
    }

    static final ResourceLocation DAMAGE = SlopBosses.id("hand_of_authority");
    static final double DUST_SPEED = 0.35;

    private static final Clip RAISE = Clip.of("bula", "hand_raise");
    private static final Clip HOME = Clip.of("bula", "hand_home");
    private static final Clip SWEEP = Clip.of("bula", "hand_sweep");

    // The palm in the clip, in blocks at scale 1.
    private static final double RIGHT = 1.6;
    private static final double AHEAD = 7.5;
    // He goes on turning to them for so long; then the shadow lies.
    private static final int AIMS = 6;
    private static final double HIGH = 3;
    private static final double DUST_HIGH = 0.6;
    // How long the hand takes from his right to his left, and how much of it is before the moment.
    private static final int SWEEPS = 7;
    private static final int SWEEPS_BEFORE = 2;
    private static final float BLUR = 8;
    private static final double USUAL_WORTH = Numbers.USUAL.shotWorth;

    /** From his fight file, for all the time that he isn't on his knees. */
    static double shotWorth(Boss boss) {
        AttackEntry hand =
                FightFiles.get(SlopBosses.id("bula"))
                        .table(boss.level().getDifficulty(), boss.phase())
                        .attack("hand");
        return hand != null && hand.settings() instanceof Numbers numbers
                ? numbers.shotWorth()
                : USUAL_WORTH;
    }

    private float yaw;
    private double lost;

    HandAttack(Start<Numbers> start) {
        super(start);
    }

    @Override
    protected boolean begin() {
        wake(Instrument.HANDS);
        Bula bula = boss.behavior() instanceof Bula his ? his : null;
        if (bula != null) {
            bula.kneel(true);
            own(() -> bula.kneel(false));
        }
        List<LivingEntity> prey = everyone();
        Vec3 middle = boss.position();
        boolean sweeps =
                (bula == null || !bula.swept())
                        && !prey.isEmpty()
                        && prey.stream()
                                .allMatch(one ->
                                        one.position().subtract(middle).horizontalDistance()
                                                < settings.sweepReach());
        if (bula != null) {
            bula.swept(sweeps);
        }
        if (sweeps) {
            sweep();
        } else {
            slam();
        }
        sound(boss.position(), SoundEvents.WARDEN_SONIC_CHARGE, 4, 0.5F);
        return true;
    }

    @Override
    protected boolean turns() {
        return tick < AIMS;
    }

    private Vec3 palm() {
        Vec3 ahead = Vec3.directionFromRotation(0, yaw).scale(boss.getScale());
        Vec3 at = boss.position().add(ahead.scale(AHEAD));
        return Terrain.on(level, at.add(-ahead.z * RIGHT, 0, ahead.x * RIGHT));
    }

    private void slam() {
        int hit = RAISE.moment();
        int away = hit + ticks(settings.lieSeconds());
        AttackEffect[] shadow = new AttackEffect[1];
        cue(hit).warned(hit - AIMS)
                .clip(RAISE)
                .mark(() -> {
                    yaw = boss.yBodyRot;
                    CompoundTag shape = new CompoundTag();
                    shape.putInt("warn", hit - tick);
                    shape.putInt("end", away - tick);
                    shape.putFloat("radius", (float) settings.radius());
                    shape.putFloat("dust", (float) settings.dustRadius());
                    shape.putFloat("yaw", yaw);
                    shadow[0] = show(BulaAttacks.HAND, palm(), away - tick, shape);
                })
                .hit(() -> strike(shadow[0]));
        loop("hand_lie", hit, away);
        at(away, () -> play(HOME));
        at(away + HOME.ticks(), this::finish);
    }

    private void strike(AttackEffect hand) {
        Vec3 palm = hand.position();
        sound(palm, SoundEvents.GENERIC_EXPLODE.value(), 4, 0.5F);
        sound(palm, SoundEvents.MACE_SMASH_GROUND_HEAVY, 3, 0.5F);
        boss.shake(0.8F, 16);
        double radius = settings.radius();
        Pass once = new Pass();
        for (LivingEntity one :
                victims(new AABB(palm, palm).inflate(radius + 0.5, HIGH, radius + 0.5))) {
            if (one.position().subtract(palm).horizontalDistance() <= radius
                    && once.hits(one, tick)) {
                hurt(one, DAMAGE, settings.damage(), null);
            }
        }
        // Whoever was under the hand is spared the dust.
        int steps = (int) Math.ceil((settings.dustRadius() - radius) / DUST_SPEED);
        for (int i = 1; i <= steps; i++) {
            double far = radius + i * DUST_SPEED;
            at(tick + i, () -> dust(palm, far, once));
        }
        hand.hittable(4, 1.7F, this::struck);
    }

    private void dust(Vec3 palm, double radius, Pass once) {
        for (LivingEntity one :
                victims(new AABB(palm, palm).inflate(radius + 1, HIGH, radius + 1))) {
            double away = one.position().subtract(palm).horizontalDistance();
            double over = one.getY() - Terrain.on(level, one.position()).y;
            if (Math.abs(away - radius) <= DUST_SPEED / 2 + one.getBbWidth() / 2
                    && over < DUST_HIGH
                    && once.hits(one, tick)) {
                hurt(one, DAMAGE, settings.dustDamage(), null);
            }
        }
    }

    /** The hand on the ground is his: what hits it hits him, and enough of it breaks him. */
    private boolean struck(AttackEffect hand, DamageSource source, float amount) {
        float before = boss.getHealth();
        boolean hit = boss.hurt(source, amount);
        lost += Math.max(0, before - boss.getHealth());
        if (boss.isAlive() && lost >= boss.getMaxHealth() * settings.breakShare()) {
            lost = 0;
            sound(hand.position(), SoundEvents.WITHER_BREAK_BLOCK, 3, 0.6F);
            // This breaks the attack off too.
            boss.expose(ticks(settings.weakSeconds()));
        }
        return hit;
    }

    private void sweep() {
        int hit = SWEEP.moment();
        cue(hit).warned(hit - AIMS)
                .clip(SWEEP)
                .mark(() -> {
                    yaw = boss.yBodyRot;
                    CompoundTag shape = new CompoundTag();
                    shape.putInt("warn", hit - tick);
                    shape.putInt("end", hit - tick);
                    shape.putFloat("radius", (float) settings.sweepReach());
                    shape.putFloat("yaw", yaw);
                    shape.putBoolean("sweep", true);
                    show(
                            BulaAttacks.HAND,
                            Terrain.on(level, boss.position()),
                            hit - tick + 10,
                            shape);
                });
        Pass once = new Pass();
        for (int i = 0; i < SWEEPS; i++) {
            float from = 90 - 180F * i / SWEEPS;
            at(hit - SWEEPS_BEFORE + i, () -> swipe(from, from - 180F / SWEEPS, once));
        }
        at(hit, () -> sound(boss.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 4, 0.4F));
        at(SWEEP.ticks(), this::finish);
    }

    /** From one angle to another, in degrees: his right is 90, his left -90. */
    private void swipe(float from, float to, Pass once) {
        Vec3 middle = Terrain.on(level, boss.position());
        double reach = settings.sweepReach();
        for (LivingEntity one : victims(new AABB(middle, middle).inflate(reach, HIGH, reach))) {
            Vec3 way = one.position().subtract(middle);
            float at = Mth.wrapDegrees((float) (Mth.atan2(-way.x, way.z) * Mth.RAD_TO_DEG) - yaw);
            if (way.horizontalDistance() <= reach
                    && at <= from
                    && at >= to - BLUR
                    && once.hits(one, tick)
                    && hurt(one, DAMAGE, settings.sweepDamage(), null)) {
                fling(one, middle, settings.sweepThrow());
            }
        }
    }
}
