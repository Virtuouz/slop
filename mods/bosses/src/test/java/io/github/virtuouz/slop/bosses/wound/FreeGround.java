package io.github.virtuouz.slop.bosses.wound;

import java.util.Arrays;
import java.util.List;
import net.minecraft.world.phys.Vec3;

/**
 * From where on a field can one still get through a row of blows? Worked out backward: after the
 * last one everywhere is safe. Before each blow it is where it doesn't hit, and from there as far
 * around as one can go in the time.
 *
 * <p>Every rounding is to the worse, so whatever is safe here is safe in the game.
 */
public final class FreeGround {
    /** Blocks a tick, on foot without any effect. */
    public static final double WALK = 4.317 / 20;

    public static final double SPRINT = 5.612 / 20;

    private static final double CELL = 0.25;

    // Half of a cell's diagonal: one stands somewhere in it.
    private static final double OFF = CELL * 0.7072;

    /**
     * @param shows the tick in which its ring is first seen
     * @param falls the tick in which it hits
     */
    public record Blow(Vec3 at, double radius, int shows, int falls) {}

    private final double half;
    private final int cells;

    /**
     * @param half of the side of the field, whose middle is at 0 0
     */
    public FreeGround(double half) {
        this.half = half;
        cells = (int) Math.round(half * 2 / CELL);
    }

    private double middle(int cell) {
        return (cell + 0.5) * CELL - half;
    }

    /** Where one can be at the end of a tick, before the blows after it, and live through them. */
    private boolean[] safeAt(int from, List<Blow> blows, double speed) {
        boolean[] safe = new boolean[cells * cells];
        Arrays.fill(safe, true);
        int now = Integer.MAX_VALUE;
        List<Blow> late =
                blows.stream()
                        .filter(blow -> blow.falls > from)
                        .sorted((a, b) -> b.falls - a.falls)
                        .toList();
        for (Blow blow : late) {
            if (now != blow.falls && now != Integer.MAX_VALUE) {
                safe = around(safe, (now - blow.falls) * speed);
            }
            now = blow.falls;
            for (int i = 0; i < safe.length; i++) {
                double x = middle(i % cells) - blow.at.x;
                double z = middle(i / cells) - blow.at.z;
                safe[i] &= Math.hypot(x, z) > blow.radius + OFF;
            }
        }
        return late.isEmpty() ? safe : around(safe, (now - from) * speed);
    }

    private boolean[] around(boolean[] safe, double far) {
        // From the worst place of one cell to the worst of the other.
        double reach = far - 2 * OFF;
        if (reach <= 0) {
            return safe;
        }
        int most = (int) (reach / CELL);
        // The cells of a circle, once for each row of it.
        int[] wide = new int[most + 1];
        for (int dz = 0; dz <= most; dz++) {
            wide[dz] = (int) (Math.sqrt(reach * reach - dz * dz * CELL * CELL) / CELL);
        }
        int[] sums = new int[(cells + 1) * cells];
        for (int z = 0; z < cells; z++) {
            for (int x = 0; x < cells; x++) {
                int at = z * (cells + 1) + x;
                sums[at + 1] = sums[at] + (safe[z * cells + x] ? 1 : 0);
            }
        }
        boolean[] wider = safe.clone();
        for (int i = 0; i < safe.length; i++) {
            int x = i % cells;
            for (int dz = -most; dz <= most && !wider[i]; dz++) {
                int row = i / cells + dz;
                if (row >= 0 && row < cells) {
                    int w = wide[Math.abs(dz)];
                    int left = row * (cells + 1) + Math.max(0, x - w);
                    int right = row * (cells + 1) + Math.min(cells, x + w + 1);
                    wider[i] = sums[right] > sums[left];
                }
            }
        }
        return wider;
    }

    /**
     * Whether nobody is ever trapped who only knows the rings that show. Each time one more shows,
     * whoever could still get out of all earlier ones has to be able to get out of all of them,
     * even if they notice the new one so many ticks late. So a player who does that each time comes
     * through all of it.
     *
     * @return the first place that has no way out any more, its tick as the height, or null
     */
    public Vec3 trapped(List<Blow> blows, double speed, int notice) {
        for (int shows : blows.stream().map(Blow::shows).distinct().sorted().toList()) {
            List<Blow> known = blows.stream().filter(blow -> blow.shows < shows).toList();
            List<Blow> all = blows.stream().filter(blow -> blow.shows <= shows).toList();
            boolean[] before = safeAt(shows + notice, known, speed);
            boolean[] after = safeAt(shows + notice, all, speed);
            for (int i = 0; i < after.length; i++) {
                if (before[i] && !after[i]) {
                    return new Vec3(middle(i % cells), shows, middle(i / cells));
                }
            }
        }
        return null;
    }
}
