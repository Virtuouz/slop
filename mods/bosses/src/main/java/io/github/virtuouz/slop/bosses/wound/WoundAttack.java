package io.github.virtuouz.slop.bosses.wound;

import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.attack.Attack;
import io.github.virtuouz.slop.bosses.attack.AttackEffect;
import io.github.virtuouz.slop.bosses.attack.Ending;
import io.github.virtuouz.slop.bosses.attack.Terrain;
import io.github.virtuouz.slop.bosses.net.ShakeMessage;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * An attack with fists out of Wounds, for any boss. {@link #strike} opens one: its ring lies where
 * it will hit, and shuts until it does. Then the fist is stuck in the ground for a while, where
 * what hits it hits the boss, and goes home.
 *
 * <p>However the attack ends, no fist vanishes: they go home, and one that has not struck yet no
 * longer will.
 *
 * @param <S> its own numbers
 */
public abstract class WoundAttack<S> extends Attack<S> {
    public static final ResourceLocation DAMAGE = SlopBosses.id("wound_fist");

    /** Of one that comes up out of the ground. */
    public static final ResourceLocation UPPERCUT = SlopBosses.id("wound_uppercut");

    /** Who is higher over the ring than this has left it. */
    private static final double HIGH = 5;

    /** The ring lies on ground this much higher or lower than what was aimed at. */
    private static final double STEP = 6;

    /**
     * @param skin of the fist
     * @param left whether it is the left one
     * @param damage of the blow, before armor
     * @param stays how long the fist is stuck in the ground, in ticks
     * @param letsGoAfter hits, after which it goes home at once; 0 for never
     * @param throwsUp how high it throws whom it hits, in blocks; 0 to only push them aside
     * @param wornAfter hits, after which it is as badly hurt as it can be; 0 for never
     * @param hurries how many times as fast as usual one that is so badly hurt goes home
     */
    public record Blow(
            String skin,
            boolean left,
            double damage,
            int stays,
            int letsGoAfter,
            double throwsUp,
            int wornAfter,
            double hurries) {
        public Blow(String skin, boolean left, double damage, int stays, int letsGoAfter) {
            this(skin, left, damage, stays, letsGoAfter, 0, 0, 1);
        }

        double pace(int hits) {
            return wornAfter == 0
                    ? 1
                    : Mth.lerp(Math.min(1, hits / (double) wornAfter), 1, hurries);
        }
    }

    /** One fist and its ring, from the first sign until it goes home. */
    protected static final class Fist {
        private final AttackEffect wound;
        private final WoundLook look;
        private final Blow blow;
        private int hits;
        private boolean struck;
        private boolean home;

        private Fist(AttackEffect wound, WoundLook look, Blow blow) {
            this.wound = wound;
            this.look = look;
            this.blow = blow;
        }

        public AttackEffect wound() {
            return wound;
        }

        public WoundLook look() {
            return look;
        }

        public int hits() {
            return hits;
        }

        public boolean hasStruck() {
            return struck;
        }

        public boolean isHome() {
            return home;
        }
    }

    private final List<Fist> fists = new ArrayList<>();

    protected WoundAttack(Start<S> start) {
        super(start);
    }

    /** Those whose ring or fist is still there. */
    protected final List<Fist> fists() {
        return fists.stream().filter(fist -> !fist.home).toList();
    }

    /**
     * Free ground for a ring near a place, with room to the others.
     *
     * @return null if there is none
     */
    @Nullable
    protected final Vec3 room(Vec3 wish, double radius, double gap, double farthest) {
        List<WoundSpots.Taken> taken =
                fists().stream()
                        .map(fist ->
                                new WoundSpots.Taken(
                                        fist.wound.position(), fist.look.ring().radius()))
                        .toList();
        return WoundSpots.find(wish, radius, taken, gap, farthest, at -> ground(at, wish.y));
    }

    @Nullable
    private Vec3 ground(Vec3 at, double near) {
        double height = Terrain.height(level, at.x, at.z, near);
        return Double.isNaN(height) || Math.abs(height - near) > STEP
                ? null
                : new Vec3(at.x, height, at.z);
    }

    /**
     * Opens a Wound now, whose fist strikes this place after its warning.
     *
     * @param yaw which way the fist strikes, in degrees
     */
    protected final Fist strike(WoundLook look, Vec3 at, float yaw, Blow blow) {
        Fist fist =
                new Fist(
                        Wounds.open(
                                level,
                                boss,
                                look,
                                at,
                                new Wounds.Spot(
                                        yaw,
                                        blow.skin,
                                        blow.left,
                                        blow.stays,
                                        blow.wornAfter,
                                        boss.getRandom().nextInt(10000))),
                        look,
                        blow);
        fists.add(fist);
        float deep = (float) Mth.clamp(1.3 - look.fist().size() * 0.18, 0.5, 1.3);
        sound(at, SoundEvents.GLASS_BREAK, 3, 0.6F * deep);
        sound(at, SoundEvents.RESPAWN_ANCHOR_CHARGE, 3, 1.5F * deep);
        at(tick + look.warnTicks(), () -> land(fist, deep));
        return fist;
    }

    /** From the boss to there: so a Wound hangs on that side, and who faces the boss sees it. */
    protected final float yawTo(Vec3 at) {
        return (float) Math.toDegrees(Mth.atan2(-(at.x - boss.getX()), at.z - boss.getZ()));
    }

    private void land(Fist fist, float deep) {
        if (fist.home) {
            return;
        }
        fist.struck = true;
        Vec3 at = fist.wound.position();
        double size = fist.look.fist().size();
        sound(at, SoundEvents.MACE_SMASH_GROUND_HEAVY, 4, 0.6F * deep);
        sound(at, SoundEvents.GENERIC_EXPLODE.value(), 2.5F, 0.7F * deep);
        answer(at, size);
        double radius = fist.look.ring().radius();
        for (LivingEntity one : victims(new AABB(at, at).inflate(radius + 1, HIGH, radius + 1))) {
            if (one.position().subtract(at).horizontalDistance() <= radius
                    && hurt(one, fist.look.flat() ? UPPERCUT : DAMAGE, fist.blow.damage, null)) {
                if (fist.blow.throwsUp > 0) {
                    throwUp(one, at, fist.blow.throwsUp);
                } else {
                    fling(one, at, 0.5);
                }
            }
        }
        // As wide as the fist, and as high as an arm can be reached: all of one that stands
        // upright.
        fist.wound.hittable(
                (float) (size * 1.7),
                (float) (fist.look.flat() ? fist.look.height() : size * 3),
                (wound, source, amount) -> hit(fist, source, amount));
        at(tick + fist.blow.stays, () -> sendHome(fist));
        if (fist.look.fist().opens() && fist.blow.stays > WoundLook.WAKE_TICKS) {
            at(tick + fist.blow.stays - WoundLook.WAKE_TICKS, () -> wake(fist));
        }
        landed(fist);
    }

    /** To hear that its strength comes back. {@code WoundPose} shows it. */
    private void wake(Fist fist) {
        if (!fist.home) {
            sound(fist.wound.position(), SoundEvents.RESPAWN_ANCHOR_CHARGE, 3, 0.7F);
        }
    }

    /** So that they rise about so many blocks, and come down a little beside the place. */
    private static void throwUp(LivingEntity victim, Vec3 from, double blocks) {
        Vec3 way = victim.position().subtract(from).multiply(1, 0, 1);
        way = way.lengthSqr() < 1.0E-4 ? Vec3.ZERO : way.normalize().scale(0.25);
        victim.setDeltaMovement(way.x, upward(blocks), way.z);
        victim.hurtMarked = true;
    }

    /**
     * The speed at which a body rises so many blocks: back from the highest place, tick by tick, as
     * it falls and slows down.
     */
    static double upward(double blocks) {
        double speed = 0.04;
        for (double high = speed; high + speed / 0.98 + 0.08 <= blocks; high += speed) {
            speed = speed / 0.98 + 0.08;
        }
        return speed;
    }

    /** The ground shakes for those near it, and dust of what lies there flies up. */
    private void answer(Vec3 at, double size) {
        ShakeMessage.send(level, at, 10 + size * 4, (float) Mth.clamp(size * 0.2, 0.3, 0.8), 8);
        BlockState ground = level.getBlockState(BlockPos.containing(at.x, at.y - 0.1, at.z));
        if (!ground.isAir()) {
            level.sendParticles(
                    new BlockParticleOption(ParticleTypes.BLOCK, ground),
                    at.x,
                    at.y + 0.2,
                    at.z,
                    (int) Math.min(60, 22 * size),
                    size * 0.6,
                    0.1,
                    size * 0.6,
                    0.2);
        }
        level.sendParticles(
                ParticleTypes.CLOUD,
                at.x,
                at.y + 0.2,
                at.z,
                (int) Math.min(20, 6 * size),
                size * 0.5,
                0.1,
                size * 0.5,
                0.05);
    }

    /** It has struck. A place for whatever else that does, such as breaking the ground. */
    protected void landed(Fist fist) {}

    /**
     * Somebody hit a fist that is stuck. It is the boss's, so it hurts the boss.
     *
     * @return whether it counts
     */
    protected boolean hit(Fist fist, DamageSource source, float amount) {
        if (!boss.hurt(source, amount)) {
            return false;
        }
        count(fist);
        return true;
    }

    /** One more hit on it. After enough of them it goes home. */
    protected final void count(Fist fist) {
        fist.hits++;
        Vec3 at = fist.wound.position().add(0, 2, 0);
        sound(at, SoundEvents.AMETHYST_CLUSTER_BREAK, 2, 0.8F);
        if (fist.look.fist().opens() && fist.hits < Wounds.LETS_GO) {
            fist.wound.stage(fist.hits);
        }
        if (fist.blow.letsGoAfter > 0 && fist.hits >= fist.blow.letsGoAfter) {
            sendHome(fist);
        }
    }

    /** It goes back and its Wound closes. Nothing if it has already. */
    protected final void sendHome(Fist fist) {
        if (fist.home) {
            return;
        }
        fist.home = true;
        Wounds.letGo(fist.wound, fist.blow.pace(fist.hits));
        sound(fist.wound.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, 2, 0.7F);
        wentHome(fist);
    }

    /** It is on its way back, whether it has struck or not. */
    protected void wentHome(Fist fist) {}

    @Override
    protected void ended(Ending ending) {
        for (Fist fist : fists) {
            if (ending == Ending.UNLOADED) {
                fist.wound.discard();
            } else if (!fist.home) {
                fist.home = true;
                Wounds.letGo(fist.wound);
            }
        }
    }
}
