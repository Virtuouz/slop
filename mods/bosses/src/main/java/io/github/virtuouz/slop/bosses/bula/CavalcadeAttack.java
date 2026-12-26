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
import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The Pale Cavalcade. Lanes of mist lie over the land from under him past his prey, with as much
 * room between them. Horses run down them. From the second phase on, a second row comes in the
 * gaps. Each row hits anyone at most once.
 */
final class CavalcadeAttack extends BulaAttack<CavalcadeAttack.Numbers> {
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
            double throwStrength) {
        static final Numbers USUAL = new Numbers(1.8, 5, 3, 20, 60, 1.8, 28, 1.1);

        static final Codec<Numbers> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        number("warn_seconds", 0.2, 1.85, USUAL.warnSeconds)
                                                .forGetter(Numbers::warnSeconds),
                                        count("lanes", 1, 15, USUAL.lanes)
                                                .forGetter(Numbers::lanes),
                                        number("width", 1, 10, USUAL.width)
                                                .forGetter(Numbers::width),
                                        number("speed", 1, 100, USUAL.speed)
                                                .forGetter(Numbers::speed),
                                        number("length", 5, 120, USUAL.length)
                                                .forGetter(Numbers::length),
                                        number("second_seconds", 0.5, 20, USUAL.secondSeconds)
                                                .forGetter(Numbers::secondSeconds),
                                        number("damage", 0, 1000, USUAL.damage)
                                                .forGetter(Numbers::damage),
                                        number("throw_strength", 0, 5, USUAL.throwStrength)
                                                .forGetter(Numbers::throwStrength))
                                .apply(i, Numbers::new));
    }

    static final ResourceLocation DAMAGE = SlopBosses.id("pale_cavalcade");

    /** Its moment is when the horses are let go. */
    private static final Clip CLIP = Clip.of("bula", "cavalcade");

    // How far behind his middle they come out of the cloud.
    private static final double BEHIND = 4;
    // From a horse's nose back over its legs, and how high it is.
    private static final double HORSE = 3;
    private static final double TALL = 3;

    /** Some lanes that are run at the same time. */
    private record Row(int shown, int runs, List<Track> lanes, Pass hit) {}

    private final List<Row> rows = new ArrayList<>();
    private Vec3 from;
    private Vec3 way;

    CavalcadeAttack(Start<Numbers> start) {
        super(start);
    }

    @Override
    protected boolean begin() {
        wake(Instrument.HORSES);
        Cue letGo = cue(CLIP.moment()).clip(CLIP);
        int count = phase == 1 ? 1 : 2;
        for (int i = 0; i < count; i++) {
            int runs = CLIP.moment() + i * ticks(settings.secondSeconds());
            int shown = Math.max(1, runs - ticks(settings.warnSeconds()));
            rows.add(new Row(shown, runs, new ArrayList<>(), new Pass()));
        }
        int over =
                rows.get(rows.size() - 1).runs
                        + (int) Math.ceil(settings.length() * 20 / settings.speed());
        at(Math.max(letGo.clipEnd(), over), this::finish);
        sound(boss.position(), SoundEvents.SKELETON_HORSE_AMBIENT, 4, 0.6F);
        return true;
    }

    @Override
    protected boolean turns() {
        return way == null;
    }

    private void aim() {
        Vec3 ground = Terrain.on(level, boss.position());
        way =
                everyone().stream()
                        .findFirst()
                        .map(one -> one.position().subtract(ground).multiply(1, 0, 1))
                        .filter(line -> line.lengthSqr() > 1)
                        .orElseGet(() -> Vec3.directionFromRotation(0, boss.yBodyRot))
                        .normalize();
        from = ground.subtract(way.scale(BEHIND));
    }

    @Override
    protected void act() {
        for (int i = 0; i < rows.size(); i++) {
            Row row = rows.get(i);
            if (tick == row.shown) {
                lay(row, settings.lanes() - i);
            }
            if (tick == row.runs) {
                sound(boss.position(), SoundEvents.SKELETON_HORSE_DEATH, 4, 0.7F);
            }
            double start = (tick - row.runs) * settings.speed() / 20;
            if (start >= 0 && start <= settings.length()) {
                trample(row, start);
            }
        }
    }

    /** One lane more or less moves a row by half a step, and so into the other's gaps. */
    private void lay(Row row, int count) {
        if (way == null) {
            aim();
        }
        Vec3 side = new Vec3(-way.z, 0, way.x).scale(2 * settings.width());
        for (int i = 0; i < count; i++) {
            Vec3 start = from.add(side.scale(i - (count - 1) / 2.0));
            row.lanes.add(new Track(level, start, way, settings.length()));
        }
        CompoundTag shape = new CompoundTag();
        shape.putDouble("x", way.x);
        shape.putDouble("z", way.z);
        shape.putDouble("length", settings.length());
        shape.putDouble("width", settings.width());
        shape.putDouble("speed", settings.speed() / 20);
        shape.putInt("lanes", count);
        shape.putInt("warn", row.runs - tick);
        int ticks = row.runs - tick + (int) Math.ceil(settings.length() * 20 / settings.speed());
        show(BulaAttacks.HORSES, from, ticks + 2, shape);
    }

    private void trample(Row row, double start) {
        double stop = Math.min(settings.length(), start + settings.speed() / 20);
        double half = settings.width() / 2;
        for (Track lane : row.lanes) {
            AABB near =
                    new AABB(lane.at(start), lane.at(stop))
                            .inflate(half + HORSE + 1, TALL + 2, half + HORSE + 1);
            for (LivingEntity one : victims(near)) {
                if (lane.touches(one.getBoundingBox(), start - HORSE, stop, half - 0.2, 0, TALL)
                        && row.hit.hits(one, tick)
                        && hurt(one, DAMAGE, settings.damage(), null)) {
                    fling(one, one.position().subtract(way), settings.throwStrength());
                }
            }
        }
        if (tick % 5 == 0) {
            Vec3 middle = row.lanes.get(row.lanes.size() / 2).at(stop);
            sound(middle, SoundEvents.HORSE_GALLOP, 3, 0.7F);
        }
    }
}
