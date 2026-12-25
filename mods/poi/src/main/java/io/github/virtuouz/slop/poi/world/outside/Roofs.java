package io.github.virtuouz.slop.poi.world.outside;

import io.github.virtuouz.slop.poi.planner.data.Exterior;
import io.github.virtuouz.slop.poi.planner.data.Style;
import io.github.virtuouz.slop.poi.planner.data.Weighted;
import io.github.virtuouz.slop.poi.planner.plan.Box;
import io.github.virtuouz.slop.poi.planner.plan.Volume;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Direction;

/**
 * One roof for each volume. Where two meet, the taller volume's walls win: a lower roof is not
 * drawn over its ground plan, so it stops against the wall. Everywhere else each roof is drawn
 * whole, and where two cross the higher surface is the one that is seen, which makes the valleys.
 */
final class Roofs {
    static final String STEEP = "slop_poi:steep";
    static final String CONE = "slop_poi:cone";
    static final String PARAPET = "slop_poi:parapet";
    static final String RUINED = "slop_poi:ruined";

    /** The most a roof rises, so that wide halls don't become mountains. */
    private static final int MOST = 12;

    /**
     * @param ridgeAlongX whether a gable's ridge runs along x
     * @param lean the side a spire leans to, or null
     */
    private record Roof(
            Volume volume,
            String shape,
            int eave,
            int pitch,
            int over,
            boolean ridgeAlongX,
            Direction lean) {
        int x0() {
            return volume.box().from().x() - over;
        }

        int x1() {
            return volume.box().from().x() + volume.box().width() - 1 + over;
        }

        int z0() {
            return volume.box().from().z() - over;
        }

        int z1() {
            return volume.box().from().z() + volume.box().length() - 1 + over;
        }

        /** Blocks the roof is above its eaves at this column, -1 off it. */
        int rise(int x, int z) {
            if (x < x0() || x > x1() || z < z0() || z > z1()) {
                return -1;
            }
            if (shape.equals(PARAPET)) {
                return 0;
            }
            return Math.min(steps(x, z) * pitch, MOST);
        }

        /** How many columns in from the eaves. */
        int steps(int x, int z) {
            int inX = Math.min(x - x0(), x1() - x);
            int inZ = Math.min(z - z0(), z1() - z);
            if (shape.equals(CONE)) {
                // The corners are cut, which makes it look round.
                return Math.min(Math.min(inX, inZ), (inX + inZ) * 2 / 3);
            }
            return ridgeAlongX ? inZ : inX;
        }
    }

    private final Job job;
    private final List<Roof> roofs = new ArrayList<>();

    Roofs(Job job, Style style, String leaning) {
        this.job = job;
        Exterior.Roof look = job.look().roof();
        Box main = job.volumes().isEmpty() ? null : job.volumes().get(0).box();
        for (int i = 0; i < job.volumes().size(); i++) {
            Volume volume = job.volumes().get(i);
            Box box = volume.box();
            List<Weighted> shapes =
                    volume.kind().equals("tower") && !look.tower().isEmpty()
                            ? look.tower()
                            : style.roofShapes();
            String shape = pick(shapes, job.paint().share(i, 0, 0, 21));
            // A cone needs a near square.
            if (shape.equals(CONE) && Math.abs(box.width() - box.length()) > 4) {
                shape = STEEP;
            }
            boolean alongX = box.width() >= box.length();
            if (i > 0 && volume.kind().equals("side_building")) {
                // The gable runs towards the wall it leans on.
                alongX =
                        box.from().x() + box.width() <= main.from().x() + 1
                                || box.from().x() >= main.from().x() + main.width() - 1;
            }
            Direction lean = null;
            if (leaning != null && i == highest() && !shape.equals(PARAPET)) {
                shape = CONE;
                lean = Direction.from2DDataValue((int) (job.paint().share(0, 0, 0, 22) * 4));
            }
            int over = shape.equals(PARAPET) ? 0 : look.overhang();
            int pitch = lean != null ? Math.max(2, look.pitch()) : look.pitch();
            roofs.add(new Roof(volume, shape, Job.top(box), pitch, over, alongX, lean));
        }
    }

    private int highest() {
        int found = 0;
        for (int i = 1; i < job.volumes().size(); i++) {
            if (Job.top(job.volumes().get(i).box()) > Job.top(job.volumes().get(found).box())) {
                found = i;
            }
        }
        return found;
    }

    private static String pick(List<Weighted> shapes, double share) {
        int total = shapes.stream().mapToInt(Weighted::weight).sum();
        double left = share * total;
        for (Weighted shape : shapes) {
            left -= shape.weight();
            if (left < 0) {
                return shape.id();
            }
        }
        return STEEP;
    }

    String shape(Volume volume) {
        return roofs.stream()
                .filter(roof -> roof.volume() == volume)
                .map(Roof::shape)
                .findFirst()
                .orElse(STEEP);
    }

    /** Whether a taller volume stands on this column, so that the roof leaves it alone. */
    private boolean hidden(Roof roof, int x, int z) {
        for (Volume other : job.volumes()) {
            if (other != roof.volume()
                    && Job.top(other.box()) > roof.eave()
                    && Job.covers(other.box(), x, z)) {
                return true;
            }
        }
        return false;
    }

    private int height(Roof roof, int x, int z) {
        int rise = roof.rise(x, z);
        return rise < 0 || hidden(roof, x, z) ? Integer.MIN_VALUE : roof.eave() + rise;
    }

    /** The highest roof block over the column of a volume not higher than {@code eave}. */
    int top(int x, int z, int eave) {
        int top = Integer.MIN_VALUE;
        for (Roof roof : roofs) {
            if (roof.eave() <= eave) {
                top = Math.max(top, height(roof, x, z));
            }
        }
        return top;
    }

    /** The highest roof block over the column of any volume but this one. */
    int topOfOthers(int x, int z, Box box) {
        int top = Integer.MIN_VALUE;
        for (Roof roof : roofs) {
            if (roof.volume().box() != box) {
                top = Math.max(top, height(roof, x, z));
            }
        }
        return top;
    }

    void draw() {
        roofs.forEach(this::gables);
        for (Roof roof : roofs) {
            if (roof.lean() != null) {
                leaning(roof);
            } else if (roof.shape().equals(PARAPET)) {
                parapet(roof);
            } else {
                surface(roof);
            }
        }
        flashing();
    }

    /** Closes the space under a roof above the walls. */
    private void gables(Roof roof) {
        if (roof.shape().equals(PARAPET) || roof.lean() != null) {
            return;
        }
        Box box = roof.volume().box();
        Palette paint = job.paint();
        for (Direction side : Direction.Plane.HORIZONTAL) {
            Job.Face face = new Job.Face(box, side);
            int middle = (face.length() - 1) / 2;
            for (int along = 0; along < face.length(); along++) {
                int x = face.x(along, 0);
                int z = face.z(along, 0);
                if (!job.pen().reaches(x, z) || hidden(roof, x, z)) {
                    continue;
                }
                int under = roof.eave() + roof.rise(x, z) - 1;
                if (roof.shape().equals(RUINED)) {
                    under -= (int) (paint.share(x, 0, z, 31) * 3);
                }
                for (int y = roof.eave() + 1; y <= under; y++) {
                    Palette.Role role = y == under ? Palette.TRIM : Palette.WALL;
                    job.pen().set(x, y, z, paint.state(x, y, z, role));
                }
                // A round look-out in a high gable.
                if (along == middle
                        && under - roof.eave() >= 4
                        && !job.taken(face.x(along, 1), roof.eave() + 2, face.z(along, 1), box)
                        && topOfOthers(face.x(along, 1), face.z(along, 1), box) < roof.eave() + 2
                        && !Walls.supported(job, face.x(along, 1), face.z(along, 1))) {
                    for (int y = roof.eave() + 2; y <= roof.eave() + 3; y++) {
                        job.pen().set(x, y, z, paint.state(x, y, z, Palette.WINDOW));
                    }
                }
            }
        }
    }

    private void surface(Roof roof) {
        Palette paint = job.paint();
        Pen pen = job.pen();
        boolean ruined = roof.shape().equals(RUINED);
        int most = 0;
        for (int x = roof.x0(); x <= roof.x1(); x++) {
            for (int z = roof.z0(); z <= roof.z1(); z++) {
                most = Math.max(most, roof.rise(x, z));
            }
        }
        for (int x = Math.max(roof.x0(), pen.canvas().minX());
                x <= Math.min(roof.x1(), pen.canvas().maxX());
                x++) {
            for (int z = Math.max(roof.z0(), pen.canvas().minZ());
                    z <= Math.min(roof.z1(), pen.canvas().maxZ());
                    z++) {
                if (hidden(roof, x, z)) {
                    continue;
                }
                int rise = roof.rise(x, z);
                int y = roof.eave() + rise;
                int along = roof.ridgeAlongX() ? x : z;
                // A ruin has fallen in from the ridge down, so that nothing hangs in the air.
                if (ruined && rise > most * (0.1 + 0.9 * paint.share(along >> 1, 0, 0, 32))) {
                    if (Math.floorMod(along, 3) == 0) {
                        Direction.Axis axis =
                                roof.ridgeAlongX() ? Direction.Axis.Z : Direction.Axis.X;
                        for (int down = y; down > y - roof.pitch(); down--) {
                            pen.set(x, down, z, paint.beam(x, down, z, Palette.SUPPORT, axis));
                        }
                    }
                    continue;
                }
                close(roof, x, y, z);
                Direction up = uphill(roof, x, z);
                if (up == null) {
                    pen.set(x, y, z, paint.state(x, y, z, Palette.ROOF));
                    finial(roof, x, y, z, rise, most);
                } else {
                    pen.set(x, y, z, paint.stair(x, y, z, Palette.ROOF_STAIR, up, false));
                }
                for (int below = y - 1; below > y - roof.pitch() && below > roof.eave(); below--) {
                    pen.set(x, below, z, paint.state(x, below, z, Palette.ROOF));
                }
            }
        }
    }

    /**
     * Where this roof stands higher than the taller volume it runs into, the space under it is
     * closed with a gable against that volume's roof.
     */
    private void close(Roof roof, int x, int y, int z) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            int nx = x + side.getStepX();
            int nz = z + side.getStepZ();
            if (roof.rise(nx, nz) >= 0 && hidden(roof, nx, nz)) {
                int from = Math.max(roof.eave(), top(x, z, roof.eave() - 1));
                for (int below = from + 1; below < y; below++) {
                    if (!job.taken(x, below, z, roof.volume().box())) {
                        job.pen().set(x, below, z, job.paint().state(x, below, z, Palette.WALL));
                    }
                }
                return;
            }
        }
    }

    /** The way up the slope from here, or null on a ridge or a flat top. */
    private static Direction uphill(Roof roof, int x, int z) {
        int here = roof.rise(x, z);
        Direction best = null;
        int bestSteps = roof.steps(x, z);
        for (Direction side : Direction.Plane.HORIZONTAL) {
            int nx = x + side.getStepX();
            int nz = z + side.getStepZ();
            if (roof.rise(nx, nz) > here && roof.steps(nx, nz) > bestSteps - 1) {
                best = side;
                bestSteps = roof.steps(nx, nz);
            }
        }
        return best;
    }

    /** Spikes on the tip of a spire and the ends of a ridge. */
    private void finial(Roof roof, int x, int y, int z, int rise, int most) {
        if (rise < most || roof.shape().equals(RUINED)) {
            return;
        }
        boolean end =
                roof.shape().equals(CONE)
                        || (roof.ridgeAlongX()
                                ? x == roof.x0() || x == roof.x1()
                                : z == roof.z0() || z == roof.z1());
        if (end) {
            job.pen().set(x, y + 1, z, job.paint().state(x, y + 1, z, Palette.RAIL));
            job.pen().set(x, y + 2, z, job.paint().state(x, y + 2, z, Palette.RAIL));
        }
    }

    /** Flat, with a wall around it that has gaps, and turrets at the corners. */
    private void parapet(Roof roof) {
        Box box = roof.volume().box();
        Palette paint = job.paint();
        Pen pen = job.pen();
        for (Direction side : Direction.Plane.HORIZONTAL) {
            Job.Face face = new Job.Face(box, side);
            for (int along = 0; along < face.length(); along++) {
                int x = face.x(along, 0);
                int z = face.z(along, 0);
                if (!pen.reaches(x, z) && !pen.reaches(face.x(along, 1), face.z(along, 1))) {
                    continue;
                }
                if (hidden(roof, x, z)) {
                    continue;
                }
                boolean corner = along == 0 || along == face.length() - 1;
                pen.set(x, roof.eave() + 1, z, paint.state(x, roof.eave() + 1, z, Palette.TRIM));
                int merlon =
                        corner
                                ? 3
                                : along % 2 == 0 && paint.share(x, 0, z, 33) >= paint.damage()
                                        ? 2
                                        : 1;
                for (int i = 2; i <= merlon; i++) {
                    pen.set(
                            x,
                            roof.eave() + i,
                            z,
                            paint.state(x, roof.eave() + i, z, Palette.WALL));
                }
                if (corner) {
                    pen.set(
                            x,
                            roof.eave() + 4,
                            z,
                            paint.slab(x, roof.eave() + 4, z, Palette.ROOF_SLAB, false));
                }
                int outX = face.x(along, 1);
                int outZ = face.z(along, 1);
                if (job.free(outX, roof.eave(), outZ)) {
                    pen.set(
                            outX,
                            roof.eave(),
                            outZ,
                            paint.stair(outX, roof.eave(), outZ, Palette.STAIR, face.in(), true));
                }
            }
        }
    }

    /** A spire whose upper layers have slid to one side, as if it had started to fall. */
    private void leaning(Roof roof) {
        Palette paint = job.paint();
        Pen pen = job.pen();
        int reach = MOST / 3 + 1;
        for (int x = Math.max(roof.x0() - reach, pen.canvas().minX());
                x <= Math.min(roof.x1() + reach, pen.canvas().maxX());
                x++) {
            for (int z = Math.max(roof.z0() - reach, pen.canvas().minZ());
                    z <= Math.min(roof.z1() + reach, pen.canvas().maxZ());
                    z++) {
                for (int k = 0; k <= MOST; k++) {
                    if (!leans(roof, x, k, z)) {
                        continue;
                    }
                    int y = roof.eave() + k;
                    boolean open =
                            !leans(roof, x, k + 1, z)
                                    || !leans(roof, x + 1, k, z)
                                    || !leans(roof, x - 1, k, z)
                                    || !leans(roof, x, k, z + 1)
                                    || !leans(roof, x, k, z - 1);
                    if (open) {
                        pen.set(x, y, z, paint.state(x, y, z, Palette.ROOF));
                        if (k == MOST) {
                            pen.set(x, y + 1, z, paint.state(x, y + 1, z, Palette.RAIL));
                        }
                    }
                }
            }
        }
    }

    private static boolean leans(Roof roof, int x, int k, int z) {
        int slid = k / 3;
        return roof.rise(x - roof.lean().getStepX() * slid, z - roof.lean().getStepZ() * slid) >= k;
    }

    /** A course of trim on a taller wall, right above where a lower roof meets it. */
    private void flashing() {
        for (Volume volume : job.volumes()) {
            Box box = volume.box();
            for (Direction side : Direction.Plane.HORIZONTAL) {
                Job.Face face = new Job.Face(box, side);
                for (int along = 0; along < face.length(); along++) {
                    int x = face.x(along, 0);
                    int z = face.z(along, 0);
                    if (!job.pen().reaches(x, z)) {
                        continue;
                    }
                    int y = top(face.x(along, 1), face.z(along, 1), Job.top(box) - 1) + 1;
                    if (y > box.from().y() + 1 && y < Job.top(box)) {
                        job.pen().set(x, y, z, job.paint().state(x, y, z, Palette.TRIM));
                    }
                }
            }
        }
    }
}
