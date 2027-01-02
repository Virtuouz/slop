package io.github.virtuouz.slop.poi.world.outside;

import io.github.virtuouz.slop.poi.planner.data.Exterior;
import io.github.virtuouz.slop.poi.planner.plan.Box;
import io.github.virtuouz.slop.poi.planner.plan.Plan;
import io.github.virtuouz.slop.poi.planner.plan.Room;
import io.github.virtuouz.slop.poi.planner.plan.Volume;
import java.util.List;
import net.minecraft.core.Direction;

/** Everything that the parts of the outside draw with, for one call of the builder. */
record Job(Plan plan, Setting setting, Exterior look, Palette paint, Pen pen, Way way) {
    List<Volume> volumes() {
        return plan.volumes();
    }

    /** The y of the ceiling slab, the highest layer of the box. */
    static int top(Box box) {
        return box.from().y() + box.height() - 1;
    }

    static boolean covers(Box box, int x, int z) {
        return x >= box.from().x()
                && x < box.from().x() + box.width()
                && z >= box.from().z()
                && z < box.from().z() + box.length();
    }

    /** Whether the spot is part of a volume other than this one, which may be null. */
    boolean taken(int x, int y, int z, Box self) {
        for (Volume volume : volumes()) {
            if (volume.box() != self && Pen.contains(volume.box(), x, y, z)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Whether the spot lies in a room, also in a cellar, which has no volume where it reaches out.
     */
    boolean inside(int x, int y, int z) {
        for (Room room : plan.rooms()) {
            if (Pen.contains(room.box(), x, y, z)) {
                return true;
            }
        }
        return false;
    }

    /** Whether something may stick out here: not into a volume or before the door. */
    boolean free(int x, int y, int z) {
        return !taken(x, y, z, null) && (way == null || !way.before(x, y, z));
    }

    /** The lowest y that has to be solid under something that stands on the land at this column. */
    int foot(int x, int z) {
        return Math.min(setting.groundAt(x, z) - 3, -1);
    }

    /**
     * One side of a volume: positions along it from the lower end, and outwards from the wall, 0
     * being the wall itself.
     */
    record Face(Box box, Direction side) {
        boolean alongX() {
            return side.getAxis() == Direction.Axis.Z;
        }

        int length() {
            return alongX() ? box.width() : box.length();
        }

        int x(int along, int out) {
            if (alongX()) {
                return box.from().x() + along;
            }
            return side == Direction.WEST
                    ? box.from().x() - out
                    : box.from().x() + box.width() - 1 + out;
        }

        int z(int along, int out) {
            if (!alongX()) {
                return box.from().z() + along;
            }
            return side == Direction.NORTH
                    ? box.from().z() - out
                    : box.from().z() + box.length() - 1 + out;
        }

        /** Towards the wall, as seen from outside. */
        Direction in() {
            return side.getOpposite();
        }
    }
}
