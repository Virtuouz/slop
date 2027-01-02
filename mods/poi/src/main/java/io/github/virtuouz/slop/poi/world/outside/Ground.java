package io.github.virtuouz.slop.poi.world.outside;

import io.github.virtuouz.slop.poi.planner.plan.Box;
import io.github.virtuouz.slop.poi.planner.plan.Door;
import io.github.virtuouz.slop.poi.planner.plan.Opening;
import io.github.virtuouz.slop.poi.planner.plan.Plan;
import io.github.virtuouz.slop.poi.planner.plan.Pos;
import io.github.virtuouz.slop.poi.planner.plan.Room;
import io.github.virtuouz.slop.poi.planner.plan.Volume;
import java.util.Optional;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Half;

/** How a place meets the land: what it stands on, the path to its door and a way down to it. */
final class Ground {
    /** Steps of the path's end, which go down into the land in case it lies lower than measured. */
    static final int TAIL = 5;

    /** How deep a drop has to be for stilts and arches instead of solid footing. */
    private static final int STILTS = 6;

    /** Around the post of the way down, clockwise from the north. */
    private static final int[][] RING = {
        {0, -1}, {1, -1}, {1, 0}, {1, 1}, {0, 1}, {-1, 1}, {-1, 0}, {-1, -1}
    };

    /** Steps from the door to the post of the way down. */
    static final int SHAFT_AT = 4;

    /** From this height on a cellar can spare a block for its ceiling. */
    private static final int CEILING = 4;

    private Ground() {}

    /** How far around a place the land and what grows on it are cut back. */
    private static final int MARGIN = 2;

    /** Further out at the corners, where a spur of a hill is left most easily. */
    private static final int CORNER = 4;

    /**
     * A strip around every volume on the land, so that no sliver of a hillside or tree is left
     * against its walls. Drawn first: everything else goes over it.
     */
    static void clearing(Job job) {
        if (job.setting().up().isPresent()) {
            return;
        }
        for (Volume volume : job.volumes()) {
            Box box = volume.box();
            if (box.from().y() != 0) {
                continue;
            }
            for (int i = -CORNER; i < box.width() + CORNER; i++) {
                for (int j = -CORNER; j < box.length() + CORNER; j++) {
                    int outX = Math.max(-i, i - box.width() + 1);
                    int outZ = Math.max(-j, j - box.length() + 1);
                    if (Math.max(outX, outZ) > MARGIN && Math.min(outX, outZ) <= 0) {
                        continue;
                    }
                    int x = box.from().x() + i;
                    int z = box.from().z() + j;
                    int ground = job.setting().groundAt(x, z);
                    // Far above the floor the place lies under the land, and stays covered.
                    if (!job.pen().reaches(x, z) || ground > 12) {
                        continue;
                    }
                    // Cap a cut bank or flat ground. Leave drops and the corners beyond it alone.
                    int out = Math.max(outX, outZ);
                    if (job.setting().edge().isPresent()
                            && out > 0
                            && out <= MARGIN
                            && ground >= 1
                            && !job.taken(x, 0, z, null)) {
                        job.pen().set(x, 0, z, job.setting().edge().get());
                    }
                    int high = Math.max(Math.min(Job.top(box), 14), ground + 3);
                    for (int y = 1; y <= high; y++) {
                        if (!job.taken(x, y, z, null)) {
                            job.pen().cut(x, y, z);
                        }
                    }
                }
            }
        }
    }

    /**
     * Earth over cellars right below the land that reach out from under the house, where their
     * ceiling would lie bare. Only for styles that ask for it, as older places stay as they are.
     */
    static void sod(Job job) {
        if (!job.look().sod()) {
            return;
        }
        BlockState earth = job.setting().edge().orElse(Blocks.GRASS_BLOCK.defaultBlockState());
        for (Room room : job.plan().rooms()) {
            sod(job, room.box(), earth);
        }
        for (Door door : job.plan().doors()) {
            sod(job, door.box(), earth);
            door.passage().forEach(box -> sod(job, box, earth));
        }
    }

    private static void sod(Job job, Box box, BlockState earth) {
        // Lower ways than the rooms beside them have their own ceiling deeper in the earth.
        if (box.from().y() >= 0 || box.from().y() + box.height() > 0) {
            return;
        }
        for (int x = box.from().x() - 1; x <= box.from().x() + box.width(); x++) {
            for (int z = box.from().z() - 1; z <= box.from().z() + box.length(); z++) {
                if (!job.pen().reaches(x, z) || job.taken(x, 0, z, null)) {
                    continue;
                }
                job.pen().set(x, 0, z, earth);
                if (Job.covers(box, x, z)) {
                    // Nobody lives under bare earth: a ceiling of its own, if it stays high enough.
                    if (box.from().y() + box.height() == 0 && box.height() >= CEILING) {
                        job.pen()
                                .canvas()
                                .fill(x, -1, z, job.paint().state(x, -1, z, Palette.FLOOR));
                    }
                    continue;
                }
                // On a slope the walls would stand out of the hillside too.
                for (int y = Math.max(box.from().y(), job.setting().groundAt(x, z) - 1);
                        y < 0;
                        y++) {
                    job.pen().set(x, y, z, Blocks.DIRT.defaultBlockState());
                }
            }
        }
    }

    /** Solid from the floor down into the land under every volume, on stilts over deep drops. */
    static void foundation(Job job) {
        Palette paint = job.paint();
        Pen pen = job.pen();
        for (Volume volume : job.volumes()) {
            Box box = volume.box();
            if (box.from().y() != 0) {
                continue;
            }
            for (int i = 0; i < box.width(); i++) {
                for (int j = 0; j < box.length(); j++) {
                    int x = box.from().x() + i;
                    int z = box.from().z() + j;
                    if (!pen.reaches(x, z)) {
                        continue;
                    }
                    boolean edgeX = i == 0 || i == box.width() - 1;
                    boolean edgeZ = j == 0 || j == box.length() - 1;
                    boolean post = (edgeX || i % 4 == 0) && (edgeZ || j % 4 == 0);
                    boolean stilted = 1 - job.setting().groundAt(x, z) >= STILTS;
                    for (int y = job.foot(x, z); y < 0; y++) {
                        // Arches: the two courses under the floor stay.
                        if (!stilted || post || y >= -2) {
                            pen.set(x, y, z, paint.state(x, y, z, Palette.FOUNDATION));
                        }
                    }
                }
            }
        }
    }

    /**
     * From the door outwards to where it meets the land, three wide with the air above cut free; in
     * a cutting it has walls, and a roof where water or lava is near.
     */
    static void path(Job job) {
        Way way = job.way();
        Setting setting = job.setting();
        if (way == null || setting.path().isEmpty()) {
            return;
        }
        int before = way.y();
        for (int i = 0; i < setting.path().size(); i++) {
            int feet = setting.path().get(i);
            int away = i + 1;
            boolean lined = setting.lined().contains(i);
            int land = setting.groundAt(way.x(away, 0), way.z(away, 0));
            for (int side = -1; side <= 1; side++) {
                step(job, way, away, side, before, feet);
            }
            if (lined || land > feet + 1) {
                for (int side : new int[] {-2, 2}) {
                    wall(job, way.x(away, side), way.z(away, side), feet, lined ? 3 : 2);
                }
            }
            if (lined) {
                for (int side = -2; side <= 2; side++) {
                    int x = way.x(away, side);
                    int z = way.z(away, side);
                    int y = Math.max(before, feet) + 3;
                    job.pen().set(x, y, z, job.paint().state(x, y, z, Palette.WALL));
                }
            }
            before = feet;
        }
        if (!setting.lined().contains(setting.path().size() - 1)) {
            tail(job, way, setting.path().size(), before);
        }
    }

    private static void wall(Job job, int x, int z, int feet, int high) {
        for (int y = feet - 1; y <= feet + high; y++) {
            job.pen().set(x, y, z, job.paint().state(x, y, z, Palette.FOUNDATION));
        }
    }

    /** One block of the path: its floor, the footing below and the room to walk above. */
    private static void step(Job job, Way way, int away, int side, int before, int feet) {
        int x = way.x(away, side);
        int z = way.z(away, side);
        Palette paint = job.paint();
        Pen pen = job.pen();
        if (!pen.reaches(x, z)) {
            return;
        }
        int solid;
        int free;
        if (feet > before) {
            solid = feet - 1;
            pen.set(x, solid, z, paint.stair(x, solid, z, Palette.PATH_STAIR, way.front(), false));
            free = feet;
        } else if (feet < before) {
            solid = feet;
            pen.set(
                    x,
                    solid,
                    z,
                    paint.stair(x, solid, z, Palette.PATH_STAIR, way.front().getOpposite(), false));
            free = feet + 1;
        } else {
            solid = feet - 1;
            pen.set(x, solid, z, paint.state(x, solid, z, Palette.PATH));
            free = feet;
        }
        int low = Math.min(solid - 4, job.setting().groundAt(x, z) - 3);
        for (int y = Math.max(low, solid - 24); y < solid; y++) {
            pen.set(x, y, z, paint.state(x, y, z, Palette.FOUNDATION));
        }
        for (int y = free; y <= Math.max(before, feet) + 2; y++) {
            pen.air(x, y, z);
        }
    }

    /**
     * The land at the end may be off from what was measured by a few blocks, because of trees,
     * caves or how the game smooths it around structures. So the path goes on as buried steps down,
     * and what stands higher is cut back to a slope of one block for each step.
     */
    private static void tail(Job job, Way way, int length, int end) {
        Palette paint = job.paint();
        Pen pen = job.pen();
        Direction back = way.front().getOpposite();
        for (int k = 1; k <= TAIL; k++) {
            for (int side = -1; side <= 1; side++) {
                int x = way.x(length + k, side);
                int z = way.z(length + k, side);
                if (!pen.reaches(x, z)) {
                    continue;
                }
                int y = end - k;
                pen.set(x, y, z, paint.stair(x, y, z, Palette.PATH_STAIR, back, false));
                for (int below = y - 1; below >= y - 3; below--) {
                    pen.set(x, below, z, paint.state(x, below, z, Palette.FOUNDATION));
                }
                for (int above = end + k; above <= end + k + 5; above++) {
                    pen.air(x, above, z);
                }
            }
        }
    }

    /**
     * A short gallery from the door to a lined shaft with a stair of half steps around a post, and
     * what is left of the house over it.
     */
    static void wayDown(Job job) {
        Way way = job.way();
        if (way == null || job.setting().up().isEmpty()) {
            return;
        }
        int up = job.setting().up().get();
        Palette paint = job.paint();
        Pen pen = job.pen();
        int base = way.y();
        // The gallery.
        for (int side = -1; side <= 1; side++) {
            for (int y = base - 1; y <= base + 2; y++) {
                int x = way.x(1, side);
                int z = way.z(1, side);
                if (side == 0 && y >= base && y < base + 2) {
                    pen.air(x, y, z);
                } else {
                    pen.set(x, y, z, paint.state(x, y, z, Palette.WALL));
                }
            }
        }
        int cx = way.x(SHAFT_AT, 0);
        int cz = way.z(SHAFT_AT, 0);
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                boolean lining = Math.abs(dx) == 2 || Math.abs(dz) == 2;
                for (int y = base - 1; y <= up - 1; y++) {
                    int x = cx + dx;
                    int z = cz + dz;
                    if (y == base - 1) {
                        pen.set(x, y, z, paint.state(x, y, z, Palette.FLOOR));
                    } else if (lining) {
                        pen.set(x, y, z, paint.state(x, y, z, Palette.WALL));
                    } else {
                        pen.air(x, y, z);
                    }
                }
            }
        }
        // The doorway from the gallery.
        for (int y = base; y < base + 2; y++) {
            pen.air(way.x(2, 0), y, way.z(2, 0));
        }
        if (job.setting().around().covered(head(way, up))) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    for (int y = up; y <= up + 2; y++) {
                        pen.air(cx + dx, y, cz + dz);
                    }
                }
            }
        } else {
            head(job, cx, cz, up);
        }
        for (int y = base; y <= up; y++) {
            pen.set(cx, y, cz, paint.state(cx, y, cz, Palette.SUPPORT));
        }
        int start = start(way);
        int steps = 2 * (up - base);
        for (int n = 1; n <= steps; n++) {
            int x = cx + RING[(start + n) % 8][0];
            int z = cz + RING[(start + n) % 8][1];
            int y = base + (n - 1) / 2;
            pen.set(x, y, z, paint.slab(x, y, z, Palette.ROOF_SLAB, n % 2 == 0));
        }
        Way exit = exit(way, up);
        for (int y = up; y <= up + 2; y++) {
            pen.air(exit.x(), y, exit.z());
        }
        for (int away = 1; away <= 2; away++) {
            for (int side = -1; side <= 1; side++) {
                step(job, exit, away, side, up, up);
            }
        }
        tail(job, exit, 2, up);
    }

    /**
     * The first block over the ladder of the way out as far as the plan has it, if there is one.
     */
    static Optional<Pos> hatch(Plan plan) {
        return plan.openings().stream()
                .filter(opening -> opening.kind().equals(Opening.WAY_OUT))
                .findFirst()
                .map(Opening::box)
                .map(box -> new Pos(box.from().x(), box.from().y() + box.height(), box.from().z()));
    }

    /**
     * The ladder of the way out, on from where the plan ends, and an iron hatch in the land over
     * it. Its lever is below, where only those who come up can reach it.
     */
    static void wayOut(Job job) {
        Pos from = hatch(job.plan()).orElse(null);
        if (from == null || job.setting().out().isEmpty()) {
            return;
        }
        Direction facing =
                job.plan().openings().stream()
                        .filter(opening -> opening.kind().equals(Opening.WAY_OUT))
                        .map(opening -> Palette.direction(opening.facing()))
                        .findFirst()
                        .orElseThrow();
        Palette paint = job.paint();
        Pen pen = job.pen();
        int x = from.x();
        int z = from.z();
        int up = job.setting().out().get();
        for (int y = from.y(); y < up; y++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    // The land stays as it is around the hatch.
                    if ((dx != 0 || dz != 0) && y < up - 1) {
                        pen.set(
                                x + dx,
                                y,
                                z + dz,
                                paint.state(x + dx, y, z + dz, Palette.FOUNDATION));
                    }
                }
            }
            pen.set(
                    x,
                    y,
                    z,
                    Blocks.LADDER
                            .defaultBlockState()
                            .setValue(BlockStateProperties.HORIZONTAL_FACING, facing));
        }
        pen.set(
                x,
                up - 1,
                z,
                Blocks.IRON_TRAPDOOR
                        .defaultBlockState()
                        .setValue(BlockStateProperties.HORIZONTAL_FACING, facing)
                        .setValue(BlockStateProperties.HALF, Half.TOP));
        // The lever hangs under a stone beside the hatch, in a niche one reaches from the ladder.
        int lx = x + facing.getStepX();
        int lz = z + facing.getStepZ();
        if (up - 3 > from.y()) {
            pen.set(lx, up - 1, lz, paint.state(lx, up - 1, lz, Palette.FOUNDATION));
            pen.set(
                    lx,
                    up - 2,
                    lz,
                    Blocks.LEVER
                            .defaultBlockState()
                            .setValue(BlockStateProperties.ATTACH_FACE, AttachFace.CEILING)
                            .setValue(BlockStateProperties.HORIZONTAL_FACING, facing));
        }
        // Two stones, for who looks for it from above.
        Direction side = facing.getClockWise();
        for (int i = 0; i < 2; i++) {
            int sx = x - facing.getStepX() * (1 + i) + side.getStepX() * (1 - i);
            int sz = z - facing.getStepZ() * (1 + i) + side.getStepZ() * (1 - i);
            pen.set(sx, up, sz, Blocks.MOSSY_COBBLESTONE.defaultBlockState());
        }
        for (int y = up; y <= up + 2; y++) {
            pen.cut(x, y, z);
        }
    }

    /** Which of the steps around the post is the first, before the gallery from the door. */
    private static int start(Way way) {
        int start = 0;
        for (int i = 0; i < 8; i += 2) {
            if (RING[i][0] == -way.front().getStepX() && RING[i][1] == -way.front().getStepZ()) {
                start = i;
            }
        }
        return start;
    }

    /** Out at the top of the stair, on the side where it ends. */
    static Way exit(Way way, int up) {
        int cx = way.x(SHAFT_AT, 0);
        int cz = way.z(SHAFT_AT, 0);
        int[] last = RING[(start(way) + 2 * (up - way.y())) % 8];
        Direction out =
                last[0] > 0
                        ? Direction.EAST
                        : last[0] < 0
                                ? Direction.WEST
                                : last[1] > 0 ? Direction.SOUTH : Direction.NORTH;
        return new Way(cx + 2 * out.getStepX(), up, cz + 2 * out.getStepZ(), out, 1, 2);
    }

    /** The five by five blocks over the stair. */
    static Box head(Way way, int up) {
        return new Box(new Pos(way.x(SHAFT_AT, 0) - 2, up, way.z(SHAFT_AT, 0) - 2), 5, 1, 5);
    }

    /** Broken walls and corner posts with lanterns over the shaft. */
    private static void head(Job job, int cx, int cz, int up) {
        Palette paint = job.paint();
        Pen pen = job.pen();
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                int x = cx + dx;
                int z = cz + dz;
                boolean lining = Math.abs(dx) == 2 || Math.abs(dz) == 2;
                boolean corner = Math.abs(dx) == 2 && Math.abs(dz) == 2;
                // Two posts stand tall, to be seen from a distance.
                int post = dx == dz ? 5 : 3;
                int high = !lining ? -1 : corner ? post : (int) (paint.share(x, up, z, 61) * 2.6);
                for (int y = up; y <= up + 6; y++) {
                    if (y - up < high) {
                        Palette.Role role = corner ? Palette.SUPPORT : Palette.WALL;
                        pen.set(x, y, z, paint.state(x, y, z, role));
                    } else {
                        pen.air(x, y, z);
                    }
                }
                if (corner && paint.glows(x, up + post, z)) {
                    pen.set(x, up + post, z, paint.lantern(x, up + post, z, false));
                }
            }
        }
    }
}
