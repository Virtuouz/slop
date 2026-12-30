package io.github.virtuouz.slop.combat.impl.clip;

import java.util.function.ToDoubleFunction;
import org.jetbrains.annotations.Nullable;

/** One guard. Impacts temporarily replace the hold without resetting its breathing cycle. */
public final class GuardClock {
    private boolean up;
    private long changed;
    private long struck;
    private String impact = "";
    private double distance, stride;
    private float walking, before;

    public record Frame(String slot, double tick, float weight, double phase, float walking) {}

    public void hit(String slot, long now) {
        impact = slot;
        struck = now;
    }

    public void tick(boolean raised, long now, double travel, boolean shield) {
        if (raised != up) {
            changed = now;
            up = raised;
            // A break drops the guard in the same packet batch. A reply can do so too.
            boolean interrupted = impact.equals("broken") || impact.equals("perfect");
            if (now - struck > 1 || !up && !interrupted) impact = "";
        }
        distance += stride;
        stride = up ? Math.min(2, travel / (shield ? .043 : .108)) : 0;
        before = walking;
        walking = (float) Math.clamp(walking + (stride > .1 ? .5 : -.5), 0, 1);
    }

    @Nullable
    public Frame at(long now, float partial, ToDoubleFunction<String> length) {
        double age = now - changed + partial;
        double since = now - struck + partial;
        if (!impact.isEmpty()) {
            double end = length.applyAsDouble(impact);
            if (since < end) {
                float weight = up && !impact.equals("broken") ? 1 : fade(end - since);
                return new Frame(impact, since, weight, 0, 0);
            }
            if (!up) return null;
        }
        if (!up) {
            if (changed == 0) return null;
            double remaining = length.applyAsDouble("release") - age;
            return remaining > 0 ? new Frame("release", age, fade(remaining), 0, 0) : null;
        }
        float weight = (float) Math.min(1, age);
        double held = age - length.applyAsDouble("raise");
        if (held < 0) return new Frame("raise", age, weight, 0, 0);
        double loop = length.applyAsDouble("hold");
        if (loop <= 0) return null;
        return new Frame(
                "hold",
                held % loop,
                weight,
                distance + stride * partial,
                before + (walking - before) * partial);
    }

    private static float fade(double remaining) {
        return (float) Math.min(1, remaining / 2);
    }
}
