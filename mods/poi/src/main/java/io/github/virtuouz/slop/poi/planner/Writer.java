package io.github.virtuouz.slop.poi.planner;

import io.github.virtuouz.slop.poi.planner.data.Place;
import io.github.virtuouz.slop.poi.planner.data.Size;
import io.github.virtuouz.slop.poi.planner.plan.Box;
import io.github.virtuouz.slop.poi.planner.plan.Door;
import io.github.virtuouz.slop.poi.planner.plan.Facing;
import io.github.virtuouz.slop.poi.planner.plan.Marker;
import io.github.virtuouz.slop.poi.planner.plan.Opening;
import io.github.virtuouz.slop.poi.planner.plan.Pos;
import io.github.virtuouz.slop.poi.planner.plan.Room;
import io.github.virtuouz.slop.poi.planner.plan.RoomMap;
import io.github.virtuouz.slop.poi.planner.plan.Stairs;
import io.github.virtuouz.slop.poi.planner.plan.Volume;
import java.util.ArrayList;
import java.util.List;

/** Turns a finished {@link Draft} into the volumes, rooms, doors, stairs and openings of a plan. */
final class Writer {
    /** Modules of ground, times floors, that a tower of its own has to leave free. */
    private static final int WORTH_A_TOWER = 30;

    private final StepContext context;
    private final RoomMap map;
    private final Draft draft;
    private final LayoutRules rules;
    private final Levels levels;
    private final int[] headroom;
    private final int[] base;
    private final Size[] size;
    private final int height;

    /** Whether the building fills its ground plan and every storey is as high as the others. */
    private final boolean filled;

    /** A part of the building: its ground plan, and the lowest and highest storey it has. */
    private record Part(Draft.Rect area, int bottom, int top) {
        boolean has(int level, Draft.Rect rect) {
            return level >= bottom && level <= top && area.covers(rect);
        }
    }

    /** The parts of the building, cut back to what is used. The first is the one that is raised. */
    private final List<Part> parts = new ArrayList<>();

    private final int[] roomHeight;
    private int offsetX;
    private int offsetZ;

    Writer(
            StepContext context,
            RoomMap map,
            Draft draft,
            LayoutRules rules,
            Levels levels,
            int[] headroom,
            int[] base,
            Size[] size,
            int height,
            boolean filled) {
        this.context = context;
        this.map = map;
        this.draft = draft;
        this.rules = rules;
        this.levels = levels;
        this.headroom = headroom;
        this.base = base;
        this.size = size;
        this.height = height;
        this.filled = filled;
        roomHeight = new int[map.spots().size()];
    }

    private int floor(int spot) {
        return draft.want[spot].floor();
    }

    /** Writes the parts of the plan, unless a room turned out to break one of its rules. */
    boolean write() {
        trim();
        shift();
        heights();
        List<Room> rooms = rooms();
        List<Volume> volumes = volumes();
        List<Door> doors = doors();
        List<Marker> lamps = new ArrayList<>();
        if (draft.underground && context.recipe().poi().galleries()) {
            doors = galleries(doors, lamps);
        }
        List<Stairs> stairs = stairs();
        // A door can be shut, a flight of stairs can't.
        boolean shut =
                context.recipe().styles().get(context.get(Key.THEME).style()).doors().isPresent();
        if (shut && stairs.stream().anyMatch(flight -> flight.mark() != RoomMap.Mark.OPEN)) {
            return false;
        }
        if (context.recipe().poi().snug()) {
            List<Integer> widest = new ArrayList<>();
            for (Room room : rooms) {
                Size of = size[room.spot()];
                widest.add(Math.min(of.width().max(), of.length().max()));
            }
            rooms = Snug.of(volumes, rooms, widest, doors, stairs, List.of(entrance()));
            if (Hollow.largest(volumes, rooms, doors, stairs) >= Hollow.SEEN) {
                return false;
            }
        }
        if (!keepsRules(rooms)) {
            return false;
        }
        context.put(Key.VOLUMES, volumes);
        context.put(Key.ROOMS, rooms);
        context.put(Key.DOORS, doors);
        context.put(Key.STAIRS, stairs);
        List<Opening> openings = new ArrayList<>(List.of(entrance()));
        if (draft.underground && context.recipe().poi().wayOut()) {
            Opening out = wayOut(rooms, doors, stairs, openings.get(0));
            if (out == null) {
                return false;
            }
            openings.add(out);
        }
        context.put(Key.OPENINGS, List.copyOf(openings));
        // Nothing is put into the rooms yet; steps that do come after the layout.
        context.put(Key.MARKERS, List.copyOf(lamps));
        return true;
    }

    /** Every rule again, with the real sizes and walls. */
    private boolean keepsRules(List<Room> rooms) {
        int most =
                rooms.stream()
                        .mapToInt(room -> room.box().width() * room.box().length())
                        .max()
                        .orElse(0);
        return rooms.stream()
                .allMatch(room ->
                        rules.onFloor(
                                        room.spot(),
                                        room.floor(),
                                        top(room, rooms),
                                        bottom(room, rooms))
                                && rules.allows(
                                        room.spot(),
                                        new Place.Space(
                                                room.box().width(),
                                                room.box().length(),
                                                room.box().height(),
                                                room.floor(),
                                                !room.outer().isEmpty(),
                                                room.box().width() * room.box().length() >= most,
                                                top(room, rooms),
                                                bottom(room, rooms))));
    }

    /** Whether no room begins above this one's ceiling. */
    static boolean top(Room room, List<Room> rooms) {
        int ceiling = room.box().from().y() + room.box().height();
        return rooms.stream().noneMatch(other -> other.box().from().y() >= ceiling);
    }

    /** Whether no room begins lower. */
    static boolean bottom(Room room, List<Room> rooms) {
        int floor = room.box().from().y();
        return rooms.stream().noneMatch(other -> other.box().from().y() < floor);
    }

    /** Every module of a floor that a room or corridor uses. */
    private List<Draft.Rect> used(int floor) {
        List<Draft.Rect> used = new ArrayList<>();
        for (int spot = 0; spot < draft.placed.length; spot++) {
            if (floor(spot) == floor) {
                used.add(draft.placed[spot].rect);
            }
        }
        for (int i = 0; i < draft.corridors.size(); i++) {
            if (draft.corridors.get(i) != null && floor(map.connections().get(i).from()) == floor) {
                for (int module : draft.corridors.get(i)) {
                    int x = module % draft.width;
                    int z = module / draft.width;
                    used.add(new Draft.Rect(x, z, x + 1, z + 1));
                }
            }
        }
        return used;
    }

    /** Cuts the building back to what is in it, keeping the walls between its parts. */
    private void trim() {
        if (draft.underground) {
            return;
        }
        if (filled) {
            Draft.Rect all = new Draft.Rect(0, 0, draft.width, draft.length);
            parts.add(new Part(all, 0, levels.highest()));
            return;
        }
        List<Draft.Frame> planned = new ArrayList<>();
        for (List<Draft.Frame> floor : draft.frames) {
            if (floor != null) {
                for (Draft.Frame frame : floor) {
                    if (!planned.contains(frame)) {
                        planned.add(frame);
                    }
                }
            }
        }
        if (planned.isEmpty()) {
            return;
        }
        planned.sort(java.util.Comparator.comparingInt(frame -> -area(frame.area())));
        Draft.Rect main = planned.get(0).area();
        List<Draft.Frame> built =
                planned.stream().filter(frame -> usedIn(frame.area()) != null).toList();
        for (Draft.Frame frame : built) {
            Draft.Rect area = frame.area();
            Draft.Rect used = usedIn(area);
            int x0 = used.x0();
            int z0 = used.z0();
            int x1 = used.x1();
            int z1 = used.z1();
            // A side building stays against the large part, which stays as wide as it is there.
            boolean large = area.equals(main);
            for (Draft.Frame other : built) {
                Draft.Rect next = other.area();
                if (large != next.equals(main)) {
                    Draft.Rect to = large ? next : main;
                    x0 = to.x1() == area.x0() ? area.x0() : x0;
                    x1 = to.x0() == area.x1() ? area.x1() : x1;
                    z0 = to.z1() == area.z0() ? area.z0() : z0;
                    z1 = to.z0() == area.z1() ? area.z1() : z1;
                }
            }
            parts.add(new Part(new Draft.Rect(x0, z0, x1, z1), 0, frame.top()));
        }
        raise();
    }

    /** What of an area is used on any floor of the building, or null. */
    private Draft.Rect usedIn(Draft.Rect area) {
        Draft.Rect found = null;
        for (int floor = 0; floor < draft.frames.length; floor++) {
            if (draft.frames[floor] != null) {
                found = join(found, usedIn(area, floor));
            }
        }
        return found;
    }

    private Draft.Rect usedIn(Draft.Rect area, int floor) {
        Draft.Rect found = null;
        for (Draft.Rect rect : used(floor)) {
            if (rect.meets(area)) {
                found =
                        join(
                                found,
                                new Draft.Rect(
                                        Math.max(area.x0(), rect.x0()),
                                        Math.max(area.z0(), rect.z0()),
                                        Math.min(area.x1(), rect.x1()),
                                        Math.min(area.z1(), rect.z1())));
            }
        }
        return found;
    }

    private static Draft.Rect join(Draft.Rect a, Draft.Rect b) {
        if (a == null || b == null) {
            return a == null ? b : a;
        }
        return new Draft.Rect(
                Math.min(a.x0(), b.x0()),
                Math.min(a.z0(), b.z0()),
                Math.max(a.x1(), b.x1()),
                Math.max(a.z1(), b.z1()));
    }

    /**
     * Where the upper floors of the large part need much less ground than the lower ones, they
     * become a tower of their own on top of them.
     */
    private void raise() {
        if (parts.isEmpty() || parts.size() > 2) {
            return;
        }
        Part large = parts.get(0);
        int ground = -levels.lowest();
        int from = 0;
        Draft.Rect slim = null;
        int saved = WORTH_A_TOWER;
        for (int level = 1; level <= large.top(); level++) {
            Draft.Rect above = null;
            for (int floor = ground + level; floor <= ground + large.top(); floor++) {
                above = join(above, usedIn(large.area(), floor));
            }
            if (above == null || 3 * area(above) > 2 * area(large.area())) {
                continue;
            }
            int saves = (area(large.area()) - area(above)) * (large.top() - level + 1);
            if (saves >= saved) {
                saved = saves;
                from = level;
                slim = above;
            }
        }
        if (slim != null) {
            parts.set(0, new Part(slim, from, large.top()));
            parts.add(1, new Part(large.area(), 0, from - 1));
        }
    }

    private static int area(Draft.Rect rect) {
        return (rect.x1() - rect.x0()) * (rect.z1() - rect.z0());
    }

    /**
     * Moves the place to the middle of the site. Below ground it stands against the side the way in
     * faces, so that a way up can meet its door.
     */
    private void shift() {
        List<Draft.Rect> all = new ArrayList<>();
        parts.forEach(part -> all.add(part.area()));
        for (int floor = 0; floor < headroom.length; floor++) {
            all.addAll(used(floor));
        }
        int x0 = 2 * all.stream().mapToInt(Draft.Rect::x0).min().orElse(0);
        int z0 = 2 * all.stream().mapToInt(Draft.Rect::z0).min().orElse(0);
        int x1 = 2 * all.stream().mapToInt(Draft.Rect::x1).max().orElse(0);
        int z1 = 2 * all.stream().mapToInt(Draft.Rect::z1).max().orElse(0);
        Site site = context.site();
        offsetX = (site.width() - (x1 - x0 + 1)) / 2 - x0;
        offsetZ = (site.length() - (z1 - z0 + 1)) / 2 - z0;
        if (parts.isEmpty()) {
            switch (site.entrance()) {
                case NORTH -> offsetZ = -z0;
                case SOUTH -> offsetZ = site.length() - 1 - z1;
                case WEST -> offsetX = -x0;
                case EAST -> offsetX = site.width() - 1 - x1;
            }
        }
    }

    /** The part of the building a room is in, or null below ground. */
    private Part partOf(int spot) {
        if (draft.underground || draft.frames[floor(spot)] == null) {
            return null;
        }
        for (Part part : parts) {
            if (part.has(levels.of()[spot], draft.placed[spot].rect)) {
                return part;
            }
        }
        return null;
    }

    private void heights() {
        for (int spot = 0; spot < roomHeight.length; spot++) {
            roomHeight[spot] =
                    filled
                            ? draft.high(spot)
                            : Math.min(headroom[floor(spot)], size[spot].height().max());
        }
        if (parts.size() < 2) {
            return;
        }
        // The large part rises over the side buildings: its top rooms take what height they may.
        int top = headroom.length - 1;
        int bottom = 0;
        for (int floor = 0; floor < top; floor++) {
            bottom += headroom[floor] + 1;
        }
        for (int spot = 0; spot < roomHeight.length; spot++) {
            if (floor(spot) == top && partOf(spot) == parts.get(0)) {
                int most = Math.min(LayoutStep.HIGHEST_ROOM, height - bottom - 1);
                roomHeight[spot] =
                        Math.max(
                                roomHeight[spot],
                                Math.min(
                                        most,
                                        Math.min(size[spot].height().max(), headroom[top] + 2)));
            }
        }
    }

    private Box box(int x, int y, int z, int width, int high, int length) {
        return new Box(new Pos(x + offsetX, y, z + offsetZ), width, high, length);
    }

    /** The largest first: it is the dominant one, and the others are its side buildings. */
    private List<Volume> volumes() {
        List<Box> boxes = new ArrayList<>();
        for (Part part : parts) {
            int y = part.bottom() == 0 ? 0 : base[part.bottom() - levels.lowest()];
            int roof = 0;
            for (int spot = 0; spot < roomHeight.length; spot++) {
                if (partOf(spot) == part) {
                    roof = Math.max(roof, base[floor(spot)] + roomHeight[spot] + 1);
                }
            }
            // What a tower stands on reaches up to the tower's floor.
            for (Part other : parts) {
                if (other.bottom() == part.top() + 1) {
                    roof = base[other.bottom() - levels.lowest()];
                }
            }
            if (roof > 0) {
                Draft.Rect area = part.area();
                int wide = 2 * (area.x1() - area.x0()) + 1;
                int deep = 2 * (area.z1() - area.z0()) + 1;
                boxes.add(box(2 * area.x0(), y, 2 * area.z0(), wide, roof - y + 1, deep));
            }
        }
        boxes.sort(
                java.util.Comparator.comparingInt(
                        box -> -box.width() * box.height() * box.length()));
        List<Volume> volumes = new ArrayList<>();
        for (Box box : boxes) {
            String kind =
                    !volumes.isEmpty()
                            ? "side_building"
                            : box.height() > Math.max(box.width(), box.length()) ? "tower" : "hall";
            volumes.add(new Volume(kind, box));
        }
        return List.copyOf(volumes);
    }

    private List<Room> rooms() {
        List<Room> rooms = new ArrayList<>();
        for (int spot = 0; spot < roomHeight.length; spot++) {
            Draft.Placed room = draft.placed[spot];
            rooms.add(
                    new Room(
                            spot,
                            box(
                                    room.bx0(),
                                    base[floor(spot)] + 1,
                                    room.bz0(),
                                    room.width,
                                    roomHeight[spot],
                                    room.length),
                            levels.of()[spot],
                            outer(spot)));
        }
        return List.copyOf(rooms);
    }

    /** The sides of a room above ground with nothing of the building beyond, somewhere. */
    private List<Facing> outer(int spot) {
        int level = levels.of()[spot];
        if (draft.underground || draft.frames[floor(spot)] == null) {
            return List.of();
        }
        Draft.Rect rect = draft.placed[spot].rect;
        List<Facing> outer = new ArrayList<>(4);
        for (Facing side : Facing.values()) {
            boolean alongX = side == Facing.NORTH || side == Facing.SOUTH;
            int from = alongX ? rect.x0() : rect.z0();
            int to = alongX ? rect.x1() : rect.z1();
            int beyond =
                    switch (side) {
                        case NORTH -> rect.z0() - 1;
                        case SOUTH -> rect.z1();
                        case WEST -> rect.x0() - 1;
                        case EAST -> rect.x1();
                    };
            for (int at = from; at < to; at++) {
                int x = alongX ? at : beyond;
                int z = alongX ? beyond : at;
                Draft.Rect module = new Draft.Rect(x, z, x + 1, z + 1);
                if (parts.stream().noneMatch(part -> part.has(level, module))) {
                    outer.add(side);
                    break;
                }
            }
        }
        return outer;
    }

    private List<Door> doors() {
        List<Door> doors = new ArrayList<>();
        for (int i = 0; i < map.connections().size(); i++) {
            RoomMap.Connection way = map.connections().get(i);
            if (floor(way.from()) != floor(way.to())) {
                continue;
            }
            int y = base[floor(way.from())] + 1;
            if (draft.corridors.get(i).length == 0) {
                // Wide doors along the main route, where nothing has to be locked or hidden.
                boolean grand =
                        way.mark() == RoomMap.Mark.OPEN
                                && map.route().contains(way.from())
                                && map.route().contains(way.to());
                Draft.Doorway door = draft.door(way.from(), way.to(), grand ? 3 : 1);
                boolean wide = Math.max(door.width(), door.length()) == 3;
                doors.add(
                        new Door(
                                way.from(),
                                way.to(),
                                way.mark(),
                                box(
                                        door.x(),
                                        y,
                                        door.z(),
                                        door.width(),
                                        wide ? 3 : 2,
                                        door.length()),
                                List.of(),
                                door.facing()));
            } else {
                doors.add(corridor(way, draft.corridors.get(i), y));
            }
        }
        return List.copyOf(doors);
    }

    /** The blocks from one room to the other, as a doorway and then straight runs. */
    private Door corridor(RoomMap.Connection way, int[] path, int y) {
        Draft.Placed from = draft.placed[way.from()];
        Draft.Placed to = draft.placed[way.to()];
        List<int[]> blocks = new ArrayList<>();
        int[] at = edge(from, path[0]);
        for (int module : path) {
            walk(blocks, at, 2 * (module % draft.width) + 1, 2 * (module / draft.width) + 1);
        }
        int[] end = edge(to, path[path.length - 1]);
        walk(blocks, at, end[0], end[1]);
        // The last step was into the room.
        blocks.remove(blocks.size() - 1);

        int[] first = blocks.get(0);
        int[] start = edge(from, path[0]);
        Facing facing =
                first[0] > start[0]
                        ? Facing.EAST
                        : first[0] < start[0]
                                ? Facing.WEST
                                : first[1] > start[1] ? Facing.SOUTH : Facing.NORTH;
        // The wall of the first room is where a lock or a hidden door goes.
        int wall = 1;
        if (facing == Facing.EAST && from.bx1() + 1 < 2 * from.rect.x1()
                || facing == Facing.SOUTH && from.bz1() + 1 < 2 * from.rect.z1()) {
            wall = 2;
        }
        Box doorway = run(blocks.subList(0, wall), y);
        List<Box> passage = new ArrayList<>();
        int begin = wall;
        for (int i = wall + 1; i <= blocks.size(); i++) {
            if (i == blocks.size()
                    || blocks.get(i)[0] != blocks.get(begin)[0]
                            && blocks.get(i)[1] != blocks.get(begin)[1]) {
                passage.add(run(blocks.subList(begin, i), y));
                begin = i;
            }
        }
        return new Door(way.from(), way.to(), way.mark(), doorway, passage, facing);
    }

    /** From how many modules on a straight piece of a corridor can be a gallery. */
    private static final int LONG = 2;

    /** How many modules there are between two lamps. */
    private static final int LAMPS = 4;

    private static final String LAMP = "minecraft:lantern[hanging=true]";

    /**
     * Widens the straight pieces of corridors by the module beside them, where that is free all
     * along. The ends stay narrow, as the walls there are those of the rooms.
     */
    private List<Door> galleries(List<Door> doors, List<Marker> lamps) {
        List<Door> wider = new ArrayList<>();
        int next = 0;
        for (int i = 0; i < map.connections().size(); i++) {
            RoomMap.Connection way = map.connections().get(i);
            if (floor(way.from()) != floor(way.to())) {
                continue;
            }
            Door door = doors.get(next++);
            int[] path = draft.corridors.get(i);
            List<Box> passage = new ArrayList<>();
            int y = base[floor(way.from())] + 1;
            for (int first = 0; first < path.length - 1; ) {
                int step = path[first + 1] - path[first];
                int last = first + 1;
                while (last + 1 < path.length && path[last + 1] - path[last] == step) {
                    last++;
                }
                if (last - first + 1 >= LONG) {
                    gallery(path, first, last, floor(way.from()), y, way.from(), passage, lamps);
                }
                first = last;
            }
            passage.addAll(door.passage());
            wider.add(
                    door.passage().isEmpty()
                            ? door
                            : new Door(
                                    door.from(),
                                    door.to(),
                                    door.mark(),
                                    door.box(),
                                    passage,
                                    door.facing()));
        }
        return List.copyOf(wider);
    }

    private void gallery(
            int[] path,
            int first,
            int last,
            int floor,
            int y,
            int spot,
            List<Box> passage,
            List<Marker> lamps) {
        boolean alongX = Math.abs(path[first + 1] - path[first]) == 1;
        for (int side : new int[] {1, -1}) {
            boolean free = true;
            for (int i = first; i <= last; i++) {
                int x = path[i] % draft.width + (alongX ? 0 : side);
                int z = path[i] / draft.width + (alongX ? side : 0);
                free &= draft.isFree(floor, x, z);
            }
            if (!free) {
                continue;
            }
            for (int i = first; i <= last; i++) {
                draft.widen(
                        floor,
                        path[i] % draft.width + (alongX ? 0 : side),
                        path[i] / draft.width + (alongX ? side : 0));
            }
            int x0 = 2 * Math.min(path[first] % draft.width, path[last] % draft.width) + 1;
            int z0 = 2 * Math.min(path[first] / draft.width, path[last] / draft.width) + 1;
            int size = 2 * (last - first) + 1;
            if (side < 0) {
                x0 -= alongX ? 0 : 2;
                z0 -= alongX ? 2 : 0;
            }
            int high = Math.min(3, headroom[floor]);
            passage.add(box(x0, y, z0, alongX ? size : 3, high, alongX ? 3 : size));
            for (int at = LAMPS / 2; high == 3 && at < size - 1; at += 2 * LAMPS) {
                lamps.add(
                        new Marker(
                                Marker.Kind.DECOR,
                                LAMP,
                                box(
                                                x0 + (alongX ? at : 1),
                                                y + high - 1,
                                                z0 + (alongX ? 1 : at),
                                                1,
                                                1,
                                                1)
                                        .from(),
                                Facing.NORTH,
                                spot));
            }
            return;
        }
    }

    /** The block inside the room in line with a module beside it. */
    private int[] edge(Draft.Placed room, int module) {
        int x = 2 * (module % draft.width) + 1;
        int z = 2 * (module / draft.width) + 1;
        return new int[] {
            Math.max(room.bx0(), Math.min(room.bx1(), x)),
            Math.max(room.bz0(), Math.min(room.bz1(), z))
        };
    }

    /** Adds every block on the straight way to x and z, and moves {@code at} there. */
    private static void walk(List<int[]> blocks, int[] at, int x, int z) {
        while (at[0] != x || at[1] != z) {
            at[0] += Integer.signum(x - at[0]);
            at[1] += Integer.signum(z - at[1]);
            blocks.add(at.clone());
        }
    }

    private Box run(List<int[]> blocks, int y) {
        int x0 = blocks.stream().mapToInt(block -> block[0]).min().orElseThrow();
        int z0 = blocks.stream().mapToInt(block -> block[1]).min().orElseThrow();
        int x1 = blocks.stream().mapToInt(block -> block[0]).max().orElseThrow();
        int z1 = blocks.stream().mapToInt(block -> block[1]).max().orElseThrow();
        return box(x0, y, z0, x1 - x0 + 1, 2, z1 - z0 + 1);
    }

    private List<Stairs> stairs() {
        List<Stairs> stairs = new ArrayList<>();
        for (Stairwell well : draft.stairwells) {
            for (Stairwell.Flight flight : well.flights) {
                RoomMap.Connection way = map.connections().get(flight.connection());
                int y = base[flight.lower()] + 1;
                int climb = base[flight.upper()] - base[flight.lower()];
                int x0 = well.x0;
                int z0 = well.z0;
                int x1 = well.x1;
                int z1 = well.z1;
                if (well.kind.equals(Stairs.STRAIGHT)) {
                    // As many steps as it climbs, after the free block on the side of the entry.
                    switch (well.facing) {
                        case NORTH -> {
                            z0++;
                            z1 = z0 + climb - 1;
                        }
                        case SOUTH -> {
                            z1--;
                            z0 = z1 - climb + 1;
                        }
                        case WEST -> {
                            x0++;
                            x1 = x0 + climb - 1;
                        }
                        case EAST -> {
                            x1--;
                            x0 = x1 - climb + 1;
                        }
                    }
                }
                int head = well.kind.equals(Stairs.LADDER) ? 2 : 3;
                stairs.add(
                        new Stairs(
                                way.from(),
                                way.to(),
                                way.mark(),
                                well.kind,
                                box(x0, y, z0, x1 - x0 + 1, climb + head, z1 - z0 + 1),
                                well.facing));
            }
        }
        return List.copyOf(stairs);
    }

    /** The way in, through the front wall of the entrance. */
    private Opening wayOut(
            List<Room> rooms, List<Door> doors, List<Stairs> stairs, Opening entrance) {
        int[] away = MapFacts.distances(map.spots().size(), map.connections(), map.goal(), -1);
        List<Box> others = new ArrayList<>();
        doors.forEach(door -> {
            others.add(door.box());
            others.addAll(door.passage());
        });
        stairs.forEach(flight -> others.add(flight.box()));
        others.add(entrance.box());
        int top =
                1
                        + rooms.stream()
                                .mapToInt(room -> room.box().from().y() + room.box().height())
                                .max()
                                .orElseThrow();
        List<Room> near = new ArrayList<>(rooms);
        near.sort(java.util.Comparator.comparingInt(room -> away[room.spot()]));
        for (Room room : near) {
            String form =
                    map.spots()
                            .get(room.spot())
                            .room()
                            .map(id -> context.recipe().rooms().get(id).form())
                            .orElse(Form.BOX);
            Box box = room.box();
            // In rooms of another form the walls aren't where the box has them.
            if (!form.equals(Form.BOX) || 2 * away[room.spot()] > away[map.entrance()]) {
                continue;
            }
            for (Facing side : Facing.values()) {
                boolean alongX = side == Facing.NORTH || side == Facing.SOUTH;
                int wide = alongX ? box.width() : box.length();
                for (int i = 1; i < wide - 1; i++) {
                    int x =
                            alongX
                                    ? box.from().x() + i
                                    : box.from().x() + (side == Facing.WEST ? box.width() - 1 : 0);
                    int z =
                            alongX
                                    ? box.from().z() + (side == Facing.NORTH ? box.length() - 1 : 0)
                                    : box.from().z() + i;
                    Box column = new Box(new Pos(x, box.from().y(), z), 1, top - box.from().y(), 1);
                    if (others.stream().noneMatch(other -> meets(column, other))
                            && rooms.stream()
                                    .noneMatch(
                                            other -> other != room && meets(column, other.box()))) {
                        return new Opening(Opening.WAY_OUT, column, side);
                    }
                }
            }
        }
        return null;
    }

    /** Whether there is less than a wall between the column and the box. */
    private static boolean meets(Box column, Box box) {
        int x = column.from().x() - box.from().x();
        int z = column.from().z() - box.from().z();
        return x >= -1
                && x <= box.width()
                && z >= -1
                && z <= box.length()
                && column.from().y() < box.from().y() + box.height()
                && box.from().y() < column.from().y() + column.height();
    }

    private Opening entrance() {
        int spot = map.entrance();
        Draft.Placed room = draft.placed[spot];
        Facing front = context.site().entrance();
        boolean alongX = front == Facing.NORTH || front == Facing.SOUTH;
        int lo = alongX ? room.bx0() : room.bz0();
        int hi = alongX ? room.bx1() : room.bz1();
        int inside =
                switch (front) {
                    case NORTH -> room.bz0();
                    case SOUTH -> room.bz1();
                    case WEST -> room.bx0();
                    case EAST -> room.bx1();
                };
        int wall =
                switch (front) {
                    case NORTH -> 2 * room.rect.z0();
                    case SOUTH -> 2 * room.rect.z1();
                    case WEST -> 2 * room.rect.x0();
                    case EAST -> 2 * room.rect.x1();
                };
        int deep = Math.abs(wall - inside);
        int from = Math.min(wall, inside + (wall > inside ? 1 : -1));
        for (int wide = hi - lo >= 6 ? 3 : 1; ; wide -= 2) {
            int middle = (lo + hi - wide + 1) / 2;
            for (int off = 0; off <= hi - lo; off++) {
                int at = middle + (off % 2 == 0 ? off / 2 : -(off + 1) / 2);
                if (at < lo || at + wide - 1 > hi) {
                    continue;
                }
                boolean clear = true;
                for (int i = at; i < at + wide; i++) {
                    clear &= !draft.stairsAt(spot, alongX ? i : inside, alongX ? inside : i);
                }
                // The search leaves at least one block free.
                if (clear) {
                    int high = wide == 3 ? 3 : 2;
                    Box box =
                            alongX
                                    ? box(at, base[floor(spot)] + 1, from, wide, high, deep)
                                    : box(from, base[floor(spot)] + 1, at, deep, high, wide);
                    return new Opening("doorway", box, front);
                }
            }
        }
    }
}
