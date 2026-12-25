package io.github.virtuouz.slop.bosses.bula;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.attack.Clip;
import io.github.virtuouz.slop.bosses.attack.Pass;
import io.github.virtuouz.slop.bosses.attack.Terrain;
import io.github.virtuouz.slop.bosses.attack.Track;
import io.github.virtuouz.slop.bosses.entity.Bula.Instrument;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Solar Judgment. Light runs inward over the ground, then rings of fire run out from under him, no
 * higher than a knee: they are jumped, or rolled through. Each ring hits anyone at most once.
 */
final class JudgmentAttack extends BulaAttack<JudgmentAttack.Numbers> {
    /**
     * @param warnSeconds until the first ring goes out
     * @param rings in the first phase; one more in each later one
     * @param between seconds from ring to ring
     * @param uneven from the second phase on, how much sooner or later every other one comes
     * @param speed blocks a second
     * @param reach how far they go
     * @param width of a ring
     * @param height whoever's feet are higher over the ground is not hit
     * @param fireSeconds how long it burns whom it hits
     */
    record Numbers(
            double warnSeconds,
            int rings,
            double between,
            double uneven,
            double speed,
            double reach,
            double width,
            double height,
            double damage,
            double fireSeconds) {
        static final Numbers USUAL = new Numbers(1.9, 3, 1.5, 0.35, 9, 30, 0.9, 0.8, 22, 3);

        static final Codec<Numbers> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        number("warn_seconds", 0.5, 10, USUAL.warnSeconds)
                                                .forGetter(Numbers::warnSeconds),
                                        count("rings", 1, 10, USUAL.rings)
                                                .forGetter(Numbers::rings),
                                        number("between", 0.5, 10, USUAL.between)
                                                .forGetter(Numbers::between),
                                        number("uneven", 0, 5, USUAL.uneven)
                                                .forGetter(Numbers::uneven),
                                        number("speed", 1, 60, USUAL.speed)
                                                .forGetter(Numbers::speed),
                                        number("reach", 3, 60, USUAL.reach)
                                                .forGetter(Numbers::reach),
                                        number("width", 0.2, 5, USUAL.width)
                                                .forGetter(Numbers::width),
                                        number("height", 0.1, 4, USUAL.height)
                                                .forGetter(Numbers::height),
                                        number("damage", 0, 1000, USUAL.damage)
                                                .forGetter(Numbers::damage),
                                        number("fire_seconds", 0, 60, USUAL.fireSeconds)
                                                .forGetter(Numbers::fireSeconds))
                                .apply(i, Numbers::new));
    }

    static final ResourceLocation DAMAGE = SlopBosses.id("solar_judgment");

    private static final Clip RAISE = Clip.of("bula", "judgment");

    /** Its moment is when a ring goes out. */
    private static final Clip PULSE = Clip.of("bula", "judgment_pulse").stretching(1, 1);

    private static final Clip END = Clip.of("bula", "judgment_end");
    // From the start of one pulse to the next.
    private static final double LEAST_BETWEEN = 0.5;
    private static final double START = 2;
    // Whoever dives or stands on a tree above it is out of it.
    private static final double DEEP = 2.5;

    private final int[] out;
    private final List<Pass> hit = new ArrayList<>();
    private final Vec3 middle;
    private final int over;

    JudgmentAttack(Start<Numbers> start) {
        super(start);
        middle = Terrain.on(level, boss.position());
        out = new int[settings.rings() + Math.min(2, phase - 1)];
        double at = settings.warnSeconds();
        for (int i = 0; i < out.length; i++) {
            out[i] = ticks(at);
            double other = phase == 1 ? 0 : settings.uneven() * (i % 2 == 0 ? -1 : 1);
            at += settings.between() + other;
            hit.add(new Pass());
        }
        over = out[out.length - 1] + (int) Math.ceil(settings.reach() / perTick());
    }

    /** From the second phase on, every other ring comes sooner. */
    static String problem(Numbers numbers) {
        return numbers.between() - numbers.uneven() < LEAST_BETWEEN
                ? "between must be at least " + LEAST_BETWEEN + " more than uneven"
                : null;
    }

    private double perTick() {
        return settings.speed() / 20;
    }

    @Override
    protected boolean begin() {
        wake(Instrument.SUN);
        CompoundTag shape = new CompoundTag();
        shape.putIntArray("out", out);
        shape.putDouble("start", START);
        shape.putDouble("speed", perTick());
        shape.putDouble("reach", settings.reach());
        shape.putDouble("height", settings.height());
        show(BulaAttacks.FIRE_RINGS, middle, over + 2, shape);
        play(RAISE);
        for (int ring : out) {
            cue(ring).clip(PULSE).hit(() -> sound(middle, SoundEvents.FIRECHARGE_USE, 3, 0.5F));
        }
        int home = out[out.length - 1] + PULSE.ticks() - PULSE.moment();
        loop("judgment_wait", 0, home);
        at(home, () -> play(END));
        at(Math.max(over, home + END.ticks()), this::finish);
        sound(boss.position(), SoundEvents.BEACON_POWER_SELECT, 4, 0.5F);
        return true;
    }

    @Override
    protected void act() {
        for (int i = 0; i < out.length; i++) {
            double radius = START + (tick - out[i]) * perTick();
            if (tick >= out[i] && radius <= settings.reach()) {
                burn(radius, hit.get(i));
            }
        }
    }

    private void burn(double radius, Pass already) {
        double half = settings.width() / 2;
        double most = radius + half + 1;
        for (LivingEntity one : victims(new AABB(middle, middle).inflate(most, most + 4, most))) {
            Vec3 way = one.position().subtract(middle).multiply(1, 0, 1);
            double away = way.length();
            double room = half + one.getBbWidth() / 2;
            if (away < radius - room || away > radius + perTick() + room) {
                continue;
            }
            double over = one.getY() - new Track(level, middle, way, away).end().y;
            if (over <= settings.height()
                    && over >= -DEEP
                    && already.hits(one, tick)
                    && hurt(one, DAMAGE, settings.damage(), null)) {
                one.igniteForSeconds((float) settings.fireSeconds());
            }
        }
    }
}
