package io.github.virtuouz.slop.bosses.entity;

import org.jetbrains.annotations.Nullable;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * Carries one value of a pose from one animation into the next. At the join it goes on as it was
 * moving, and from there bends into the new animation, which runs from its first moment: so nothing
 * jumps, stops or waits. Between joins it changes nothing.
 *
 * @param <V> the kind of value
 */
public abstract class Glide<V> {
    /** The shortest and longest way into an animation, in ticks, and how much an angle adds. */
    private static final double SHORTEST = 6;

    private static final double LONGEST = 24;
    private static final double TICKS_PER_RADIAN = 11;

    public static double duration(double widest) {
        return Math.clamp(widest * TICKS_PER_RADIAN, SHORTEST, LONGEST);
    }

    /** Older than this, in ticks, what was drawn last says nothing about now. */
    private static final double MEMORY = 10;

    /** A speed is only measured over at least this many ticks. */
    private static final double SPAN = 0.25;

    // What was drawn last, and a little before that.
    @Nullable private V last;
    private double lastTick;
    @Nullable private V earlier;
    private double earlierTick;

    // Of the join: what was drawn before it, how that moved, and how far off the new one began.
    @Nullable private V left;
    private double leftTick;
    private Vector3d speed = new Vector3d();
    private Vector3d apart = new Vector3d();
    private Vector3d apartSpeed = new Vector3d();
    private double start;
    private double length;
    // Until the new animation's speed is known, it goes on as it was.
    private boolean coasts;

    /** The step that leads from one value to another. */
    public abstract Vector3d step(V from, V to);

    public abstract V add(V value, Vector3d step);

    /** Turns, by the shortest way. A step is an axis as long as the angle, in radians. */
    public static Glide<Quaterniond> turning() {
        return new Glide<>() {
            @Override
            public Vector3d step(Quaterniond from, Quaterniond to) {
                Quaterniond way = new Quaterniond(to).mul(new Quaterniond(from).conjugate());
                if (way.w < 0) {
                    way.set(-way.x, -way.y, -way.z, -way.w);
                }
                double sine = Math.sqrt(way.x * way.x + way.y * way.y + way.z * way.z);
                double scale = sine < 1.0E-9 ? 2 : 2 * Math.atan2(sine, way.w) / sine;
                return new Vector3d(way.x, way.y, way.z).mul(scale);
            }

            @Override
            public Quaterniond add(Quaterniond value, Vector3d step) {
                double angle = step.length();
                return angle < 1.0E-9
                        ? new Quaterniond(value)
                        : new Quaterniond()
                                .rotationAxis(angle, step.x / angle, step.y / angle, step.z / angle)
                                .mul(value);
            }
        };
    }

    /** Places and sizes. */
    public static Glide<Vector3d> moving() {
        return new Glide<>() {
            @Override
            public Vector3d step(Vector3d from, Vector3d to) {
                return new Vector3d(to).sub(from);
            }

            @Override
            public Vector3d add(Vector3d value, Vector3d step) {
                return new Vector3d(value).add(step);
            }
        };
    }

    /** How far the new animation is from what was drawn last, or 0 if that is too long ago. */
    public double gap(double tick, V made) {
        return remembers(tick) ? step(made, last).length() : 0;
    }

    private boolean remembers(double tick) {
        return last != null && tick >= lastTick && tick - lastTick <= MEMORY;
    }

    /** Another animation begins with this frame, to be reached after so many ticks. */
    public void join(double tick, V made, double ticks) {
        if (!remembers(tick)) {
            return;
        }
        left = last;
        leftTick = lastTick;
        double span = lastTick - earlierTick;
        speed = earlier == null || span < SPAN / 2 ? new Vector3d() : step(earlier, last).div(span);
        start = tick;
        length = ticks;
        apart = step(made, coasting(tick));
        coasts = true;
    }

    private V coasting(double tick) {
        return add(left, new Vector3d(speed).mul(tick - leftTick));
    }

    /**
     * What to draw this frame.
     *
     * @param made what the animation says
     */
    public V show(double tick, V made) {
        if (!remembers(tick)) {
            last = null;
            earlier = null;
            length = 0;
        }
        V shown = made;
        if (length > 0 && tick - start < length) {
            if (coasts && tick - start >= SPAN) {
                coasts = false;
                apartSpeed = step(made, coasting(tick)).sub(apart).div(tick - start);
            }
            shown = coasts ? coasting(tick) : add(made, apart((tick - start) / length));
        } else {
            length = 0;
        }
        if (last != null && (earlier == null || lastTick - earlierTick >= SPAN)) {
            earlier = last;
            earlierTick = lastTick;
        }
        last = shown;
        lastTick = tick;
        return shown;
    }

    /** From how it began, with its speed, to nothing, at rest. */
    private Vector3d apart(double share) {
        double rest = (1 - share) * (1 - share);
        return new Vector3d(apart)
                .mul((1 + 2 * share) * rest)
                .add(new Vector3d(apartSpeed).mul(length * share * rest));
    }
}
