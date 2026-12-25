package io.github.virtuouz.slop.bosses.bula;

import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.Bula.Instrument;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Solar Judgment. Light runs inward over the ground, then rings of fire run out from under him, no
 * higher than a knee: they are jumped, or rolled through. Each ring hits anyone at most once.
 */
final class JudgmentAttack extends Attack {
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
            double fireSeconds) {}

    static final Numbers NUMBERS = new Numbers(1.9, 3, 1.5, 0.35, 9, 30, 0.9, 0.8, 22, 3);

    private static final int RAISE_CLIP = 30;
    private static final int PULSE_CLIP = 20;

    /** Clip {@code judgment_pulse}: when the ring goes out. */
    private static final int PULSE = 8;

    private static final int END_CLIP = 40;
    private static final double START = 2;
    // Whoever dives or stands on a tree above it is out of it.
    private static final double DEEP = 2.5;

    private final int[] out;
    private final List<Set<UUID>> hit = new ArrayList<>();
    private final Vec3 middle;
    private final int over;

    JudgmentAttack(BulaFight fight, Boss boss) {
        super(fight, boss);
        middle = Terrain.on(level, boss.position());
        out = new int[NUMBERS.rings() + Math.min(2, boss.phase())];
        double at = NUMBERS.warnSeconds();
        for (int i = 0; i < out.length; i++) {
            out[i] = ticks(at);
            double other = boss.phase() == 0 ? 0 : NUMBERS.uneven() * (i % 2 == 0 ? -1 : 1);
            at += NUMBERS.between() + other;
            hit.add(new HashSet<>());
        }
        over = out[out.length - 1] + (int) Math.ceil(NUMBERS.reach() / perTick());
    }

    private static double perTick() {
        return NUMBERS.speed() / 20;
    }

    @Override
    Instrument instrument() {
        return Instrument.SUN;
    }

    @Override
    void begin() {
        boss.play("judgment", RAISE_CLIP);
        boss.loop("judgment_wait");
        sound(boss.position(), SoundEvents.BEACON_POWER_SELECT, 4, 0.5F);
    }

    @Override
    void act() {
        for (int i = 0; i < out.length; i++) {
            if (tick == out[i] - PULSE) {
                boss.play("judgment_pulse", PULSE_CLIP);
            }
            if (tick == out[i]) {
                sound(middle, SoundEvents.FIRECHARGE_USE, 3, 0.5F);
            }
            double radius = START + (tick - out[i]) * perTick();
            if (tick >= out[i] && radius <= NUMBERS.reach()) {
                burn(radius, hit.get(i));
            }
        }
        int home = out[out.length - 1] + PULSE_CLIP - PULSE;
        if (tick == home) {
            boss.loop("");
            boss.play("judgment_end", END_CLIP);
        }
        if (tick >= Math.max(over, home + END_CLIP)) {
            finish();
        }
    }

    private void burn(double radius, Set<UUID> already) {
        double half = NUMBERS.width() / 2;
        double most = radius + half + 1;
        for (LivingEntity one : victims(new AABB(middle, middle).inflate(most, most + 4, most))) {
            Vec3 way = one.position().subtract(middle).multiply(1, 0, 1);
            double away = way.length();
            double room = half + one.getBbWidth() / 2;
            if (away < radius - room
                    || away > radius + perTick() + room
                    || already.contains(one.getUUID())) {
                continue;
            }
            double over = one.getY() - new Track(level, middle, way, away).end().y;
            if (over <= NUMBERS.height() && over >= -DEEP) {
                already.add(one.getUUID());
                if (hurt(one, "solar_judgment", NUMBERS.damage(), null)) {
                    one.igniteForSeconds((float) NUMBERS.fireSeconds());
                }
            }
        }
    }
}
