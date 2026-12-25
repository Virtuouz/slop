package io.github.virtuouz.slop.bosses.beam;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** What a beam aims at while its column stands. Make one with the methods here. */
public sealed interface BeamPath {
    /** Onto one point. */
    static BeamPath at(Vec3 point) {
        return new Points(List.of(point));
    }

    /** From point to point at an even speed, over the time the column stands. */
    static BeamPath sweep(List<Vec3> points) {
        if (points.isEmpty()) {
            throw new IllegalArgumentException("a beam needs a point to aim at");
        }
        return new Points(List.copyOf(points));
    }

    /**
     * After something that moves, no faster than this. The ground shows its way a moment ahead.
     *
     * @param wanted where it would like to aim; null when there is nothing, and it stays
     * @param speed in blocks a second
     */
    static BeamPath follow(Supplier<@Nullable Vec3> wanted, double speed) {
        return new Following(wanted, speed);
    }

    static BeamPath follow(Entity target, double speed) {
        return follow(
                () -> target.isAlive() && !target.isRemoved() ? target.position() : null, speed);
    }

    /** The aim of each tick of a path of points, spread by length. */
    static List<Vec3> spread(List<Vec3> points, int ticks) {
        double whole = 0;
        for (int i = 1; i < points.size(); i++) {
            whole += points.get(i).distanceTo(points.get(i - 1));
        }
        List<Vec3> aims = new ArrayList<>(ticks);
        for (int tick = 0; tick < ticks; tick++) {
            double left = ticks == 1 ? 0 : whole * tick / (ticks - 1);
            Vec3 aim = points.getLast();
            for (int i = 1; i < points.size(); i++) {
                double leg = points.get(i).distanceTo(points.get(i - 1));
                if (leg > 0 && left <= leg) {
                    aim = points.get(i - 1).lerp(points.get(i), left / leg);
                    break;
                }
                left -= leg;
            }
            aims.add(whole == 0 ? points.getFirst() : aim);
        }
        return aims;
    }

    record Points(List<Vec3> points) implements BeamPath {}

    record Following(Supplier<@Nullable Vec3> wanted, double speed) implements BeamPath {}
}
