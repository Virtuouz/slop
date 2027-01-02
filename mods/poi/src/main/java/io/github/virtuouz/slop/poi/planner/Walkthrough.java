package io.github.virtuouz.slop.poi.planner;

import io.github.virtuouz.slop.poi.planner.data.Lock;
import io.github.virtuouz.slop.poi.planner.data.Trial;
import io.github.virtuouz.slop.poi.planner.plan.Box;
import io.github.virtuouz.slop.poi.planner.plan.Door;
import io.github.virtuouz.slop.poi.planner.plan.Facing;
import io.github.virtuouz.slop.poi.planner.plan.Grounds;
import io.github.virtuouz.slop.poi.planner.plan.Marker;
import io.github.virtuouz.slop.poi.planner.plan.Opening;
import io.github.virtuouz.slop.poi.planner.plan.Plan;
import io.github.virtuouz.slop.poi.planner.plan.Pos;
import io.github.virtuouz.slop.poi.planner.plan.Room;
import io.github.virtuouz.slop.poi.planner.plan.RoomMap;
import io.github.virtuouz.slop.poi.planner.plan.Stairs;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * A player who walks through a finished plan, block by block, and says what is wrong with it. It
 * knows the plan only by its records, and shares nothing with the steps that made it about what is
 * open.
 *
 * <p>How it reads the records:
 *
 * <ul>
 *   <li>Everything is solid but rooms, doorways, passages, stairs and openings. A {@code window} is
 *       an opening that nobody gets through; every other kind, such as a {@code breach}, is open.
 *       Damage that a builder does without an opening for it is not seen.
 *   <li>A straight flight has one step per block, away from {@code facing}, with three free blocks
 *       above each. A spiral is taken to be climbable from all sides around its post. A ladder has
 *       a post behind it.
 *   <li>A locked doorway is shut until its key spot was reached, a shortcut until its {@code from}
 *       room was, and a hidden one counts only for a player who looks for it. Locked and shortcut
 *       stairs are shut where they pass between the two rooms.
 *   <li>A chest is one solid block. A piece of furniture is one too, but for {@code
 *       slop_poi:fence}, which is too high to jump onto, {@code slop_poi:water} and {@code
 *       slop_poi:lava}.
 * </ul>
 */
public final class Walkthrough {
    /**
     * @param at where it is wrong
     * @param blocking the piece that is in the way, if it is plain which
     */
    public record Problem(String what, Pos at, Optional<Marker> blocking) {
        @Override
        public String toString() {
            return what + " at " + at.x() + " " + at.y() + " " + at.z();
        }
    }

    /**
     * @param beside the furniture a player comes to stand next to, which may be what shuts the way
     */
    public record Report(List<Problem> problems, List<Marker> beside) {}

    /** A part of the plan that is shut until the key spot was reached; no key spot means never. */
    private record Gate(RoomMap.Mark mark, List<Pos> blocks, int key, int from, int to) {}

    private final RoomMap map;
    private final List<Room> rooms;
    private final List<Door> doors;
    private final List<Stairs> stairs;
    private final List<Opening> openings;
    private final List<Marker> markers;

    /** The yard and walls of a place of several buildings, and the buildings' outer walls. */
    private final Optional<Grounds> grounds;

    private Map<Pos, List<Marker>> furniture;

    private final WalkGrid grid;
    private final List<Gate> gates = new ArrayList<>();
    private final List<Problem> problems = new ArrayList<>();
    private final List<Integer> starts = new ArrayList<>();

    private Walkthrough(
            RoomMap map,
            List<Room> rooms,
            List<Door> doors,
            List<Stairs> stairs,
            List<Opening> openings,
            List<Marker> markers,
            Optional<Grounds> grounds) {
        this.map = map;
        this.rooms = rooms;
        this.doors = doors;
        this.stairs = stairs;
        this.openings = openings;
        this.markers = markers;
        this.grounds = grounds;
        this.grid = grid();
    }

    public static Report walk(Plan plan) {
        return walk(
                plan.map(),
                plan.rooms(),
                plan.doors(),
                plan.stairs(),
                plan.openings(),
                plan.markers(),
                plan.grounds());
    }

    static Report walk(
            RoomMap map,
            List<Room> rooms,
            List<Door> doors,
            List<Stairs> stairs,
            List<Opening> openings,
            List<Marker> markers,
            Optional<Grounds> grounds) {
        return new Walkthrough(map, rooms, doors, stairs, openings, markers, grounds).walk();
    }

    private Report walk() {
        if (rooms.isEmpty()) {
            return new Report(List.of(), List.of());
        }
        draw();
        lockDoors();
        for (Opening opening : openings) {
            if (opening.kind().equals("doorway")) {
                Pos at = outer(opening);
                int spot = grid.spot(at.x(), at.y(), at.z());
                if (spot >= 0 && grid.fits(at.x(), at.y(), at.z())) {
                    starts.add(spot);
                } else {
                    add("the way in is shut", at);
                }
            }
        }
        if (starts.isEmpty()) {
            if (problems.isEmpty()) {
                add("there is no way in", rooms.get(0).box().from());
            }
            return new Report(List.copyOf(problems), List.of());
        }
        blockedFronts();
        BitSet honest = explore(false);
        BitSet thorough = explore(true);
        requiredRooms(honest, thorough);
        chestsAndMobs(thorough);
        traps();
        List<Marker> beside = new ArrayList<>();
        for (Marker marker : markers) {
            if (marker.kind() == Marker.Kind.FURNITURE && beside(thorough, marker.pos())) {
                beside.add(marker);
            }
        }
        return new Report(List.copyOf(problems), beside);
    }

    // The blocks.

    private WalkGrid grid() {
        List<Box> boxes = new ArrayList<>();
        rooms.forEach(room -> boxes.add(room.box()));
        doors.forEach(door -> {
            boxes.add(door.box());
            boxes.addAll(door.passage());
        });
        stairs.forEach(flight -> boxes.add(flight.box()));
        openings.forEach(opening -> boxes.add(opening.box()));
        markers.forEach(marker -> boxes.add(new Box(marker.pos(), 1, 1, 1)));
        grounds.ifPresent(all -> all.open().forEach(open -> boxes.add(open.box())));
        int[] low = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE};
        int[] high = {Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
        for (Box box : boxes) {
            Pos from = box.from();
            int[] first = {from.x(), from.y(), from.z()};
            int[] size = {box.width(), box.height(), box.length()};
            for (int i = 0; i < 3; i++) {
                low[i] = Math.min(low[i], first[i] - 2);
                high[i] = Math.max(high[i], first[i] + size[i] + 1);
            }
        }
        if (boxes.isEmpty()) {
            return new WalkGrid(new Pos(0, 0, 0), new Pos(0, 0, 0));
        }
        return new WalkGrid(new Pos(low[0], low[1], low[2]), new Pos(high[0], high[1], high[2]));
    }

    /** The open ground, and what stands in it, which the rooms are then cut out of. */
    private void drawGrounds(Grounds all) {
        for (Grounds.Open open : all.open()) {
            if (!open.kind().equals(Grounds.YARD)) {
                continue;
            }
            Box box = open.box();
            for (int z = box.from().z(); z < box.from().z() + box.length(); z++) {
                for (int x = box.from().x(); x < box.from().x() + box.width(); x++) {
                    int feet = open.feetAt(x, z);
                    for (int y = feet; y < feet + Grounds.HEADROOM; y++) {
                        grid.set(x, y, z, WalkGrid.AIR);
                    }
                }
            }
        }
        all.walls().forEach(wall -> grid.fill(wall, WalkGrid.SOLID));
        all.parts().forEach(part -> grid.fill(part.box(), WalkGrid.SOLID));
        for (Grounds.Open open : all.open()) {
            if (!open.kind().equals(Grounds.YARD)) {
                grid.fill(open.box(), WalkGrid.AIR);
            }
        }
    }

    private void draw() {
        grounds.ifPresent(this::drawGrounds);
        rooms.forEach(room -> grid.fill(room.box(), WalkGrid.AIR));
        rooms.forEach(this::cut);
        for (Door door : doors) {
            grid.fill(door.box(), WalkGrid.AIR);
            door.passage().forEach(box -> grid.fill(box, WalkGrid.AIR));
        }
        for (Opening opening : openings) {
            if (!opening.kind().equals("window")) {
                grid.fill(opening.box(), WalkGrid.AIR);
            }
        }
        // The space of all flights first, so that no flight takes away another's steps.
        stairs.forEach(this::openStairs);
        stairs.forEach(this::buildStairs);
        for (Marker marker : markers) {
            Pos pos = marker.pos();
            if (marker.kind() == Marker.Kind.LOOT) {
                grid.set(pos.x(), pos.y(), pos.z(), WalkGrid.SOLID);
            } else if (marker.kind() == Marker.Kind.FURNITURE) {
                byte cell =
                        switch (marker.id()) {
                            case "slop_poi:fence" -> WalkGrid.TALL;
                            case "slop_poi:water" -> WalkGrid.WATER;
                            case "slop_poi:lava" -> WalkGrid.LAVA;
                            default -> WalkGrid.SOLID;
                        };
                grid.set(pos.x(), pos.y(), pos.z(), cell);
            }
        }
    }

    /** What the form of a room leaves shut. */
    private void cut(Room room) {
        if (room.open().isEmpty()) {
            return;
        }
        Box box = room.box();
        Pos from = box.from();
        for (int x = from.x(); x < from.x() + box.width(); x++) {
            for (int z = from.z(); z < from.z() + box.length(); z++) {
                for (int y = from.y() + room.open(x, z); y < from.y() + box.height(); y++) {
                    grid.set(x, y, z, WalkGrid.SOLID);
                }
            }
        }
    }

    private static int climb(Stairs flight) {
        return flight.box().height() - (flight.kind().equals(Stairs.LADDER) ? 2 : 3);
    }

    /** The block under step {@code n} of a straight flight, counted from 0 at the bottom. */
    private static Pos step(Stairs flight, int n) {
        Box box = flight.box();
        Pos from = box.from();
        return switch (flight.facing()) {
            case WEST -> new Pos(from.x() + n, from.y() + n, from.z());
            case EAST -> new Pos(from.x() + box.width() - 1 - n, from.y() + n, from.z());
            case NORTH -> new Pos(from.x(), from.y() + n, from.z() + n);
            case SOUTH -> new Pos(from.x(), from.y() + n, from.z() + box.length() - 1 - n);
        };
    }

    /** The whole width of a straight flight, from the block on its first side. */
    private static List<Pos> across(Stairs flight, Pos first) {
        boolean alongX = flight.facing() == Facing.WEST || flight.facing() == Facing.EAST;
        int wide = alongX ? flight.box().length() : flight.box().width();
        List<Pos> all = new ArrayList<>();
        for (int i = 0; i < wide; i++) {
            all.add(new Pos(first.x() + (alongX ? 0 : i), first.y(), first.z() + (alongX ? i : 0)));
        }
        return all;
    }

    private void openStairs(Stairs flight) {
        Box box = flight.box();
        Pos from = box.from();
        switch (flight.kind()) {
            case Stairs.STRAIGHT -> {
                for (int n = 0; n < climb(flight); n++) {
                    Pos step = step(flight, n);
                    for (Pos part : across(flight, step)) {
                        for (int above = 1; above <= 3; above++) {
                            grid.set(part.x(), part.y() + above, part.z(), WalkGrid.AIR);
                        }
                    }
                }
            }
            case Stairs.SPIRAL -> {
                for (int y = from.y(); y < from.y() + box.height(); y++) {
                    for (int z = from.z(); z < from.z() + 3; z++) {
                        for (int x = from.x(); x < from.x() + 3; x++) {
                            if (y <= from.y() + climb(flight)) {
                                grid.set(x, y, z, WalkGrid.SPIRAL);
                            } else if (grid.at(x, y, z) != WalkGrid.SPIRAL) {
                                grid.set(x, y, z, WalkGrid.AIR);
                            }
                        }
                    }
                }
            }
            default -> grid.fill(box, WalkGrid.AIR);
        }
    }

    private void buildStairs(Stairs flight) {
        Pos from = flight.box().from();
        for (int n = 0; n < climb(flight); n++) {
            switch (flight.kind()) {
                case Stairs.STRAIGHT -> {
                    for (Pos step : across(flight, step(flight, n))) {
                        grid.set(step.x(), step.y(), step.z(), WalkGrid.STEP);
                    }
                }
                case Stairs.SPIRAL ->
                        grid.set(from.x() + 1, from.y() + n, from.z() + 1, WalkGrid.SOLID);
                default -> {
                    Pos post = beside(from, flight.facing(), -1);
                    grid.set(post.x(), from.y() + n, post.z(), WalkGrid.SOLID);
                    grid.set(from.x(), from.y() + n, from.z(), WalkGrid.LADDER);
                }
            }
        }
    }

    private static Pos beside(Pos pos, Facing side, int blocks) {
        int x = side == Facing.EAST ? 1 : side == Facing.WEST ? -1 : 0;
        int z = side == Facing.SOUTH ? 1 : side == Facing.NORTH ? -1 : 0;
        return new Pos(pos.x() + x * blocks, pos.y(), pos.z() + z * blocks);
    }

    /** The middle of the outermost blocks of the way in. */
    private static Pos outer(Opening opening) {
        Box box = opening.box();
        Pos from = box.from();
        int x = from.x() + box.width() / 2;
        int z = from.z() + box.length() / 2;
        return switch (opening.facing()) {
            case NORTH -> new Pos(x, from.y(), from.z());
            case SOUTH -> new Pos(x, from.y(), from.z() + box.length() - 1);
            case WEST -> new Pos(from.x(), from.y(), z);
            case EAST -> new Pos(from.x() + box.width() - 1, from.y(), z);
        };
    }

    // Locks.

    private void lockDoors() {
        for (Door door : doors) {
            gate(door.from(), door.to(), door.mark(), blocks(door.box()));
        }
        for (Stairs flight : stairs) {
            Box a = room(flight.from()).box();
            Box b = room(flight.to()).box();
            Box lower = a.from().y() < b.from().y() ? a : b;
            Box upper = lower == a ? b : a;
            List<Pos> between = new ArrayList<>(blocks(flight.box()));
            between.removeIf(pos ->
                    pos.y() < lower.from().y() + lower.height() || pos.y() >= upper.from().y());
            gate(flight.from(), flight.to(), flight.mark(), between);
        }
    }

    private void gate(int from, int to, RoomMap.Mark mark, List<Pos> blocks) {
        if (mark == RoomMap.Mark.OPEN) {
            return;
        }
        int key = -1;
        if (mark == RoomMap.Mark.SHORTCUT) {
            key = from;
        } else if (mark == RoomMap.Mark.LOCKED) {
            for (RoomMap.Connection connection : map.connections()) {
                if (connection.from() == from && connection.to() == to) {
                    key = connection.key().orElse(-1);
                }
            }
            if (key < 0 && !blocks.isEmpty()) {
                add(
                        "the lock from " + name(from) + " to " + name(to) + " has no key",
                        blocks.get(0));
            }
        }
        gates.add(new Gate(mark, blocks, key, from, to));
    }

    private static List<Pos> blocks(Box box) {
        Pos from = box.from();
        List<Pos> blocks = new ArrayList<>();
        for (int y = from.y(); y < from.y() + box.height(); y++) {
            for (int z = from.z(); z < from.z() + box.length(); z++) {
                for (int x = from.x(); x < from.x() + box.width(); x++) {
                    blocks.add(new Pos(x, y, z));
                }
            }
        }
        return blocks;
    }

    /** Shuts what can't be opened with these keys. A curious player finds the hidden ways. */
    private void shut(BitSet keys, boolean curious) {
        grid.unlock();
        for (Gate gate : gates) {
            boolean open =
                    gate.mark() == RoomMap.Mark.SECRET
                            ? curious
                            : gate.key() >= 0 && keys.get(gate.key());
            if (!open) {
                for (Pos pos : gate.blocks()) {
                    int spot = grid.spot(pos.x(), pos.y(), pos.z());
                    if (spot >= 0) {
                        grid.lock(spot);
                    }
                }
            }
        }
    }

    // Walking.

    /** All spots reached from the way in without getting hurt, with the keys found on the way. */
    private BitSet explore(boolean curious) {
        BitSet keys = new BitSet();
        while (true) {
            shut(keys, curious);
            BitSet reached = flood(false, null);
            BitSet found = keys(reached);
            found.andNot(keys);
            if (found.isEmpty()) {
                return reached;
            }
            keys.or(found);
        }
    }

    /** The key spots in reach. */
    private BitSet keys(BitSet reached) {
        BitSet keys = new BitSet();
        for (Gate gate : gates) {
            if (gate.key() >= 0 && !floor(reached, gate.key()).isEmpty()) {
                keys.set(gate.key());
            }
        }
        return keys;
    }

    /**
     * @param anyFall whether falls that hurt are taken too
     * @param back where to note which spots lead to which, or null
     */
    private BitSet flood(boolean anyFall, Ways back) {
        BitSet reached = new BitSet(grid.size());
        int[] open = new int[grid.size()];
        int[] count = {0};
        for (int start : starts) {
            if (!reached.get(start)) {
                reached.set(start);
                open[count[0]++] = start;
            }
        }
        for (int next = 0; next < count[0]; next++) {
            int from = open[next];
            grid.moves(
                    from,
                    (to, hurts) -> {
                        if (hurts && !anyFall) {
                            return;
                        }
                        if (back != null) {
                            back.add(from, to);
                        }
                        if (!reached.get(to)) {
                            reached.set(to);
                            open[count[0]++] = to;
                        }
                    });
        }
        return reached;
    }

    /** The reached spots on the floor of a room. */
    private List<Integer> floor(BitSet reached, int spot) {
        Box box = room(spot).box();
        List<Integer> floor = new ArrayList<>();
        Optional<Grounds.Open> open =
                grounds.flatMap(
                        all -> all.open().stream().filter(one -> one.spot() == spot).findFirst());
        for (int z = box.from().z(); z < box.from().z() + box.length(); z++) {
            for (int x = box.from().x(); x < box.from().x() + box.width(); x++) {
                int y = open.isEmpty() ? box.from().y() : open.get().feetAt(x, z);
                int at = grid.spot(x, y, z);
                if (at >= 0 && reached.get(at)) {
                    floor.add(at);
                }
            }
        }
        return floor;
    }

    /**
     * No spot a player can get to, by whatever fall, is one that can't be left: neither by the one
     * who finds the hidden ways nor by the one who doesn't.
     */
    private void traps() {
        BitSet told = new BitSet(grid.size());
        traps(true, told);
        traps(false, told);
    }

    /**
     * @param told the spots that were reported already
     */
    private void traps(boolean curious, BitSet told) {
        BitSet keys = new BitSet();
        while (true) {
            shut(keys, curious);
            Ways back = new Ways(grid.size());
            BitSet reached = flood(true, back);
            BitSet found = keys(reached);
            found.andNot(keys);
            // Fine are the spots that lead out, or on to a key that is still to be found.
            BitSet fine = new BitSet(grid.size());
            List<Integer> ends = new ArrayList<>(starts);
            found.stream().forEach(key -> ends.addAll(floor(reached, key)));
            back.spread(ends, fine);
            BitSet stuck = (BitSet) reached.clone();
            stuck.andNot(fine);
            if (!stuck.isEmpty()) {
                if (!stuck.intersects(told)) {
                    add("a player can get in and not out again", grid.pos(stuck.nextSetBit(0)));
                }
                told.or(stuck);
                return;
            }
            if (found.isEmpty()) {
                return;
            }
            keys.or(found);
        }
    }

    /** The moves of a flood, to be gone through backwards. */
    private static final class Ways {
        /** For every spot the last move to it, counted from 1, or 0. */
        private final int[] last;

        private int[] from = new int[1024];
        private int[] earlier = new int[1024];
        private int count;

        Ways(int spots) {
            last = new int[spots];
        }

        void add(int start, int end) {
            if (++count == from.length) {
                from = Arrays.copyOf(from, count * 2);
                earlier = Arrays.copyOf(earlier, count * 2);
            }
            from[count] = start;
            earlier[count] = last[end];
            last[end] = count;
        }

        /** Marks the ends and all spots from which one of them can be reached. */
        void spread(List<Integer> ends, BitSet marked) {
            int[] open = new int[last.length];
            int length = 0;
            for (int end : ends) {
                if (!marked.get(end)) {
                    marked.set(end);
                    open[length++] = end;
                }
            }
            for (int next = 0; next < length; next++) {
                for (int move = last[open[next]]; move > 0; move = earlier[move]) {
                    if (!marked.get(from[move])) {
                        marked.set(from[move]);
                        open[length++] = from[move];
                    }
                }
            }
        }
    }

    // What has to hold.

    private void requiredRooms(BitSet honest, BitSet thorough) {
        // The rooms that the map itself only reaches through a hidden way.
        BitSet plain = new BitSet();
        plain.set(map.entrance());
        for (boolean more = true; more; ) {
            more = false;
            for (RoomMap.Connection connection : map.connections()) {
                if (connection.mark() != RoomMap.Mark.SECRET
                        && plain.get(connection.from()) != plain.get(connection.to())) {
                    plain.set(connection.from());
                    plain.set(connection.to());
                    more = true;
                }
            }
        }
        if (!plain.get(map.goal())) {
            add(
                    "the only way to the goal, " + name(map.goal()) + ", is hidden",
                    room(map.goal()).box().from());
        }
        for (Room room : rooms) {
            int spot = room.spot();
            if (floor(plain.get(spot) ? honest : thorough, spot).isEmpty()) {
                String what = spot == map.goal() ? "the goal, " : "";
                add(what + name(spot) + " can't be reached", room.box().from());
            }
        }
        for (Grounds.Open open : grounds.map(Grounds::open).orElse(List.of())) {
            if (floor(thorough, open.spot()).isEmpty()) {
                add(name(open.spot()) + " can't be reached", open.box().from());
            }
        }
    }

    private void chestsAndMobs(BitSet reached) {
        shut(new BitSet(), true);
        for (Marker marker : markers) {
            Pos pos = marker.pos();
            // Nobody has to touch a trial spawner: coming into the room is enough.
            if (marker.kind() == Marker.Kind.LOOT && marker.id().startsWith(Trial.SPAWNER)) {
                continue;
            }
            if (marker.kind() == Marker.Kind.LOOT
                    || marker.kind() == Marker.Kind.KEY && marker.id().equals(Lock.FRAME)) {
                // A barrel in the second row is opened from the floor too.
                boolean there = beside(reached, pos);
                for (int down = 1; down <= 2 && !there && !marker.lid(); down++) {
                    there = beside(reached, new Pos(pos.x(), pos.y() - down, pos.z()));
                }
                if (!there) {
                    add(
                            marker.kind() == Marker.Kind.KEY
                                    ? "the key can't be reached"
                                    : "a chest can't be reached",
                            pos);
                }
            } else if ((marker.kind() == Marker.Kind.MOB
                            || marker.kind() == Marker.Kind.BOSS
                            || marker.kind() == Marker.Kind.POST
                            || marker.kind() == Marker.Kind.CAPTIVE)
                    && !grid.fits(pos.x(), pos.y(), pos.z())) {
                add("no room for " + marker.id(), pos);
            }
        }
    }

    private boolean beside(BitSet reached, Pos pos) {
        for (Facing side : Facing.values()) {
            Pos at = beside(pos, side, 1);
            int spot = grid.spot(at.x(), at.y(), at.z());
            if (spot >= 0 && reached.get(spot)) {
                return true;
            }
        }
        return false;
    }

    /** Furniture right before a doorway, a chest or an end of stairs, or in them. */
    private void blockedFronts() {
        for (Door door : doors) {
            doorway(
                    door.box(),
                    door.facing(),
                    "the door from " + name(door.from()) + " to " + name(door.to()));
        }
        for (Opening opening : openings) {
            if (opening.kind().equals("doorway")) {
                doorway(opening.box(), opening.facing(), "the way in");
            }
        }
        for (Stairs flight : stairs) {
            String where = "the stairs from " + name(flight.from()) + " to " + name(flight.to());
            for (Pos pos : blocks(flight.box())) {
                // Above the steps and the ladder, and on them.
                if (flight.kind().equals(Stairs.STRAIGHT) && !above(flight, pos)) {
                    continue;
                }
                inTheWay(pos, "furniture in " + where);
            }
            Pos from = flight.box().from();
            if (flight.kind().equals(Stairs.STRAIGHT)) {
                for (Pos first : across(flight, step(flight, 0))) {
                    inTheWay(beside(first, flight.facing(), 1), "furniture before " + where);
                }
                for (Pos last : across(flight, step(flight, climb(flight) - 1))) {
                    Pos end = beside(last, flight.facing(), -1);
                    inTheWay(new Pos(end.x(), end.y() + 1, end.z()), "furniture after " + where);
                }
            } else if (flight.kind().equals(Stairs.LADDER)) {
                Pos front = beside(from, flight.facing(), 1);
                inTheWay(front, "furniture before " + where);
            }
        }
        for (Marker chest : markers) {
            if (chest.lid()) {
                inTheWay(beside(chest.pos(), chest.facing(), 1), "furniture before a chest");
                Pos pos = chest.pos();
                inTheWay(new Pos(pos.x(), pos.y() + 1, pos.z()), "furniture on a chest");
            }
        }
    }

    private static boolean above(Stairs flight, Pos pos) {
        for (int n = 0; n < climb(flight); n++) {
            for (Pos step : across(flight, step(flight, n))) {
                if (step.x() == pos.x() && step.z() == pos.z()) {
                    return pos.y() >= step.y() && pos.y() <= step.y() + 2;
                }
            }
        }
        return false;
    }

    private void doorway(Box box, Facing facing, String name) {
        boolean alongZ = facing == Facing.NORTH || facing == Facing.SOUTH;
        Pos from = box.from();
        int across = alongZ ? box.width() : box.length();
        int deep = alongZ ? box.length() : box.width();
        for (int y = from.y(); y < from.y() + 2; y++) {
            for (int i = 0; i < across; i++) {
                for (int d = -1; d <= deep; d++) {
                    Pos pos =
                            alongZ
                                    ? new Pos(from.x() + i, y, from.z() + d)
                                    : new Pos(from.x() + d, y, from.z() + i);
                    inTheWay(pos, "furniture before " + name);
                }
            }
        }
    }

    /** By where it stands. */
    private Map<Pos, List<Marker>> furniture() {
        if (furniture == null) {
            furniture = new HashMap<>();
            for (Marker marker : markers) {
                if (marker.kind() == Marker.Kind.FURNITURE) {
                    furniture.computeIfAbsent(marker.pos(), pos -> new ArrayList<>()).add(marker);
                }
            }
        }
        return furniture;
    }

    private void inTheWay(Pos pos, String what) {
        for (Marker marker : furniture().getOrDefault(pos, List.of())) {
            problems.add(new Problem(what, pos, Optional.of(marker)));
        }
    }

    private Room room(int spot) {
        for (Room room : rooms) {
            if (room.spot() == spot) {
                return room;
            }
        }
        for (Grounds.Open open : grounds.map(Grounds::open).orElse(List.of())) {
            if (open.spot() == spot) {
                return new Room(spot, open.box(), 0, List.of());
            }
        }
        throw new IllegalArgumentException("There is no room for spot " + spot);
    }

    private String name(int spot) {
        String type =
                map.spots().stream()
                        .filter(s -> s.id() == spot)
                        .findFirst()
                        .flatMap(RoomMap.Spot::room)
                        .map(room -> " (" + room + ")")
                        .orElse("");
        return "spot " + spot + type;
    }

    private void add(String what, Pos at) {
        problems.add(new Problem(what, at, Optional.empty()));
    }
}
