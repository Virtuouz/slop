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
 * The Pale Cavalcade. Lanes of mist lie over the land from under him past his prey, with as much
 * room between them. Horses run down them. From the second phase on, a second row comes in the
 * gaps. Each row hits anyone at most once.
 */
final class CavalcadeAttack extends Attack {
    /**
     * @param warnSeconds a row's lanes are shown before it runs
     * @param lanes in the first row; the second has one less, in the gaps
     * @param width of a lane, and of the gap beside it
     * @param speed blocks a second
     * @param length of the lanes
     * @param secondSeconds the second row runs so much later
     */
    record Numbers(
            double warnSeconds,
            int lanes,
            double width,
            double speed,
            double length,
            double secondSeconds,
            double damage,
            double throwStrength) {}

    static final Numbers NUMBERS = new Numbers(1.8, 5, 3, 20, 60, 1.8, 28, 1.1);

    /** Clip {@code cavalcade}: when the horses are let go. */
    private static final int LET_GO = 38;

    private static final int CLIP = 124;
    // How far behind his middle they come out of the cloud.
    private static final double BEHIND = 4;
    private static final double HORSE = 1.4;
    private static final double TALL = 2.4;

    /** Some lanes that are run at the same time. */
    private record Row(int shown, int runs, List<Track> lanes, Set<UUID> hit) {}

    private final List<Row> rows = new ArrayList<>();
    private Vec3 from;
    private Vec3 way;

    CavalcadeAttack(BulaFight fight, Boss boss) {
        super(fight, boss);
    }

    @Override
    Instrument instrument() {
        return Instrument.HORSES;
    }

    @Override
    void begin() {
        boss.play("cavalcade", CLIP);
        int count = boss.phase() == 0 ? 1 : 2;
        for (int i = 0; i < count; i++) {
            int runs = LET_GO + i * ticks(NUMBERS.secondSeconds());
            int shown = Math.max(1, runs - ticks(NUMBERS.warnSeconds()));
            rows.add(new Row(shown, runs, new ArrayList<>(), new HashSet<>()));
        }
        sound(boss.position(), SoundEvents.SKELETON_HORSE_AMBIENT, 4, 0.6F);
    }

    @Override
    boolean turns() {
        return way == null;
    }

    private void aim() {
        Vec3 ground = Terrain.on(level, boss.position());
        way =
                fight.prey(boss).stream()
                        .findFirst()
                        .map(one -> one.position().subtract(ground).multiply(1, 0, 1))
                        .filter(line -> line.lengthSqr() > 1)
                        .orElseGet(() -> Vec3.directionFromRotation(0, boss.yBodyRot))
                        .normalize();
        from = ground.subtract(way.scale(BEHIND));
    }

    @Override
    void act() {
        for (int i = 0; i < rows.size(); i++) {
            Row row = rows.get(i);
            if (tick == row.shown) {
                lay(row, NUMBERS.lanes() - i);
            }
            if (tick == row.runs) {
                sound(boss.position(), SoundEvents.SKELETON_HORSE_DEATH, 4, 0.7F);
            }
            double start = (tick - row.runs) * NUMBERS.speed() / 20;
            if (start >= 0 && start <= NUMBERS.length()) {
                trample(row, start);
            }
        }
        int over =
                rows.get(rows.size() - 1).runs
                        + (int) Math.ceil(NUMBERS.length() * 20 / NUMBERS.speed());
        if (tick >= Math.max(CLIP, over)) {
            finish();
        }
    }

    /** One lane more or less moves a row by half a step, and so into the other's gaps. */
    private void lay(Row row, int count) {
        if (way == null) {
            aim();
        }
        Vec3 side = new Vec3(-way.z, 0, way.x).scale(2 * NUMBERS.width());
        for (int i = 0; i < count; i++) {
            Vec3 start = from.add(side.scale(i - (count - 1) / 2.0));
            row.lanes.add(new Track(level, start, way, NUMBERS.length()));
        }
    }

    private void trample(Row row, double start) {
        double stop = Math.min(NUMBERS.length(), start + NUMBERS.speed() / 20);
        double half = NUMBERS.width() / 2;
        for (Track lane : row.lanes) {
            AABB near =
                    new AABB(lane.at(start), lane.at(stop))
                            .inflate(half + HORSE + 1, TALL + 2, half + HORSE + 1);
            for (LivingEntity one : victims(near)) {
                if (lane.touches(one.getBoundingBox(), start - HORSE, stop, half - 0.2, 0, TALL)
                        && row.hit.add(one.getUUID())
                        && hurt(one, "pale_cavalcade", NUMBERS.damage(), null)) {
                    fling(one, one.position().subtract(way), NUMBERS.throwStrength());
                }
            }
        }
        if (tick % 5 == 0) {
            Vec3 middle = row.lanes.get(row.lanes.size() / 2).at(stop);
            sound(middle, SoundEvents.HORSE_GALLOP, 3, 0.7F);
        }
    }
}
