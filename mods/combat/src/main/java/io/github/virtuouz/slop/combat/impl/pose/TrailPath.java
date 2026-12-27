package io.github.virtuouz.slop.combat.impl.pose;

import java.util.ArrayList;
import net.minecraft.world.phys.Vec3;

/** Where a striking edge was lately, and the smooth curve through it. */
public final class TrailPath {
    // A drawn pose may turn the wrist at once. The curve takes this long over it, in ticks to each
    // side. Longer cuts across the arc of a fast blade.
    private static final double ROUND = 0.78;
    // How much a sample counts against its neighbors.
    private static final double OWN = 0.2;

    /** The edge at one moment, in ticks: a point further down and the tip. */
    public record Cut(double time, Vec3 inside, Vec3 tip) {
        Cut mix(Cut other, double part) {
            return new Cut(
                    time + (other.time - time) * part,
                    inside.lerp(other.inside, part),
                    tip.lerp(other.tip, part));
        }
    }

    /** Hears of the curve's short pieces, oldest first. */
    @FunctionalInterface
    public interface Strip {
        void draw(Cut from, Cut to);
    }

    private final ArrayList<Cut> cuts = new ArrayList<>();

    public void clear() {
        cuts.clear();
    }

    /** Drops what is older than this. */
    public void forget(double before) {
        int old = 0;
        while (old < cuts.size() && cuts.get(old).time < before) {
            old++;
        }
        cuts.subList(0, old).clear();
    }

    /** A second one at the same moment replaces the first. */
    public void add(Cut cut) {
        if (!cuts.isEmpty() && cut.time - cuts.getLast().time < 0.001) {
            cuts.removeLast();
        }
        cuts.add(cut);
    }

    public boolean isEmpty() {
        return cuts.isEmpty();
    }

    public Cut last() {
        return cuts.getLast();
    }

    /** Whether there is anything to draw. */
    public boolean drawable() {
        return cuts.size() > 1;
    }

    /**
     * Arcs that share position and direction halfway between two samples. The curve ends on the
     * last sample, where the weapon is.
     *
     * @param fine with more pieces, and with sudden turns of the pose rounded off
     */
    public void draw(boolean fine, Strip out) {
        if (!drawable()) {
            return;
        }
        Cut from = cuts.getFirst();
        Cut control = control(1, fine);
        for (int i = 1; i < cuts.size() - 1; i++) {
            Cut next = control(i + 1, fine);
            Cut to = control.mix(next, 0.5);
            Cut previous = from;
            int pieces = fine ? Math.clamp((int) Math.ceil((to.time - from.time) * 14), 2, 8) : 2;
            for (int j = 1; j <= pieces; j++) {
                double t = (double) j / pieces;
                Cut point = j == pieces ? to : from.mix(control, t).mix(control.mix(to, t), t);
                out.draw(previous, point);
                previous = point;
            }
            from = to;
            control = next;
        }
        out.draw(from, cuts.getLast());
    }

    /**
     * The sample, averaged with those on both sides. They count less the further away they are in
     * time, so the frame rate doesn't change the curve. Straight parts stay as they are.
     */
    private Cut control(int i, boolean fine) {
        Cut at = cuts.get(i);
        if (!fine || i == cuts.size() - 1) {
            return at;
        }
        Cut result = at;
        double total = OWN;
        for (int a = i - 1, b = i + 1; a >= 0 && b < cuts.size(); a--, b++) {
            Cut left = cuts.get(a);
            Cut right = cuts.get(b);
            double away = Math.max(at.time - left.time, right.time - at.time) / ROUND;
            if (away >= 1) {
                break;
            }
            double weight = (1 - away * away) * (1 - away * away);
            Cut chord = left.mix(right, (at.time - left.time) / (right.time - left.time));
            total += weight;
            result = result.mix(chord, weight / total);
        }
        return result;
    }
}
