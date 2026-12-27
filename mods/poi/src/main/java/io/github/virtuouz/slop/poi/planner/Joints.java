package io.github.virtuouz.slop.poi.planner;

import io.github.virtuouz.slop.poi.planner.plan.Box;
import io.github.virtuouz.slop.poi.planner.plan.Door;
import io.github.virtuouz.slop.poi.planner.plan.Facing;
import io.github.virtuouz.slop.poi.planner.plan.Pos;
import io.github.virtuouz.slop.poi.planner.plan.RoomMap;
import io.github.virtuouz.slop.poi.planner.plan.Stairs;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Random;

/**
 * Finds where a door or a flight of stairs can lead from the room of one building into that of
 * another. It knows all rooms, doors and stairs there are so far, of every building.
 */
final class Joints {
    /** The thickest wall, or two walls, that a doorway goes through. */
    private static final int THICKEST = 5;

    /** How far a doorway into the open is led on, so that nothing is built right before it. */
    private static final int OUT = 3;

    /** Whether a column is open ground that is walked on at this height. */
    interface Ground {
        boolean open(int x, int feet, int z);
    }

    private final List<Box> rooms = new ArrayList<>();
    private final List<Box> ways = new ArrayList<>();
    private final List<Box> stairs = new ArrayList<>();

    /** What it knows so far, to try something out with. */
    Joints copy() {
        Joints copy = new Joints();
        copy.rooms.addAll(rooms);
        copy.ways.addAll(ways);
        copy.stairs.addAll(stairs);
        return copy;
    }

    void way(Box box) {
        ways.add(box);
    }

    void room(Box box) {
        rooms.add(box);
    }

    void door(Door door) {
        ways.add(door.box());
        ways.addAll(door.passage());
    }

    void stairs(Stairs flight) {
        stairs.add(flight.box());
    }

    static int dx(Facing side) {
        return side == Facing.EAST ? 1 : side == Facing.WEST ? -1 : 0;
    }

    static int dz(Facing side) {
        return side == Facing.SOUTH ? 1 : side == Facing.NORTH ? -1 : 0;
    }

    static Facing opposite(Facing side) {
        return Facing.values()[(side.ordinal() + 2) % 4];
    }

    static int endX(Box box) {
        return box.from().x() + box.width();
    }

    static int endY(Box box) {
        return box.from().y() + box.height();
    }

    static int endZ(Box box) {
        return box.from().z() + box.length();
    }

    static boolean meet(Box a, Box b) {
        return a.from().x() < endX(b)
                && b.from().x() < endX(a)
                && a.from().y() < endY(b)
                && b.from().y() < endY(a)
                && a.from().z() < endZ(b)
                && b.from().z() < endZ(a);
    }

    static Box grown(Box box, int by) {
        return new Box(
                new Pos(box.from().x() - by, box.from().y(), box.from().z() - by),
                box.width() + 2 * by,
                box.height(),
                box.length() + 2 * by);
    }

    /** A box {@code deep} blocks out from a side of a room, over part of that side. */
    private static Box out(Box room, Facing side, int at, int wide, int start, int deep, int high) {
        int y = room.from().y();
        return switch (side) {
            case EAST -> new Box(new Pos(endX(room) + start, y, at), deep, high, wide);
            case WEST -> new Box(new Pos(room.from().x() - start - deep, y, at), deep, high, wide);
            case SOUTH -> new Box(new Pos(at, y, endZ(room) + start), wide, high, deep);
            case NORTH -> new Box(new Pos(at, y, room.from().z() - start - deep), wide, high, deep);
        };
    }

    /** Positions along a side, the middle first and then ever further from it. */
    private static List<Integer> along(int lo, int hi, int wide) {
        List<Integer> found = new ArrayList<>();
        int middle = Math.floorDiv(lo + hi - wide + 1, 2);
        for (int off = 0; off <= hi - lo; off++) {
            for (int sign = 1; sign >= (off == 0 ? 1 : -1); sign -= 2) {
                int at = middle + sign * off;
                if (at >= lo && at + wide - 1 <= hi) {
                    found.add(at);
                }
            }
        }
        return found;
    }

    /** Whether the box runs through no room and no stairs, and has none right behind its walls. */
    private boolean solid(Box box) {
        Box walls = grown(box, 0);
        return rooms.stream().noneMatch(room -> meet(room, walls))
                && stairs.stream().noneMatch(flight -> meet(flight, grown(box, 1)));
    }

    /**
     * A doorway between two rooms on one height that stand side by side.
     *
     * @param widest most blocks across, an odd number
     */
    Optional<Door> door(int from, Box a, int to, Box b, RoomMap.Mark mark, int widest) {
        if (a.from().y() != b.from().y()) {
            return Optional.empty();
        }
        for (int wide = widest; wide >= 1; wide -= 2) {
            for (Facing side : Facing.values()) {
                int gap =
                        switch (side) {
                            case EAST -> b.from().x() - endX(a);
                            case WEST -> a.from().x() - endX(b);
                            case SOUTH -> b.from().z() - endZ(a);
                            case NORTH -> a.from().z() - endZ(b);
                        };
                if (gap < 1 || gap > THICKEST) {
                    continue;
                }
                boolean alongZ = dx(side) != 0;
                int lo =
                        alongZ
                                ? Math.max(a.from().z(), b.from().z())
                                : Math.max(a.from().x(), b.from().x());
                int hi = (alongZ ? Math.min(endZ(a), endZ(b)) : Math.min(endX(a), endX(b))) - 1;
                int high = Math.min(wide >= 3 ? 3 : 2, Math.min(a.height(), b.height()));
                for (int at : along(lo, hi, wide)) {
                    Box way = out(a, side, at, wide, 0, gap, high);
                    if (solid(way)) {
                        return Optional.of(door(from, to, mark, a, side, at, wide, gap, high));
                    }
                }
            }
        }
        return Optional.empty();
    }

    private static Door door(
            int from,
            int to,
            RoomMap.Mark mark,
            Box room,
            Facing side,
            int at,
            int wide,
            int deep,
            int high) {
        return new Door(
                from,
                to,
                mark,
                out(room, side, at, wide, 0, 1, high),
                deep > 1 ? List.of(out(room, side, at, wide, 1, deep - 1, high)) : List.of(),
                side);
    }

    /**
     * A doorway from a room through the building's outer wall to open ground.
     *
     * @param building the outer walls, which the way may lead through
     * @param inwards whether the room is the one that the way leads to
     */
    Optional<Door> outside(
            int room, Box box, int yard, Box building, Ground ground, int widest, boolean inwards) {
        for (int wide = widest; wide >= 1; wide -= 2) {
            int high = Math.min(wide >= 3 ? 3 : 2, box.height());
            for (Facing side :
                    new Facing[] {Facing.SOUTH, Facing.EAST, Facing.WEST, Facing.NORTH}) {
                boolean alongZ = dx(side) != 0;
                int lo = alongZ ? box.from().z() : box.from().x();
                int hi = (alongZ ? endZ(box) : endX(box)) - 1;
                int wall =
                        switch (side) {
                            case EAST -> endX(building) - endX(box);
                            case WEST -> box.from().x() - building.from().x();
                            case SOUTH -> endZ(building) - endZ(box);
                            case NORTH -> box.from().z() - building.from().z();
                        };
                if (wall < 1 || wall > THICKEST) {
                    continue;
                }
                for (int at : along(lo, hi, wide)) {
                    Box way = out(box, side, at, wide, 0, wall + OUT, high);
                    if (solid(way) && open(out(box, side, at, wide, wall, OUT, high), ground)) {
                        Door door =
                                door(
                                        room,
                                        yard,
                                        RoomMap.Mark.OPEN,
                                        box,
                                        side,
                                        at,
                                        wide,
                                        wall,
                                        high);
                        return Optional.of(
                                inwards
                                        ? new Door(
                                                yard,
                                                room,
                                                door.mark(),
                                                door.box(),
                                                door.passage(),
                                                opposite(side))
                                        : door);
                    }
                }
            }
        }
        return Optional.empty();
    }

    private static boolean open(Box box, Ground ground) {
        for (int x = box.from().x(); x < endX(box); x++) {
            for (int z = box.from().z(); z < endZ(box); z++) {
                if (!ground.open(x, box.from().y(), z)) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Stairs between two rooms of which one is above the other, or null. */
    Stairs flight(int from, Box a, int to, Box b, Random random) {
        return a.from().y() < b.from().y()
                ? spiral(from, to, a, b, RoomMap.Mark.OPEN, random).orElse(null)
                : spiral(from, to, b, a, RoomMap.Mark.OPEN, random).orElse(null);
    }

    /** A spiral from a room up through its ceiling into the one above it, near a wall. */
    private Optional<Stairs> spiral(
            int from, int to, Box lower, Box upper, RoomMap.Mark mark, Random random) {
        int climb = upper.from().y() - lower.from().y();
        if (climb <= lower.height()
                || Math.min(lower.width(), lower.length()) < 5
                || Math.min(upper.width(), upper.length()) < 5) {
            return Optional.empty();
        }
        Box best = null;
        double least = Double.MAX_VALUE;
        int lastX = Math.min(endX(lower), endX(upper)) - 3;
        int lastZ = Math.min(endZ(lower), endZ(upper)) - 3;
        int firstX = Math.max(lower.from().x(), upper.from().x());
        int firstZ = Math.max(lower.from().z(), upper.from().z());
        for (int x = firstX; x <= lastX; x++) {
            for (int z = firstZ; z <= lastZ; z++) {
                Box box = new Box(new Pos(x, lower.from().y(), z), 3, climb + 3, 3);
                double cost =
                        Math.min(x - firstX, lastX - x)
                                + Math.min(z - firstZ, lastZ - z)
                                + random.nextDouble() * 3;
                if (cost < least && clear(box, lower, upper)) {
                    least = cost;
                    best = box;
                }
            }
        }
        return Optional.ofNullable(best)
                .map(box -> new Stairs(from, to, mark, Stairs.SPIRAL, box, Facing.SOUTH));
    }

    private boolean clear(Box box, Box lower, Box upper) {
        Box around = grown(box, 1);
        return rooms.stream()
                        .noneMatch(room ->
                                !room.equals(lower) && !room.equals(upper) && meet(room, around))
                && stairs.stream().noneMatch(other -> meet(other, around))
                && ways.stream().noneMatch(way -> meet(grown(way, 1), around));
    }
}
