package io.github.virtuouz.slop.poi.world.outside;

import io.github.virtuouz.slop.poi.planner.data.Exterior;
import io.github.virtuouz.slop.poi.planner.plan.Box;
import net.minecraft.core.Direction;

/** Rare things that make one place in many stand out. At most one of them is chosen. */
final class Features {
    static final String LEANING_SPIRE = "slop_poi:leaning_spire";
    private static final String BROKEN_BRIDGE = "slop_poi:broken_bridge";
    private static final String GIBBET = "slop_poi:gibbet";

    private Features() {}

    /** The feature of this place, or "". */
    static String choose(Job job) {
        int i = 0;
        for (Exterior.Feature feature : job.look().features()) {
            boolean wanted =
                    feature.purposes().isEmpty()
                            || feature.purposes().contains(job.setting().purpose());
            if (wanted && job.paint().share(i++, 0, 0, 51) < feature.chance()) {
                return feature.id();
            }
        }
        return "";
    }

    static void draw(Job job, String feature, Openings openings) {
        if (job.volumes().isEmpty() || !feature.equals(BROKEN_BRIDGE) && !feature.equals(GIBBET)) {
            return;
        }
        // On the tallest volume, on a side away from the door.
        Box box = job.volumes().get(0).box();
        for (var volume : job.volumes()) {
            if (Job.top(volume.box()) > Job.top(box)) {
                box = volume.box();
            }
        }
        int first = (int) (job.paint().share(0, 0, 0, 52) * 4);
        for (int i = 0; i < 4; i++) {
            Direction side = Direction.from2DDataValue((first + i) % 4);
            if (job.way() != null && side == job.way().front()) {
                continue;
            }
            Job.Face face = new Job.Face(box, side);
            int along = face.length() / 2;
            boolean hung =
                    feature.equals(GIBBET)
                            ? gibbet(job, openings, face, along)
                            : bridge(job, openings, face, along);
            if (hung) {
                return;
            }
        }
    }

    private static boolean clear(Job job, Job.Face face, int along, int y, int reach) {
        for (int out = 1; out <= reach; out++) {
            int x = face.x(along, out);
            int z = face.z(along, out);
            if (!job.free(x, y, z) || job.setting().groundAt(x, z) > y - 6) {
                return false;
            }
        }
        return true;
    }

    /** A beam with a cage on a chain. */
    private static boolean gibbet(Job job, Openings openings, Job.Face face, int along) {
        int y = Job.top(face.box()) - 1;
        if (!clear(job, face, along - 1, y, 4)
                || !clear(job, face, along, y, 4)
                || !clear(job, face, along + 1, y, 4)
                || openings.glazed(face.x(along, 0), y, face.z(along, 0))) {
            return false;
        }
        Palette paint = job.paint();
        Pen pen = job.pen();
        Direction.Axis axis = face.side().getAxis();
        for (int out = 1; out <= 3; out++) {
            int x = face.x(along, out);
            int z = face.z(along, out);
            pen.set(x, y, z, paint.beam(x, y, z, Palette.SUPPORT, axis));
        }
        int x = face.x(along, 3);
        int z = face.z(along, 3);
        pen.set(x, y - 1, z, paint.beam(x, y - 1, z, Palette.CHAIN, Direction.Axis.Y));
        // A ring of bars between two plates: bars only join with what stands beside them.
        for (int beside = -1; beside <= 1; beside++) {
            for (int out = 2; out <= 4; out++) {
                int atX = face.x(along + beside, out);
                int atZ = face.z(along + beside, out);
                pen.set(atX, y - 2, atZ, paint.slab(atX, y - 2, atZ, Palette.ROOF_SLAB, false));
                pen.set(atX, y - 5, atZ, paint.slab(atX, y - 5, atZ, Palette.ROOF_SLAB, true));
                if (beside != 0 || out != 3) {
                    for (int down = 3; down <= 4; down++) {
                        pen.set(
                                atX,
                                y - down,
                                atZ,
                                paint.state(atX, y - down, atZ, Palette.WINDOW));
                    }
                }
            }
        }
        return true;
    }

    /** What is left of a bridge to somewhere that is gone. */
    private static boolean bridge(Job job, Openings openings, Job.Face face, int along) {
        int y = face.box().from().y() + Math.max(6, (face.box().height() - 1) / 2);
        if (y >= Job.top(face.box()) - 3 || !clear(job, face, along, y, 6)) {
            return false;
        }
        // No window may end up looking into the deck or the corbels under it.
        for (int beside = -1; beside <= 1; beside++) {
            for (int up = -2; up <= 1; up++) {
                if (openings.glazed(face.x(along + beside, 0), y + up, face.z(along + beside, 0))) {
                    return false;
                }
            }
        }
        Palette paint = job.paint();
        Pen pen = job.pen();
        for (int beside = -1; beside <= 1; beside++) {
            int length = 4 + (int) (paint.share(beside, y, 0, 53) * 3);
            for (int out = 1; out <= length; out++) {
                int x = face.x(along + beside, out);
                int z = face.z(along + beside, out);
                pen.set(x, y, z, paint.state(x, y, z, Palette.FLOOR));
                if (out <= 2) {
                    pen.set(
                            x,
                            y - 1,
                            z,
                            out == 2
                                    ? paint.stair(x, y - 1, z, Palette.STAIR, face.in(), true)
                                    : paint.state(x, y - 1, z, Palette.SUPPORT));
                }
                if (out == 1) {
                    pen.set(x, y - 2, z, paint.stair(x, y - 2, z, Palette.STAIR, face.in(), true));
                }
                if (beside != 0 && out < length && paint.share(x, y + 1, z, 54) < 0.8) {
                    pen.set(x, y + 1, z, paint.state(x, y + 1, z, Palette.RAIL));
                }
            }
            // The arch of the door it led to, walled up.
            int x = face.x(along + beside, 0);
            int z = face.z(along + beside, 0);
            for (int up = 1; up <= 3; up++) {
                Palette.Role role = beside == 0 && up < 3 ? Palette.BASE : Palette.ACCENT;
                pen.set(x, y + up, z, paint.state(x, y + up, z, role));
            }
        }
        return true;
    }
}
