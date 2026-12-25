package io.github.virtuouz.slop.bosses.beam;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.phys.Vec3;

/**
 * Where a beam is, and where it will be. The server's hits, the ground's warning and the drawn
 * column all ask this.
 *
 * <p>The column runs from its start through the point it aims at, {@code length} blocks long. What
 * it aims at is known tick by tick of the column: all of it at once for a path of points, and a
 * short way ahead for a beam that follows someone.
 */
public final class BeamShape {
    /** The column opens to its full width over these ticks. */
    public static final int OPENING = 4;

    // Between two ticks the far end moves at most this far before another step is put in between.
    private static final double STEP = 1.5;

    /**
     * The beam at one moment of the column.
     *
     * @param tick of the column, from 0
     */
    public record Capsule(int tick, Vec3 from, Vec3 to, double radius) {}

    private final double radius;
    private final double length;
    private final int ticks;
    private final List<Vec3> aims = new ArrayList<>();
    private Vec3 start;
    private int changes;

    public BeamShape(BeamDefinition definition, Vec3 start) {
        radius = definition.radius();
        length = definition.length();
        ticks = BeamClock.of(definition).columnTicks();
        this.start = start;
    }

    public Vec3 start() {
        return start;
    }

    public double length() {
        return length;
    }

    /** Counts up whenever something here changes. */
    public int changes() {
        return changes;
    }

    public void moveStart(Vec3 to) {
        if (to.distanceToSqr(start) > 0.04) {
            start = to;
            changes++;
        }
    }

    /** How many ticks of the column have their aim. */
    public int known() {
        return aims.size();
    }

    public List<Vec3> aims() {
        return aims;
    }

    /** Sets what is aimed at from this tick of the column on. */
    public void aim(int from, List<Vec3> points) {
        if (from > aims.size()) {
            throw new IllegalArgumentException("ticks before " + from + " have no aim");
        }
        aims.subList(from, aims.size()).clear();
        aims.addAll(points.subList(0, Math.min(points.size(), ticks - from)));
        changes++;
    }

    /** What is aimed at in this tick, or in the nearest one that is known. */
    public Vec3 aimAt(int tick) {
        return aims.get(Math.clamp(tick, 0, aims.size() - 1));
    }

    public Vec3 end(Vec3 aim) {
        Vec3 way = aim.subtract(start);
        return way.lengthSqr() < 1e-6
                ? start.add(0, -length, 0)
                : start.add(way.normalize().scale(length));
    }

    public double radiusAt(int tick) {
        return radius * Math.min(1, (tick + 1.0) / OPENING);
    }

    /**
     * The places it passes during one tick of the column, so that a sweep faster than it is wide
     * skips nothing.
     */
    public List<Capsule> during(int tick) {
        if (tick < 0 || tick >= aims.size()) {
            return List.of();
        }
        List<Capsule> capsules = new ArrayList<>();
        Vec3 to = end(aims.get(tick));
        if (tick > 0) {
            Vec3 before = aims.get(tick - 1);
            int steps = (int) Math.ceil(end(before).distanceTo(to) / STEP);
            for (int i = 1; i < steps; i++) {
                Vec3 aim = before.lerp(aims.get(tick), (double) i / steps);
                capsules.add(new Capsule(tick, start, end(aim), radiusAt(tick)));
            }
        }
        capsules.add(new Capsule(tick, start, to, radiusAt(tick)));
        return capsules;
    }

    /** Everything from this tick of the column on, as far as it is known. */
    public List<Capsule> from(int tick) {
        List<Capsule> capsules = new ArrayList<>();
        for (int i = Math.max(0, tick); i < aims.size(); i++) {
            capsules.addAll(during(i));
        }
        return capsules;
    }
}
