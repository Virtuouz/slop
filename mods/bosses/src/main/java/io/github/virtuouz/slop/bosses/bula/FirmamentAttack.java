package io.github.virtuouz.slop.bosses.bula;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.attack.AttackEffect;
import io.github.virtuouz.slop.bosses.attack.Clip;
import io.github.virtuouz.slop.bosses.attack.Cue;
import io.github.virtuouz.slop.bosses.attack.Terrain;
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
 * Falling Firmament. He pulls the sky down. Each star is announced by a mark that fills, falls onto
 * it, and stays stuck there for a while: it gives shelter from the Gaze. Blows against it hurt him,
 * and a few break it: the shelter is the price.
 */
final class FirmamentAttack extends BulaAttack<FirmamentAttack.Numbers> {
    /**
     * @param stars in all; a third more in each further phase
     * @param warnSeconds each mark lies there before its star is down
     * @param between seconds from one star to the next
     * @param radius of the mark and of the blow
     * @param staySeconds a fallen one is stuck in the ground
     * @param blows break a fallen one
     */
    record Numbers(
            int stars,
            double warnSeconds,
            double between,
            double radius,
            double damage,
            double staySeconds,
            int blows) {
        static final Numbers USUAL = new Numbers(9, 1.4, 0.35, 2, 24, 10, 4);

        static final Codec<Numbers> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        count("stars", 1, 40, USUAL.stars)
                                                .forGetter(Numbers::stars),
                                        number("warn_seconds", 0.8, 5, USUAL.warnSeconds)
                                                .forGetter(Numbers::warnSeconds),
                                        number("between", 0.05, 5, USUAL.between)
                                                .forGetter(Numbers::between),
                                        number("radius", 1, 8, USUAL.radius)
                                                .forGetter(Numbers::radius),
                                        number("damage", 0, 1000, USUAL.damage)
                                                .forGetter(Numbers::damage),
                                        number("stay_seconds", 0, 60, USUAL.staySeconds)
                                                .forGetter(Numbers::staySeconds),
                                        count("blows", 1, 100, USUAL.blows)
                                                .forGetter(Numbers::blows))
                                .apply(i, Numbers::new));
    }

    static final ResourceLocation DAMAGE = SlopBosses.id("falling_firmament");

    /** Its moment is when he has pulled. */
    private static final Clip CLIP = Clip.of("bula", "firmament");

    /** Stage of a fallen star that was broken. */
    public static final int BROKEN = 1;

    public static final int BREAK_TICKS = 14;

    private static final double CLOSEST = 4;
    private static final double SPREAD = 9;
    private static final double HIGH = 3;
    private static final double THROW = 0.6;
    private static final float WIDE = 2.2F;
    private static final float TALL = 3.2F;

    FirmamentAttack(Start<Numbers> start) {
        super(start);
    }

    @Override
    protected boolean begin() {
        wake(Instrument.STARS);
        int warn = ticks(settings.warnSeconds());
        Cue pull = cue(CLIP.moment()).clip(CLIP);
        int count = settings.stars() * (2 + phase) / 3;
        int last = 0;
        for (int i = 0; i < count; i++) {
            // The marks begin as he pulls.
            Star star = new Star(i);
            last =
                    cue(CLIP.moment() + warn + ticks(settings.between() * i))
                            .warned(warn)
                            .mark(() -> star.mark(warn))
                            .hit(star::land)
                            .hitTick();
        }
        at(pull.clipEnd(), () -> letGo(Instrument.STARS.id()));
        at(Math.max(pull.clipEnd(), last) + 1, this::finish);
        sound(boss.position(), SoundEvents.BELL_RESONATE, 4, 0.5F);
        return true;
    }

    private final class Star {
        private final int turn;
        private Vec3 place;
        private int blows;

        Star(int turn) {
            this.turn = turn;
        }

        /** Every other one goes where somebody stands, the rest around them. */
        void mark(int warn) {
            List<LivingEntity> prey = everyone();
            Vec3 at =
                    prey.isEmpty()
                            ? boss.position()
                                    .add(Vec3.directionFromRotation(0, boss.yBodyRot).scale(14))
                            : prey.get(turn / 2 % prey.size()).position();
            if (turn % 2 == 1) {
                double angle = boss.getRandom().nextDouble() * Math.PI * 2;
                double far = Mth.lerp(boss.getRandom().nextDouble(), CLOSEST, SPREAD);
                at = at.add(Math.cos(angle) * far, 0, Math.sin(angle) * far);
            }
            place = Terrain.on(level, at);
            CompoundTag shape = new CompoundTag();
            shape.putInt("warn", warn);
            shape.putFloat("radius", (float) settings.radius());
            show(BulaAttacks.STAR, place, warn + 12, shape);
            sound(place, SoundEvents.AMETHYST_BLOCK_CHIME, 2, 0.6F);
        }

        private boolean struck(AttackEffect star, DamageSource source, float amount) {
            wound(source, amount);
            if (++blows < settings.blows()) {
                sound(place, SoundEvents.AMETHYST_BLOCK_HIT, 1.5F, 0.6F + 0.12F * blows);
            } else {
                sound(place, SoundEvents.AMETHYST_CLUSTER_BREAK, 2, 0.7F);
                star.breakUp(BROKEN, BREAK_TICKS);
            }
            return true;
        }

        void land() {
            sound(place, SoundEvents.ANVIL_LAND, 1.2F, 0.5F);
            sound(place, SoundEvents.AMETHYST_CLUSTER_BREAK, 2, 0.5F);
            double radius = settings.radius();
            AABB near = new AABB(place, place).inflate(radius + 0.5, HIGH, radius + 0.5);
            for (LivingEntity one : victims(near)) {
                if (one.position().subtract(place).horizontalDistance() <= radius
                        && hurt(one, DAMAGE, settings.damage(), null)) {
                    // Out of where the star stands now.
                    fling(one, place, THROW);
                }
            }
            int stays = ticks(settings.staySeconds());
            if (stays > 0) {
                CompoundTag shape = new CompoundTag();
                shape.putInt("stays", stays);
                show(BulaAttacks.FALLEN_STAR, place, stays, shape)
                        .hittable(
                                WIDE,
                                TALL,
                                (effect, source, amount) -> struck(effect, source, amount));
            }
        }
    }
}
