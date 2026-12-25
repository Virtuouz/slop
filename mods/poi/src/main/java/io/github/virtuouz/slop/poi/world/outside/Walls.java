package io.github.virtuouz.slop.poi.world.outside;

import io.github.virtuouz.slop.poi.planner.data.Exterior;
import io.github.virtuouz.slop.poi.planner.plan.Box;
import io.github.virtuouz.slop.poi.planner.plan.Pos;
import io.github.virtuouz.slop.poi.planner.plan.Room;
import io.github.virtuouz.slop.poi.planner.plan.Volume;
import java.util.ArrayList;
import java.util.List;
import java.util.SortedSet;
import java.util.TreeSet;
import net.minecraft.core.Direction;

/** The volumes' walls: a foot, a middle and a top, with what stands out from them. */
final class Walls {
    private Walls() {}

    /** Where along a face of this length the supports stand, the corners included. */
    static List<Integer> supports(int length, int spacing) {
        int parts = Math.max(1, Math.round((length - 1) / (float) spacing));
        List<Integer> found = new ArrayList<>();
        for (int i = 0; i <= parts; i++) {
            found.add(Math.round(i * (length - 1) / (float) parts));
        }
        return found;
    }

    /** Whether a support of any volume may stand on this column. */
    static boolean supported(Job job, int x, int z) {
        Exterior.Walls look = job.look().walls();
        if (look.support().equals("slop_poi:none") || look.support().equals("slop_poi:timber")) {
            return false;
        }
        for (Volume volume : job.volumes()) {
            for (Direction side : Direction.Plane.HORIZONTAL) {
                Job.Face face = new Job.Face(volume.box(), side);
                for (int along : supports(face.length(), look.spacing())) {
                    for (int out = 1; out <= 2; out++) {
                        if (face.x(along, out) == x && face.z(along, out) == z) {
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }

    /**
     * Breaks up the shaft of a tall narrow part: a course of stone at every storey, and around the
     * highest one a gallery with a rail and lamps.
     */
    static void storeys(Job job, Roofs roofs) {
        for (Volume volume : job.volumes()) {
            Box box = volume.box();
            if (box.height() < 14 || Math.min(box.width(), box.length()) > 13) {
                continue;
            }
            SortedSet<Integer> levels = new TreeSet<>();
            for (Room room : job.plan().rooms()) {
                Pos from = room.box().from();
                if (Job.covers(box, from.x(), from.z())
                        && from.y() - 1 >= box.from().y() + 4
                        && from.y() - 1 <= Job.top(box) - 3) {
                    levels.add(from.y() - 1);
                }
            }
            for (int level : levels) {
                ring(job, roofs, box, level, level == levels.last());
            }
        }
    }

    private static void ring(Job job, Roofs roofs, Box box, int y, boolean gallery) {
        Palette paint = job.paint();
        Pen pen = job.pen();
        for (Direction side : Direction.Plane.HORIZONTAL) {
            Job.Face face = new Job.Face(box, side);
            for (int along = -1; along <= face.length(); along++) {
                int x = face.x(along, 1);
                int z = face.z(along, 1);
                if (!job.free(x, y, z)
                        || !job.free(x, y + 1, z)
                        || roofs.topOfOthers(x, z, box) >= y - 1) {
                    continue;
                }
                if (!gallery) {
                    // A skirt of roof, which stands out from the wall in every style.
                    pen.set(x, y, z, paint.stair(x, y, z, Palette.ROOF_STAIR, face.in(), false));
                    continue;
                }
                pen.set(x, y, z, paint.state(x, y, z, Palette.FLOOR));
                pen.set(x, y + 1, z, paint.state(x, y + 1, z, Palette.RAIL));
                boolean corner = along == -1 || along == face.length();
                if (corner && paint.glows(x, y + 2, z)) {
                    pen.set(x, y + 2, z, paint.lantern(x, y + 2, z, false));
                }
                if (Math.floorMod(along, 3) == 0) {
                    pen.set(x, y - 1, z, paint.stair(x, y - 1, z, Palette.STAIR, face.in(), true));
                }
            }
        }
    }

    /** The wall itself, drawn again in courses over the plain one. */
    static void draw(Job job) {
        Exterior.Walls look = job.look().walls();
        Palette paint = job.paint();
        Pen pen = job.pen();
        boolean timber = look.support().equals("slop_poi:timber");
        for (Volume volume : job.volumes()) {
            Box box = volume.box();
            int low = box.from().y();
            int top = Job.top(box);
            for (Direction side : Direction.Plane.HORIZONTAL) {
                Job.Face face = new Job.Face(box, side);
                List<Integer> posts = supports(face.length(), look.spacing());
                for (int along = 0; along < face.length(); along++) {
                    int x = face.x(along, 0);
                    int z = face.z(along, 0);
                    if (!pen.reaches(x, z)) {
                        continue;
                    }
                    boolean corner = along == 0 || along == face.length() - 1;
                    boolean post = timber && posts.contains(along);
                    for (int y = low + 1; y <= top; y++) {
                        if (within(job, x, y, z, box)) {
                            continue;
                        }
                        if (post) {
                            pen.set(
                                    x,
                                    y,
                                    z,
                                    paint.beam(x, y, z, Palette.SUPPORT, Direction.Axis.Y));
                        } else if (timber && (y == top || floor(job, box, y))) {
                            Direction.Axis axis =
                                    face.alongX() ? Direction.Axis.X : Direction.Axis.Z;
                            pen.set(x, y, z, paint.beam(x, y, z, Palette.SUPPORT, axis));
                        } else {
                            Palette.Role role =
                                    corner || y == top
                                            ? Palette.TRIM
                                            : y - low <= look.base() ? Palette.BASE : Palette.WALL;
                            pen.set(x, y, z, paint.state(x, y, z, role));
                        }
                        if (y > low + 2 && y < top && !corner && breach(paint, x, y, z)) {
                            pen.broken(x, y, z);
                        }
                    }
                    // The plain builder's rail; the roof puts what belongs there.
                    if (!job.taken(x, top + 1, z, box)) {
                        pen.air(x, top + 1, z);
                    }
                }
            }
        }
    }

    /** Holes come in patches, more of them the more the history did. */
    private static boolean breach(Palette paint, int x, int y, int z) {
        double damage = paint.damage();
        return paint.share(x >> 1, y >> 1, z >> 1, 11) < damage * 0.3
                && paint.share(x, y, z, 12) < 0.7;
    }

    /** Inside another volume and not only on its wall. */
    private static boolean within(Job job, int x, int y, int z, Box self) {
        for (Volume other : job.volumes()) {
            Box box = other.box();
            if (box != self
                    && Pen.contains(box, x, y, z)
                    && x > box.from().x()
                    && x < box.from().x() + box.width() - 1
                    && z > box.from().z()
                    && z < box.from().z() + box.length() - 1) {
                return true;
            }
        }
        return false;
    }

    /** Whether a floor of a room in this volume is at y. */
    private static boolean floor(Job job, Box box, int y) {
        for (Room room : job.plan().rooms()) {
            if (room.box().from().y() - 1 == y
                    && Job.covers(box, room.box().from().x(), room.box().from().z())) {
                return true;
            }
        }
        return false;
    }

    /** The plinth, the supports and the cornice: what stands out from the wall. */
    static void depth(Job job, Roofs roofs) {
        Exterior.Walls look = job.look().walls();
        Palette paint = job.paint();
        Pen pen = job.pen();
        for (Volume volume : job.volumes()) {
            Box box = volume.box();
            int low = box.from().y();
            int top = Job.top(box);
            boolean parapet = roofs.shape(volume).equals("slop_poi:parapet");
            for (Direction side : Direction.Plane.HORIZONTAL) {
                Job.Face face = new Job.Face(box, side);
                List<Integer> posts = supports(face.length(), look.spacing());
                for (int along = 0; along < face.length(); along++) {
                    int x = face.x(along, 1);
                    int z = face.z(along, 1);
                    if (low == 0 && look.plinth()) {
                        for (int y = job.foot(x, z); y <= 1; y++) {
                            if (job.free(x, y, z)) {
                                pen.set(
                                        x,
                                        y,
                                        z,
                                        y == 1
                                                ? paint.stair(
                                                        x, y, z, Palette.STAIR, face.in(), false)
                                                : paint.state(x, y, z, Palette.FOUNDATION));
                            }
                        }
                    }
                    if (posts.contains(along)) {
                        post(job, face, along, look.support());
                    } else if (!parapet && look.cornice().equals("slop_poi:corbels")) {
                        if (along % 2 == 0 && job.free(x, top - 1, z)) {
                            pen.set(
                                    x,
                                    top - 1,
                                    z,
                                    paint.stair(x, top - 1, z, Palette.STAIR, face.in(), true));
                        }
                    } else if (!parapet && look.cornice().equals("slop_poi:ledge")) {
                        if (job.free(x, top - 1, z)) {
                            pen.set(
                                    x,
                                    top - 1,
                                    z,
                                    paint.slab(x, top - 1, z, Palette.ROOF_SLAB, true));
                        }
                    }
                }
            }
        }
    }

    private static void post(Job job, Job.Face face, int along, String support) {
        Box box = face.box();
        int low = box.from().y();
        int height = box.height() - 1;
        switch (support) {
            case "slop_poi:buttress" -> {
                pillar(job, face, along, 1, low + height * 2 / 3);
                if (height >= 8) {
                    pillar(job, face, along, 2, low + height / 3);
                }
            }
            case "slop_poi:pilaster" -> pillar(job, face, along, 1, low + height - 1);
            default -> {}
        }
    }

    /** From the ground, or the roof it stands on, up to a sloping cap. */
    private static void pillar(Job job, Job.Face face, int along, int out, int cap) {
        int x = face.x(along, out);
        int z = face.z(along, out);
        if (!job.pen().reaches(x, z)) {
            return;
        }
        int low = face.box().from().y();
        for (int y = low == 0 ? job.foot(x, z) : low + 1; y <= cap; y++) {
            if (job.free(x, y, z)) {
                job.pen()
                        .set(
                                x,
                                y,
                                z,
                                y == cap
                                        ? job.paint()
                                                .stair(x, y, z, Palette.STAIR, face.in(), false)
                                        : job.paint().state(x, y, z, Palette.SUPPORT));
            }
        }
    }
}
