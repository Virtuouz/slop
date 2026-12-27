package io.github.virtuouz.slop.poi.world.outside;

import io.github.virtuouz.slop.poi.planner.plan.Box;
import io.github.virtuouz.slop.poi.planner.plan.Grounds;
import io.github.virtuouz.slop.poi.site.Relief;
import io.github.virtuouz.slop.poi.world.Canvas;
import java.util.List;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Makes room for a place of parts in the land: cuts away what is in its way under a vault with
 * uneven edges, or down from the sky, fills up what lies too low, and closes the rock around it
 * against water and lava. Drawn before all else.
 *
 * <p>What a column gets follows from the plan and the coarse {@link Relief} alone, so that chunks
 * can come in any order.
 */
final class Shaping {
    /** How deep below its surface open space is filled. Deeper drops keep their depth. */
    private static final int FILLED = 24;

    /** How far beyond the shaped land the rock is closed against fluids. */
    private static final int SEALED = 4;

    /** The furthest that land is shaped, whatever the rim. Chunks further out aren't asked. */
    private static final int WIDEST = 27;

    /** Fluids above the place would run down on it from this far out. */
    private static final int DRIPS = 8;

    /** Blocks above the ground that are cleared of trees. */
    private static final int TREES = 28;

    private final Grounds grounds;
    private final Relief relief;
    private final Canvas canvas;
    private final long seed;
    private final Grounds.Open yard;
    private final Box area;

    private Shaping(Grounds grounds, Relief relief, Canvas canvas, long seed) {
        this.grounds = grounds;
        this.relief = relief;
        this.canvas = canvas;
        this.seed = seed;
        yard = grounds.open().get(0);
        area = grounds.area();
    }

    static void draw(Grounds grounds, Relief relief, Canvas canvas, long seed) {
        new Shaping(grounds, relief, canvas, seed).draw();
    }

    /** How far out from the place anything is drawn. */
    static int reach(Relief relief) {
        double wide = relief.rim() * 1.35;
        return (int) Math.ceil(relief.closed() ? wide : Math.min(WIDEST, wide * 1.35)) + SEALED + 1;
    }

    private void draw() {
        int out = reach(relief);
        for (int x = Math.max(-out, canvas.minX());
                x <= Math.min(area.width() - 1 + out, canvas.maxX());
                x++) {
            for (int z = Math.max(-out, canvas.minZ());
                    z <= Math.min(area.length() - 1 + out, canvas.maxZ());
                    z++) {
                column(x, z);
            }
        }
    }

    private void column(int x, int z) {
        int inX = Math.max(0, Math.min(area.width() - 1, x));
        int inZ = Math.max(0, Math.min(area.length() - 1, z));
        double d = Math.hypot(x - inX, z - inZ);
        double wide = relief.rim() * (0.75 + 0.6 * noise(x, z, 11, 1));
        int base = floor(inX, inZ);
        double land = relief.groundAt(x, z) - 1;
        if (!relief.closed()) {
            // A high hillside is cut back further, so that no quarry wall is left.
            double high = Math.max(0, Math.min(1, (land - base) / 30));
            wide = Math.min(WIDEST, wide * (1 + 0.35 * high));
        }
        if (d > wide) {
            if (d <= wide + SEALED) {
                int over = base + vault(inX, inZ, base) + SEALED;
                // Under the sky only what is cut into can leak. A lake beside it stays open.
                seal(x, z, base - SEALED, relief.closed() ? over : Math.min(over, (int) land));
            }
            return;
        }
        int floor = d == 0 ? base : outside(x, z, d, wide, base, land);
        fill(x, z, inX, inZ, d / wide, floor, land);
        boolean cut = land > floor + 0.5;
        if (d == 0 || cut) {
            canvas.set(x, floor, z, relief.soil());
        }
        if (relief.closed()) {
            double share = Math.sqrt(1 - d * d / (wide * wide));
            int top =
                    Math.min(relief.top(), floor + (int) Math.round(vault(inX, inZ, base) * share));
            for (int y = floor + 1; y <= top; y++) {
                canvas.carve(x, y, z);
            }
            int over = d <= DRIPS ? relief.top() + TREES : top + SEALED;
            seal(x, z, Math.max(floor, top) + 1, over);
            return;
        }
        if (d <= 3 || cut) {
            int top = (int) Math.max(land, floor) + TREES;
            for (int y = floor + 1; y <= Math.min(top, relief.top()); y++) {
                canvas.carve(x, y, z);
            }
        }
    }

    /** The y of the place's own ground block. */
    private int floor(int x, int z) {
        Box box = yard.box();
        int inX = Math.max(box.from().x(), Math.min(Joint.endX(box) - 1, x));
        int inZ = Math.max(box.from().z(), Math.min(Joint.endZ(box) - 1, z));
        return yard.feetAt(inX, inZ) - 1;
    }

    /** Between the place's height and that of the land, as a slope that isn't even. */
    private int outside(int x, int z, double d, double wide, int base, double land) {
        double rough = (noise(x, z, 5, 2) - 0.5) * Math.min(5, d);
        double slope = d <= 2 ? 0.3 * d : 0.7 * d + rough;
        if (land < base - slope - 2 * FILLED) {
            // It ends as a ledge.
            return (int) Math.round(base - 0.3 * d - Math.abs(rough));
        }
        // Near its end the slope turns steeper, up to a wall or down over an edge.
        double steep = Math.max(0, d - 0.6 * wide) * (0.8 + 2.4 * noise(x, z, 7, 8));
        double low = base - slope - steep;
        double high = base + slope + steep;
        return (int) Math.round(Math.max(low, Math.min(high, land)));
    }

    /** From the ground down to what lies there, or a rough underside over a deep drop. */
    private void fill(int x, int z, int inX, int inZ, double out, int floor, double land) {
        int bottom;
        if (land >= floor - FILLED) {
            bottom = (int) Math.floor(Math.min(land, floor)) - 3;
        } else {
            int in =
                    Math.min(
                            Math.min(inX, area.width() - 1 - inX),
                            Math.min(inZ, area.length() - 1 - inZ));
            double thick =
                    (7 + Math.min(in, 30) * 0.5) * (1 - 1.25 * out * out)
                            + noise(x, z, 6, 3) * 5
                            - 2 * out;
            if (thick < 1) {
                return;
            }
            boolean pillar = out == 0 && land > Relief.NOTHING / 2.0 && noise(x, z, 13, 4) > 0.7;
            bottom = pillar ? (int) land - 3 : floor - (int) Math.round(thick);
        }
        for (Grounds.Part part : grounds.parts()) {
            Box box = part.box();
            if (box.from().y() < 0 && away(box, x, z) <= 3 + 2 * noise(x, z, 4, 5)) {
                bottom = Math.min(bottom, box.from().y() - 3);
            }
        }
        BlockState under = relief.rock();
        if (relief.soil().is(Blocks.GRASS_BLOCK)) {
            under = Blocks.DIRT.defaultBlockState();
        } else if (relief.soil().is(Blocks.SOUL_SOIL)) {
            under = relief.soil();
        }
        for (int y = floor; y >= bottom; y--) {
            BlockState state = relief.rock();
            if (y == floor) {
                state = relief.soil();
            } else if (y > floor - 4) {
                state = under;
            }
            canvas.fill(x, y, z, state);
        }
    }

    private void seal(int x, int z, int from, int to) {
        for (int y = from; y <= to; y++) {
            canvas.seal(x, y, z, relief.rock());
        }
    }

    /** Free height over the ground: room over every roof, lower further away from them. */
    private int vault(int x, int z, int base) {
        double high = 6;
        for (Box wall : grounds.walls()) {
            high = Math.max(high, Joint.endY(wall) - base - 0.8 * away(wall, x, z));
        }
        for (Grounds.Part part : grounds.parts()) {
            high = Math.max(high, Joint.endY(part.box()) - base - 0.8 * away(part.box(), x, z));
        }
        return (int) Math.round(high + relief.headroom() * (0.7 + 0.6 * noise(x, z, 9, 6)));
    }

    private static double away(Box box, int x, int z) {
        int dx = Math.max(0, Math.max(box.from().x() - x, x - Joint.endX(box) + 1));
        int dz = Math.max(0, Math.max(box.from().z() - z, z - Joint.endZ(box) + 1));
        return Math.hypot(dx, dz);
    }

    /** From 0 to 1, changing smoothly over about this many blocks. */
    private double noise(int x, int z, int size, int use) {
        int i = Math.floorDiv(x, size);
        int j = Math.floorDiv(z, size);
        double u = smooth(Math.floorMod(x, size) / (double) size);
        double v = smooth(Math.floorMod(z, size) / (double) size);
        double a = random(i, j, use) * (1 - u) + random(i + 1, j, use) * u;
        double b = random(i, j + 1, use) * (1 - u) + random(i + 1, j + 1, use) * u;
        return a * (1 - v) + b * v;
    }

    private static double smooth(double t) {
        return t * t * (3 - 2 * t);
    }

    private double random(int i, int j, int use) {
        long value = seed * 0x9E3779B97F4A7C15L + use;
        for (int part : List.of(i, j)) {
            value = (value ^ part) * 0xBF58476D1CE4E5B9L;
            value ^= value >>> 31;
        }
        return (value >>> 11) * 0x1.0p-53;
    }

    /** The first block beyond a box. */
    static final class Joint {
        private Joint() {}

        static int endX(Box box) {
            return box.from().x() + box.width();
        }

        static int endY(Box box) {
            return box.from().y() + box.height();
        }

        static int endZ(Box box) {
            return box.from().z() + box.length();
        }
    }
}
