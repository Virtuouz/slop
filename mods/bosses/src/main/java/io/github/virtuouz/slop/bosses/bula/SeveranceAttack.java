package io.github.virtuouz.slop.bosses.bula;

import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.Bula.Instrument;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Lunar Severance. A pale line shows the way of the crescent. It flies along it at chest height,
 * hangs still at the end while the way back is aimed anew and shown, and returns. Each way hits
 * anyone at most once.
 */
final class SeveranceAttack extends Attack {
    /**
     * @param warnSeconds the first line is shown before it flies
     * @param turnSeconds it hangs at the far end, and the line back is shown
     * @param speed blocks a second
     * @param width of the crescent
     * @param beyond how far it goes past its prey
     * @param returns how often it flies out and back; one more in the last phase
     */
    record Numbers(
            double warnSeconds,
            double turnSeconds,
            double speed,
            double width,
            double beyond,
            double damage,
            int returns) {}

    static final Numbers NUMBERS = new Numbers(1.5, 0.7, 24, 5.5, 9, 26, 1);

    /** Clip {@code severance}: when the crescent leaves the hand. */
    private static final int THROWN = 38;

    private static final int THROW_CLIP = 52;

    /** Clip {@code severance_catch}: when it is back in the hand. */
    private static final int CAUGHT = 8;

    private static final int CATCH_CLIP = 48;
    // From the hand down to the ground's line, and up again.
    private static final int DROP = 6;
    private static final double START = 4;
    private static final double LONGEST = 44;
    private static final double LOW = 0.7;
    private static final double HIGH = 1.8;

    private final Set<UUID> hit = new HashSet<>();
    private final int ways = 2 * (NUMBERS.returns() + (boss.phase() >= 2 ? 1 : 0));
    private Track track;
    private int way;
    // Ticks: when the way now is shown, and when the crescent is at its start.
    private int shown;
    private int flies;
    // When the last way ends in his hand; 0 until that is known.
    private int caught;

    SeveranceAttack(BulaFight fight, Boss boss) {
        super(fight, boss);
    }

    @Override
    Instrument instrument() {
        return Instrument.MOON;
    }

    @Override
    void begin() {
        boss.play("severance", THROW_CLIP);
        boss.loop("severance_wait");
        flies = THROWN + DROP;
        shown = Math.max(1, flies - ticks(NUMBERS.warnSeconds()));
        sound(boss.position(), SoundEvents.AMETHYST_BLOCK_CHIME, 4, 0.5F);
    }

    @Override
    boolean turns() {
        // The line is laid, and he has turned to it.
        return track == null;
    }

    private void aim() {
        List<LivingEntity> prey = fight.prey(boss);
        Vec3 ground = Terrain.on(level, boss.position());
        Vec3 ahead = Vec3.directionFromRotation(0, boss.yBodyRot);
        Vec3 from = track == null ? ground.add(ahead.scale(START)) : track.end();
        // Another one each time, if there are others.
        Vec3 to =
                prey.isEmpty()
                        ? track == null ? from.add(ahead.scale(14)) : ground
                        : prey.get(way % prey.size()).position();
        Vec3 line = to.subtract(from).multiply(1, 0, 1);
        double length = Math.min(LONGEST, line.length() + NUMBERS.beyond());
        track = new Track(level, from, line.lengthSqr() < 1 ? ahead : line, length);
        hit.clear();
    }

    private double perTick() {
        return NUMBERS.speed() / 20;
    }

    private int flight() {
        return (int) Math.ceil(track.length() / perTick());
    }

    @Override
    void act() {
        if (tick == shown) {
            aim();
        }
        if (tick == THROWN && way == 0) {
            sound(part("hand_right_2"), SoundEvents.TRIDENT_RIPTIDE_3.value(), 3, 0.6F);
        }
        if (track != null && tick >= flies && way < ways) {
            fly();
        }
        if (caught == 0) {
            return;
        }
        if (tick == caught - CAUGHT) {
            boss.loop("");
            boss.play("severance_catch", CATCH_CLIP);
        }
        if (tick >= caught - CAUGHT + CATCH_CLIP) {
            finish();
        }
    }

    private void fly() {
        double start = (tick - flies) * perTick();
        double stop = Math.min(track.length(), start + perTick());
        cut(start, stop);
        if (tick % 4 == 0) {
            sound(track.at(stop), SoundEvents.PLAYER_ATTACK_SWEEP, 2, 0.5F);
        }
        if (tick - flies + 1 < flight()) {
            return;
        }
        way++;
        if (way == ways) {
            caught = tick + Math.max(DROP, CAUGHT + 1);
        } else {
            shown = tick + 1;
            flies = shown + ticks(NUMBERS.turnSeconds());
        }
    }

    private void cut(double start, double stop) {
        double half = NUMBERS.width() / 2;
        AABB near = new AABB(track.at(start), track.at(stop)).inflate(half + 1, 4, half + 1);
        for (LivingEntity one : victims(near)) {
            if (track.touches(one.getBoundingBox(), start, stop, half, LOW, HIGH)
                    && hit.add(one.getUUID())) {
                hurt(one, "lunar_severance", NUMBERS.damage(), null);
            }
        }
    }
}
