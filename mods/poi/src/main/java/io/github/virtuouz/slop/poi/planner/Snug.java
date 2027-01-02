package io.github.virtuouz.slop.poi.planner;

import io.github.virtuouz.slop.poi.planner.plan.Box;
import io.github.virtuouz.slop.poi.planner.plan.Door;
import io.github.virtuouz.slop.poi.planner.plan.Facing;
import io.github.virtuouz.slop.poi.planner.plan.Opening;
import io.github.virtuouz.slop.poi.planner.plan.Pos;
import io.github.virtuouz.slop.poi.planner.plan.Room;
import io.github.virtuouz.slop.poi.planner.plan.Stairs;
import io.github.virtuouz.slop.poi.planner.plan.Volume;
import java.util.ArrayList;
import java.util.List;

/**
 * Lets rooms take the space of a house that no room has, which would otherwise be walled off and
 * empty. Only whole sides move, so that every room stays a rectangle.
 */
final class Snug {
    /** How much wider than its file says a room may get for it, a little at first. */
    private static final int[] MORE = {0, 3, 6, 9};

    private final List<Box> houses;
    private final List<Room> rooms;
    private final List<Integer> widest;
    private final List<Box> others = new ArrayList<>();

    private Snug(
            List<Volume> volumes,
            List<Room> rooms,
            List<Integer> widest,
            List<Door> doors,
            List<Stairs> stairs,
            List<Opening> openings) {
        houses = volumes.stream().map(Volume::box).toList();
        this.rooms = new ArrayList<>(rooms);
        this.widest = widest;
        for (Door door : doors) {
            others.add(door.box());
            others.addAll(door.passage());
        }
        stairs.forEach(flight -> others.add(flight.box()));
        openings.forEach(opening -> others.add(opening.box()));
    }

    /**
     * @param widest for each room the most blocks it may be wide and long
     */
    static List<Room> of(
            List<Volume> volumes,
            List<Room> rooms,
            List<Integer> widest,
            List<Door> doors,
            List<Stairs> stairs,
            List<Opening> openings) {
        return new Snug(volumes, rooms, widest, doors, stairs, openings).grow();
    }

    private List<Room> grow() {
        for (int more : MORE) {
            while (true) {
                int best = 0;
                int which = -1;
                Box grown = null;
                for (int i = 0; i < rooms.size(); i++) {
                    Box box = rooms.get(i).box();
                    for (Facing side : Facing.values()) {
                        boolean alongX = side == Facing.EAST || side == Facing.WEST;
                        int now = alongX ? box.width() : box.length();
                        for (int by = 1; now + by <= widest.get(i) + more; by++) {
                            Box wider = wider(box, side, by);
                            if (!inHouse(wider) || !free(i, strip(box, side, by))) {
                                break;
                            }
                            int gain = by * (alongX ? box.length() : box.width());
                            // One block alone is no space, only a thicker wall.
                            if (by > 1 && gain > best) {
                                best = gain;
                                which = i;
                                grown = wider;
                            }
                        }
                    }
                }
                if (which < 0) {
                    break;
                }
                Room room = rooms.get(which);
                rooms.set(which, new Room(room.spot(), grown, room.floor(), outer(room, grown)));
            }
        }
        return List.copyOf(rooms);
    }

    private static Box wider(Box box, Facing side, int by) {
        Pos from = box.from();
        return switch (side) {
            case NORTH ->
                    new Box(
                            new Pos(from.x(), from.y(), from.z() - by),
                            box.width(),
                            box.height(),
                            box.length() + by);
            case SOUTH -> new Box(from, box.width(), box.height(), box.length() + by);
            case WEST ->
                    new Box(
                            new Pos(from.x() - by, from.y(), from.z()),
                            box.width() + by,
                            box.height(),
                            box.length());
            case EAST -> new Box(from, box.width() + by, box.height(), box.length());
        };
    }

    /** What is new of it, with the walls, the floor and the ceiling around that. */
    private static Box strip(Box box, Facing side, int by) {
        Pos from = box.from();
        int x = from.x() - 1;
        int z = from.z() - 1;
        int width = box.width() + 2;
        int length = box.length() + 2;
        switch (side) {
            case NORTH -> {
                z = from.z() - by - 1;
                length = by + 1;
            }
            case SOUTH -> {
                z = from.z() + box.length();
                length = by + 1;
            }
            case WEST -> {
                x = from.x() - by - 1;
                width = by + 1;
            }
            case EAST -> {
                x = from.x() + box.width();
                width = by + 1;
            }
        }
        return new Box(new Pos(x, from.y() - 1, z), width, box.height() + 2, length);
    }

    private boolean inHouse(Box room) {
        Pos from = room.from();
        return houses.stream()
                .anyMatch(house ->
                        from.x() > house.from().x()
                                && from.z() > house.from().z()
                                && from.y() >= house.from().y()
                                && from.x() + room.width() < house.from().x() + house.width()
                                && from.z() + room.length() < house.from().z() + house.length()
                                && from.y() + room.height() < house.from().y() + house.height());
    }

    private boolean free(int self, Box strip) {
        for (int i = 0; i < rooms.size(); i++) {
            Box other = rooms.get(i).box();
            // A ceiling may be another room's floor.
            if (i != self && meets(strip, other)) {
                return false;
            }
        }
        return others.stream().noneMatch(other -> meets(strip, other));
    }

    private static boolean meets(Box a, Box b) {
        return a.from().x() < b.from().x() + b.width()
                && b.from().x() < a.from().x() + a.width()
                && a.from().z() < b.from().z() + b.length()
                && b.from().z() < a.from().z() + a.length()
                && a.from().y() < b.from().y() + b.height()
                && b.from().y() < a.from().y() + a.height();
    }

    private List<Facing> outer(Room room, Box box) {
        List<Facing> outer = new ArrayList<>(room.outer());
        for (Facing side : Facing.values()) {
            if (!outer.contains(side) && !inHouse(wider(box, side, 2))) {
                Box beyond = strip(box, side, 2);
                if (rooms.stream().noneMatch(other -> meets(beyond, other.box()))) {
                    outer.add(side);
                }
            }
        }
        outer.sort(null);
        return outer;
    }
}
