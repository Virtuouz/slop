package io.github.virtuouz.slop.poi.planner;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.virtuouz.slop.poi.planner.data.Size;
import io.github.virtuouz.slop.poi.planner.plan.Box;
import io.github.virtuouz.slop.poi.planner.plan.Door;
import io.github.virtuouz.slop.poi.planner.plan.Facing;
import io.github.virtuouz.slop.poi.planner.plan.Opening;
import io.github.virtuouz.slop.poi.planner.plan.Plan;
import io.github.virtuouz.slop.poi.planner.plan.Pos;
import io.github.virtuouz.slop.poi.planner.plan.Room;
import io.github.virtuouz.slop.poi.planner.plan.RoomMap;
import io.github.virtuouz.slop.poi.planner.plan.Stairs;
import io.github.virtuouz.slop.poi.planner.plan.Volume;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Looks at a finished layout block by block, with none of the planner's own code. What is carved
 * out are the rooms, the doors with their passages, and the stairs; all else is taken to be solid.
 */
final class LayoutCheck {
    private static final int[][] SIDES = {
        {1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}
    };

    private final Site site;
    private final Plan plan;
    private final Map<Integer, Room> rooms = new HashMap<>();

    /** Which room each block inside one belongs to. */
    private final Map<Pos, Integer> inRoom = new HashMap<>();

    /** Which connection each block of a doorway or passage belongs to. */
    private final Map<Pos, Integer> inDoor = new HashMap<>();

    private LayoutCheck(Site site, Plan plan) {
        this.site = site;
        this.plan = plan;
    }

    static void sound(Recipe recipe, Site site, Plan plan) {
        LayoutCheck check = new LayoutCheck(site, plan);
        check.rooms(recipe);
        check.connections();
        check.doors();
        check.stairs();
        check.entrance();
        check.volumes();
        check.space(recipe);
    }

    private static List<Pos> blocks(Box box) {
        List<Pos> blocks = new ArrayList<>(box.width() * box.height() * box.length());
        for (int x = 0; x < box.width(); x++) {
            for (int y = 0; y < box.height(); y++) {
                for (int z = 0; z < box.length(); z++) {
                    blocks.add(new Pos(box.from().x() + x, box.from().y() + y, box.from().z() + z));
                }
            }
        }
        return blocks;
    }

    private static Pos beside(Pos pos, int[] side) {
        return new Pos(pos.x() + side[0], pos.y() + side[1], pos.z() + side[2]);
    }

    private void rooms(Recipe recipe) {
        assertEquals(plan.map().spots().size(), plan.rooms().size(), "a room for every spot");
        for (Room room : plan.rooms()) {
            assertTrue(rooms.put(room.spot(), room) == null, "two rooms for " + room.spot());
            Size size =
                    recipe.rooms()
                            .get(plan.map().spots().get(room.spot()).room().orElseThrow())
                            .size();
            Box box = room.box();
            assertTrue(
                    box.width() >= Math.max(3, size.width().min())
                            && box.width() <= size.width().max()
                            && box.length() >= Math.max(3, size.length().min())
                            && box.length() <= size.length().max(),
                    "size of " + room.spot() + ": " + box);
            assertTrue(box.height() >= 3 && box.height() >= size.height().min(), "headroom " + box);
            assertTrue(box.height() <= size.height().max(), "too high " + box);
            for (Pos pos : blocks(box)) {
                assertTrue(inRoom.put(pos, room.spot()) == null, "rooms overlap at " + pos);
            }
        }
        // A wall or floor lies between any two rooms.
        inRoom.forEach((pos, spot) -> {
            for (int[] side : SIDES) {
                Integer other = inRoom.get(beside(pos, side));
                assertTrue(other == null || other.equals(spot), "no wall at " + pos);
            }
        });
        for (Room a : plan.rooms()) {
            for (Room b : plan.rooms()) {
                if (a.floor() == b.floor()) {
                    assertEquals(a.box().from().y(), b.box().from().y(), "one floor, one height");
                } else if (a.floor() < b.floor()) {
                    assertTrue(
                            a.box().from().y() + a.box().height() < b.box().from().y(),
                            "floors run into each other");
                }
            }
        }
        assertEquals(0, rooms.get(plan.map().entrance()).floor());
        assertEquals(1, rooms.get(plan.map().entrance()).box().from().y());
    }

    /**
     * Each connection of the map is one door or one flight, with its mark, and there are no more.
     */
    private void connections() {
        List<RoomMap.Connection> left = new ArrayList<>(plan.map().connections());
        for (Door door : plan.doors()) {
            assertEquals(floor(door.from()), floor(door.to()), "a door between floors");
            take(left, door.from(), door.to(), door.mark());
        }
        for (Stairs stairs : plan.stairs()) {
            assertTrue(floor(stairs.from()) != floor(stairs.to()), "stairs on one floor");
            take(left, stairs.from(), stairs.to(), stairs.mark());
        }
        assertEquals(List.of(), left, "connections without a door or stairs");
    }

    private int floor(int spot) {
        return rooms.get(spot).floor();
    }

    private static void take(List<RoomMap.Connection> left, int from, int to, RoomMap.Mark mark) {
        var found =
                left.stream()
                        .filter(way -> way.from() == from && way.to() == to && way.mark() == mark)
                        .findFirst();
        assertTrue(found.isPresent(), "no such connection: " + from + " " + to + " " + mark);
        left.remove(found.get());
    }

    private void doors() {
        for (int i = 0; i < plan.doors().size(); i++) {
            Door door = plan.doors().get(i);
            assertTrue(door.box().height() >= 2, "a low door");
            List<Box> boxes = new ArrayList<>(List.of(door.box()));
            boxes.addAll(door.passage());
            for (Box box : boxes) {
                for (Pos pos : blocks(box)) {
                    assertTrue(!inRoom.containsKey(pos), "a door inside a room at " + pos);
                    Integer before = inDoor.put(pos, i);
                    assertTrue(before == null || before == i, "two doors in one place " + pos);
                }
            }
        }
        for (int i = 0; i < plan.doors().size(); i++) {
            Door door = plan.doors().get(i);
            // Everything that can be reached through this door's own blocks.
            Set<Pos> been = new HashSet<>(blocks(door.box()));
            List<Pos> next = new ArrayList<>(been);
            Set<Integer> touches = new HashSet<>();
            while (!next.isEmpty()) {
                Pos pos = next.remove(next.size() - 1);
                for (int[] side : SIDES) {
                    Pos other = beside(pos, side);
                    Integer room = inRoom.get(other);
                    if (room != null) {
                        assertTrue(side[1] == 0, "a door through a floor");
                        touches.add(room);
                    }
                    Integer through = inDoor.get(other);
                    if (through != null) {
                        assertEquals(i, through, "two doors run together at " + other);
                        if (been.add(other)) {
                            next.add(other);
                        }
                    }
                }
            }
            assertEquals(Set.of(door.from(), door.to()), touches, "where the door leads");
            Set<Pos> mine = new HashSet<>(blocks(door.box()));
            door.passage().forEach(box -> mine.addAll(blocks(box)));
            assertEquals(mine, been, "a passage in pieces");
            assertTrue(
                    blocks(door.box()).stream()
                            .anyMatch(pos ->
                                    Integer.valueOf(door.from())
                                            .equals(inRoom.get(back(pos, door.facing())))),
                    "the doorway isn't in the wall of " + door.from());
        }
    }

    private static Pos back(Pos pos, Facing facing) {
        return switch (facing) {
            case NORTH -> new Pos(pos.x(), pos.y(), pos.z() + 1);
            case SOUTH -> new Pos(pos.x(), pos.y(), pos.z() - 1);
            case WEST -> new Pos(pos.x() + 1, pos.y(), pos.z());
            case EAST -> new Pos(pos.x() - 1, pos.y(), pos.z());
        };
    }

    /**
     * The blocks of the ground plan that the stairs stand on: a straight flight's ends stay free.
     */
    private void stairs() {
        Map<Pos, Integer> steps = new HashMap<>();
        Map<Pos, Integer> air = new HashMap<>();
        for (int i = 0; i < plan.stairs().size(); i++) {
            Stairs stairs = plan.stairs().get(i);
            Box box = stairs.box();
            boolean up = floor(stairs.from()) < floor(stairs.to());
            Room lower = rooms.get(up ? stairs.from() : stairs.to());
            Room upper = rooms.get(up ? stairs.to() : stairs.from());
            boolean ladder = stairs.kind().equals(Stairs.LADDER);
            int climb = upper.box().from().y() - lower.box().from().y();
            assertEquals(lower.box().from().y(), box.from().y(), "starts in the air");
            assertEquals(climb + (ladder ? 2 : 3), box.height(), "headroom of " + stairs);
            assertTrue(box.from().y() + box.height() <= top(upper.box()), "a low ceiling above");
            if (!ladder) {
                assertEquals(1, upper.floor() - lower.floor(), "only ladders pass floors");
            }
            switch (stairs.kind()) {
                case Stairs.STRAIGHT -> straight(stairs, lower.box(), upper.box(), climb);
                case Stairs.SPIRAL -> {
                    assertTrue(box.width() == 3 && box.length() == 3, "a spiral is 3 by 3");
                    assertTrue(climb <= 8, "a spiral too steep");
                }
                case Stairs.LADDER ->
                        assertTrue(box.width() == 1 && box.length() == 1, "a ladder is 1 by 1");
                default -> throw new AssertionError("unknown stairs " + stairs.kind());
            }
            assertTrue(within(box, lower.box()) && within(box, upper.box()), "outside its rooms");
            // Nothing on the floors in between opens into the shaft.
            for (Room room : plan.rooms()) {
                if (room.floor() > lower.floor() && room.floor() < upper.floor()) {
                    assertTrue(!near(box, room.box()), "a shaft open to " + room.spot());
                }
            }
            for (Door door : plan.doors()) {
                if (floor(door.from()) > lower.floor() && floor(door.from()) < upper.floor()) {
                    List<Box> boxes = new ArrayList<>(door.passage());
                    boxes.add(door.box());
                    boxes.forEach(other -> assertTrue(!near(box, other), "a shaft in a passage"));
                }
            }
        }
        // A door doesn't lead into stairs.
        for (Pos pos : inDoor.keySet()) {
            for (int[] side : SIDES) {
                Pos in = beside(pos, side);
                if (!inRoom.containsKey(in)) {
                    continue;
                }
                for (Stairs stairs : plan.stairs()) {
                    for (int spot : new int[] {stairs.from(), stairs.to()}) {
                        Box box = stairs.box();
                        if (stairs.kind().equals(Stairs.LADDER)) {
                            Pos post = back(box.from(), stairs.facing());
                            assertTrue(
                                    spot != inRoom.get(in)
                                            || in.x() != post.x()
                                            || in.z() != post.z(),
                                    "a door onto a ladder's post at " + in);
                        }
                        assertTrue(
                                spot != inRoom.get(in)
                                        || in.x() < box.from().x()
                                        || in.x() >= box.from().x() + box.width()
                                        || in.z() < box.from().z()
                                        || in.z() >= box.from().z() + box.length(),
                                "a door into stairs at " + in);
                    }
                }
            }
        }
    }

    /** Steps don't stand where another flight needs the air. */
    private void straight(Stairs stairs, Box lower, Box upper, int climb) {
        Box box = stairs.box();
        boolean alongX = stairs.facing() == Facing.WEST || stairs.facing() == Facing.EAST;
        assertEquals(climb, alongX ? box.width() : box.length(), "a step for every block");
        assertEquals(1, alongX ? box.length() : box.width());
        int towards = stairs.facing() == Facing.NORTH || stairs.facing() == Facing.WEST ? 1 : -1;
        int first =
                towards > 0
                        ? alongX ? box.from().x() : box.from().z()
                        : (alongX ? box.from().x() : box.from().z()) + climb - 1;
        int across = alongX ? box.from().z() : box.from().x();
        int before = first - towards;
        int after = first + towards * climb;
        Pos start =
                alongX
                        ? new Pos(before, lower.from().y(), across)
                        : new Pos(across, lower.from().y(), before);
        Pos end =
                alongX
                        ? new Pos(after, upper.from().y(), across)
                        : new Pos(across, upper.from().y(), after);
        assertTrue(inRoom.containsKey(start), "no floor before the first step of " + stairs);
        assertTrue(inRoom.containsKey(end), "no floor after the last step of " + stairs);
        // Headroom over every step, clear of the steps of other flights.
        for (int step = 0; step < climb; step++) {
            for (Stairs other : plan.stairs()) {
                if (other == stairs || !other.kind().equals(Stairs.STRAIGHT)) {
                    continue;
                }
                int at = first + towards * step;
                int x = alongX ? at : across;
                int z = alongX ? across : at;
                Box its = other.box();
                if (x >= its.from().x()
                        && x < its.from().x() + its.width()
                        && z >= its.from().z()
                        && z < its.from().z() + its.length()) {
                    assertEquals(stairs.facing(), other.facing(), "flights that cross");
                }
            }
        }
    }

    private static int top(Box box) {
        return box.from().y() + box.height();
    }

    private static boolean within(Box stairs, Box room) {
        return stairs.from().x() >= room.from().x()
                && stairs.from().z() >= room.from().z()
                && stairs.from().x() + stairs.width() <= room.from().x() + room.width()
                && stairs.from().z() + stairs.length() <= room.from().z() + room.length();
    }

    /** Whether two ground plans overlap or touch side by side. */
    private static boolean near(Box a, Box b) {
        return a.from().x() - 1 < b.from().x() + b.width()
                && b.from().x() - 1 < a.from().x() + a.width()
                && a.from().z() - 1 < b.from().z() + b.length()
                && b.from().z() - 1 < a.from().z() + a.length();
    }

    private void entrance() {
        assertEquals(1, plan.openings().size(), "one way in");
        Opening way = plan.openings().get(0);
        assertEquals("doorway", way.kind());
        assertEquals(site.entrance(), way.facing());
        boolean fromEntrance = false;
        for (Pos pos : blocks(way.box())) {
            assertTrue(!inRoom.containsKey(pos) && !inDoor.containsKey(pos), "a blocked way in");
            fromEntrance |=
                    Integer.valueOf(plan.map().entrance())
                            .equals(inRoom.get(back(pos, way.facing())));
            // Straight out from here there is nothing of the place.
            Pos out = pos;
            for (int i = 0; i < 60; i++) {
                out = back(out, opposite(way.facing()));
                assertTrue(
                        !inRoom.containsKey(out) && !inDoor.containsKey(out),
                        "the way in leads into " + out);
            }
        }
        assertTrue(fromEntrance, "the way in isn't the entrance's");
    }

    private static Facing opposite(Facing facing) {
        return switch (facing) {
            case NORTH -> Facing.SOUTH;
            case SOUTH -> Facing.NORTH;
            case WEST -> Facing.EAST;
            case EAST -> Facing.WEST;
        };
    }

    private void volumes() {
        if (site.kind().equals("slop_poi:underground")) {
            assertEquals(List.of(), plan.volumes(), "an outer shape below ground");
            return;
        }
        assertTrue(!plan.volumes().isEmpty() && plan.volumes().size() <= 3, "volumes");
        for (Room room : plan.rooms()) {
            if (room.floor() >= 0) {
                assertTrue(
                        plan.volumes().stream().anyMatch(volume -> holds(volume, room.box())),
                        "no volume around " + room);
            } else {
                assertEquals(List.of(), room.outer(), "a cellar with an outer wall");
            }
        }
        int first = volume(plan.volumes().get(0).box());
        for (Volume volume : plan.volumes()) {
            assertTrue(volume(volume.box()) <= first, "the first volume is the dominant one");
        }
    }

    private static int volume(Box box) {
        return box.width() * box.height() * box.length();
    }

    /** With the walls, floor and roof around the room. */
    private static boolean holds(Volume volume, Box room) {
        Box box = volume.box();
        return room.from().x() > box.from().x()
                && room.from().y() > box.from().y()
                && room.from().z() > box.from().z()
                && room.from().x() + room.width() < box.from().x() + box.width()
                && top(room) < top(box)
                && room.from().z() + room.length() < box.from().z() + box.length();
    }

    private void space(Recipe recipe) {
        List<Box> all = new ArrayList<>();
        plan.volumes().forEach(volume -> all.add(volume.box()));
        plan.rooms().forEach(room -> all.add(grown(room.box())));
        plan.doors().forEach(door -> door.passage().forEach(box -> all.add(grown(box))));
        plan.stairs().forEach(stairs -> all.add(stairs.box()));
        int bottom = Integer.MAX_VALUE;
        int top = Integer.MIN_VALUE;
        Size size = recipe.poi().size();
        int wide = Math.min(48, Math.min(site.width(), size.width().max()));
        int deep = Math.min(48, Math.min(site.length(), size.length().max()));
        int x0 = Integer.MAX_VALUE;
        int x1 = Integer.MIN_VALUE;
        int z0 = Integer.MAX_VALUE;
        int z1 = Integer.MIN_VALUE;
        for (Box box : all) {
            x0 = Math.min(x0, box.from().x());
            x1 = Math.max(x1, box.from().x() + box.width());
            z0 = Math.min(z0, box.from().z());
            z1 = Math.max(z1, box.from().z() + box.length());
            bottom = Math.min(bottom, box.from().y());
            top = Math.max(top, top(box));
        }
        assertTrue(x0 >= 0 && z0 >= 0 && x1 <= site.width() && z1 <= site.length(), "outside");
        assertTrue(x1 - x0 <= wide && z1 - z0 <= deep, "too wide: " + (x1 - x0) + " " + (z1 - z0));
        assertTrue(
                top - bottom <= Math.min(site.height(), size.height().max()),
                "too high: " + bottom + " to " + top);
    }

    private static Box grown(Box box) {
        return new Box(
                new Pos(box.from().x() - 1, box.from().y() - 1, box.from().z() - 1),
                box.width() + 2,
                box.height() + 2,
                box.length() + 2);
    }
}
