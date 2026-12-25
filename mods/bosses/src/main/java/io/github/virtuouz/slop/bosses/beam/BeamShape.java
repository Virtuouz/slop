package io.github.virtuouz.slop.bosses.beam;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.world.phys.Vec3;

/**
 * Where a beam is, and where it will be. The server's hits, the ground's warning and the drawn
 * column all ask this.
 *
 * <p>The column runs from its start through the point it aims at, {@code length} blocks long. What
 * it aims at is known tick by tick of the column: all of it at once for a path of points, and a
 * short way ahead for a beam that follows someone.
 *
 * <p>A beam out of the sky has no place it starts from. It always falls the same way, {@code
 * length} blocks past what it aims at, so that everyone sees it come out of one spot of the sky.
 */
public final class BeamShape {
    /** The column opens to its full width over these ticks. */
    public static final int OPENING = 4;

    // One out of the sky is far wider, and takes its time.
    private static final int SKY_OPENING = 20;

    // How far up a beam out of the sky is worked out: past whatever can be built or flown to.
    private static final double SKY_REACH = 340;

    // Between two ticks the far end moves at most this far before another step is put in between.
    private static final double STEP = 1.5;

    /**
     * The beam at one moment of the column.
     *
     * @param tick of the column, from 0
     * @param sky it comes out of the sky: its light falls the same way everywhere
     */
    public record Capsule(int tick, Vec3 from, Vec3 to, double radius, boolean sky) {
        /** Where the light that falls on this place comes from. */
        public Vec3 light(Vec3 on) {
            return sky ? on.add(from.subtract(to)) : from;
        }
    }

    private final double radius;
    private final double length;
    private final int ticks;
    private final List<Vec3> aims = new ArrayList<>();
    private final Optional<Vec3> sky;
    private Vec3 start;
    private int changes;

    public BeamShape(BeamDefinition definition, Vec3 start) {
        this(definition, start, Optional.empty());
    }

    /**
     * @param sky toward the light, for a beam out of the sky: {@link BeamSource#sky}
     */
    public BeamShape(BeamDefinition definition, Vec3 start, Optional<Vec3> sky) {
        radius = definition.radius();
        length = definition.length();
        ticks = BeamClock.of(definition).columnTicks();
        this.start = start;
        this.sky = sky;
    }

    /** Where it starts; for one out of the sky, high over what it first aims at. */
    public Vec3 start() {
        return startOf(aims.isEmpty() ? start : aims.getFirst());
    }

    /** Where it starts while it aims at this. */
    public Vec3 startOf(Vec3 aim) {
        return sky.map(toward -> aim.add(toward.scale(SKY_REACH))).orElse(start);
    }

    /** Toward the light, for a beam out of the sky. */
    public Optional<Vec3> sky() {
        return sky;
    }

    public double length() {
        return length;
    }

    /** Counts up whenever something here changes. */
    public int changes() {
        return changes;
    }

    public void moveStart(Vec3 to) {
        if (sky.isEmpty() && to.distanceToSqr(start) > 0.04) {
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
        if (sky.isPresent()) {
            return aim.subtract(sky.get().scale(length));
        }
        Vec3 way = aim.subtract(start);
        return way.lengthSqr() < 1e-6
                ? start.add(0, -length, 0)
                : start.add(way.normalize().scale(length));
    }

    private int opening() {
        return sky.isPresent() ? SKY_OPENING : OPENING;
    }

    public double radiusAt(int tick) {
        return radius * Math.min(1, (tick + 1.0) / opening());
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
                capsules.add(capsule(tick, aim));
            }
        }
        capsules.add(capsule(tick, aims.get(tick)));
        return capsules;
    }

    private Capsule capsule(int tick, Vec3 aim) {
        return new Capsule(tick, startOf(aim), end(aim), radiusAt(tick), sky.isPresent());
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
