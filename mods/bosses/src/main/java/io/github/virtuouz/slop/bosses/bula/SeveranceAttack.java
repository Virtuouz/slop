package io.github.virtuouz.slop.bosses.bula;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.attack.Clip;
import io.github.virtuouz.slop.bosses.attack.Cue;
import io.github.virtuouz.slop.bosses.attack.Pass;
import io.github.virtuouz.slop.bosses.attack.Terrain;
import io.github.virtuouz.slop.bosses.attack.Track;
import io.github.virtuouz.slop.bosses.entity.Bula.Instrument;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Lunar Severance. A pale line shows the way of the crescent. It flies along it at chest height,
 * hangs still at the end while the way back is aimed anew and shown, and returns. Each way hits
 * anyone at most once.
 */
final class SeveranceAttack extends BulaAttack<SeveranceAttack.Numbers> {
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
            int returns) {
        static final Numbers USUAL = new Numbers(1.5, 0.7, 24, 5.5, 9, 26, 1);

        static final Codec<Numbers> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        number("warn_seconds", 0.2, 2.15, USUAL.warnSeconds)
                                                .forGetter(Numbers::warnSeconds),
                                        number("turn_seconds", 0.2, 10, USUAL.turnSeconds)
                                                .forGetter(Numbers::turnSeconds),
                                        number("speed", 1, 100, USUAL.speed)
                                                .forGetter(Numbers::speed),
                                        number("width", 0.5, 20, USUAL.width)
                                                .forGetter(Numbers::width),
                                        number("beyond", 0, 30, USUAL.beyond)
                                                .forGetter(Numbers::beyond),
                                        number("damage", 0, 1000, USUAL.damage)
                                                .forGetter(Numbers::damage),
                                        count("returns", 1, 5, USUAL.returns)
                                                .forGetter(Numbers::returns))
                                .apply(i, Numbers::new));
    }

    static final ResourceLocation DAMAGE = SlopBosses.id("lunar_severance");

    /** Its moment is when the crescent leaves the hand. */
    private static final Clip THROW = Clip.of("bula", "severance");

    /** Its moment is when it is back in the hand. */
    private static final Clip CATCH = Clip.of("bula", "severance_catch").stretching(1, 1);

    private static final String WAIT = "severance_wait";
    // From the hand down to the ground's line, and up again.
    private static final int DROP = 6;
    // The cut in the ground is seen for so long.
    private static final int CLOSES = 26;
    private static final double START = 4;
    private static final double LONGEST = 44;
    private static final double LOW = 0.7;
    private static final double HIGH = 1.8;

    private Pass hit = new Pass();
    private final int ways = 2 * (settings.returns() + (phase >= 3 ? 1 : 0));
    private Track track;
    private int way;
    // Ticks: when the way now is shown, and when the crescent is at its start.
    private int shown;
    private int flies;

    SeveranceAttack(Start<Numbers> start) {
        super(start);
    }

    @Override
    protected boolean begin() {
        wake(Instrument.MOON);
        cue(THROW.moment())
                .clip(THROW)
                .hit(() ->
                        sound(
                                part("hand_right_2"),
                                SoundEvents.TRIDENT_RIPTIDE_3.value(),
                                3,
                                0.6F));
        loop(WAIT);
        flies = THROW.moment() + DROP;
        shown = Math.max(1, flies - ticks(settings.warnSeconds()));
        sound(boss.position(), SoundEvents.AMETHYST_BLOCK_CHIME, 4, 0.5F);
        return true;
    }

    @Override
    protected boolean turns() {
        // The line is laid, and he has turned to it.
        return track == null;
    }

    private void aim() {
        List<LivingEntity> prey = everyone();
        Vec3 ground = Terrain.on(level, boss.position());
        Vec3 ahead = Vec3.directionFromRotation(0, boss.yBodyRot);
        Vec3 from = track == null ? ground.add(ahead.scale(START)) : track.end();
        // Another one each time, if there are others.
        Vec3 to =
                prey.isEmpty()
                        ? track == null ? from.add(ahead.scale(14)) : ground
                        : prey.get(way % prey.size()).position();
        Vec3 line = to.subtract(from).multiply(1, 0, 1);
        double length = Math.min(LONGEST, line.length() + settings.beyond());
        track = new Track(level, from, line.lengthSqr() < 1 ? ahead : line, length);
        hit = new Pass();
        Vec3 flat = track.end().subtract(track.at(0)).multiply(1, 0, 1).normalize();
        CompoundTag shape = new CompoundTag();
        shape.putDouble("x", flat.x);
        shape.putDouble("z", flat.z);
        shape.putDouble("length", track.length());
        shape.putDouble("width", settings.width());
        shape.putDouble("speed", perTick());
        shape.putInt("warn", flies - tick);
        shape.putBoolean("waits", way > 0);
        show(BulaAttacks.CRESCENT, track.at(0), flies - tick + flight() + CLOSES, shape);
        if (way > 0) {
            sound(track.at(0), SoundEvents.BEACON_POWER_SELECT, 3, 0.7F);
        }
    }

    private double perTick() {
        return settings.speed() / 20;
    }

    private int flight() {
        return (int) Math.ceil(track.length() / perTick());
    }

    @Override
    protected void act() {
        if (tick == shown) {
            aim();
        }
        if (track != null && tick >= flies && way < ways) {
            fly();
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
            // The last way ends in his hand.
            Cue caught = cue(tick + Math.max(DROP, CATCH.moment() + 1)).clip(CATCH);
            at(caught.hitTick() - CATCH.moment(), () -> endLoop(WAIT));
            at(caught.clipEnd(), this::finish);
        } else {
            shown = tick + 1;
            flies = shown + ticks(settings.turnSeconds());
        }
    }

    private void cut(double start, double stop) {
        double half = settings.width() / 2;
        AABB near = new AABB(track.at(start), track.at(stop)).inflate(half + 1, 4, half + 1);
        for (LivingEntity one : victims(near)) {
            if (track.touches(one.getBoundingBox(), start, stop, half, LOW, HIGH)
                    && hit.hits(one, tick)) {
                hurt(one, DAMAGE, settings.damage(), null);
            }
        }
    }
}
