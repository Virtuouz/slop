package io.github.virtuouz.slop.poi.planner;

import io.github.virtuouz.slop.poi.planner.data.Size;
import io.github.virtuouz.slop.poi.planner.plan.Box;
import io.github.virtuouz.slop.poi.planner.plan.Door;
import io.github.virtuouz.slop.poi.planner.plan.Facing;
import io.github.virtuouz.slop.poi.planner.plan.Opening;
import io.github.virtuouz.slop.poi.planner.plan.Pos;
import io.github.virtuouz.slop.poi.planner.plan.Room;
import io.github.virtuouz.slop.poi.planner.plan.RoomMap;
import io.github.virtuouz.slop.poi.planner.plan.Stairs;
import io.github.virtuouz.slop.poi.planner.plan.Volume;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Turns a finished {@link Draft} into the volumes, rooms, doors, stairs and openings of a plan. */
final class Writer {
    private final StepContext context;
    private final RoomMap map;
    private final Draft draft;
    private final Levels levels;
    private final int[] headroom;
    private final int[] base;
    private final Size[] size;
    private final int height;
    private final Random random;

    /** The parts of the building, cut back to what is used. The first is the large one. */
    private final List<Draft.Frame> frames = new ArrayList<>();

    private final int[] roomHeight;
    private int offsetX;
    private int offsetZ;

    Writer(
            StepContext context,
            RoomMap map,
            Draft draft,
            Levels levels,
            int[] headroom,
            int[] base,
            Size[] size,
            int height,
            Random random) {
        this.context = context;
        this.map = map;
        this.draft = draft;
        this.levels = levels;
        this.headroom = headroom;
        this.base = base;
        this.size = size;
        this.height = height;
        this.random = random;
        roomHeight = new int[map.spots().size()];
    }

    private int floor(int spot) {
        return draft.want[spot].floor();
    }

    void write() {
        trim();
        shift();
        heights();
        context.put(Key.VOLUMES, volumes());
        context.put(Key.ROOMS, rooms());
        context.put(Key.DOORS, doors());
        context.put(Key.STAIRS, stairs());
        context.put(Key.OPENINGS, List.of(entrance()));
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
        for (Draft.Frame frame : planned) {
            Draft.Rect area = frame.area();
            int x0 = area.x1();
            int z0 = area.z1();
            int x1 = area.x0();
            int z1 = area.z0();
            for (int floor = 0; floor < draft.frames.length; floor++) {
                if (draft.frames[floor] == null) {
                    continue;
                }
                for (Draft.Rect rect : used(floor)) {
                    if (rect.meets(area)) {
                        x0 = Math.min(x0, Math.max(area.x0(), rect.x0()));
                        z0 = Math.min(z0, Math.max(area.z0(), rect.z0()));
                        x1 = Math.max(x1, Math.min(area.x1(), rect.x1()));
                        z1 = Math.max(z1, Math.min(area.z1(), rect.z1()));
                    }
                }
            }
            if (x0 >= x1) {
                continue;
            }
            // A side building stays against the large part, which stays as wide as it is there.
            boolean large = frame == planned.get(0);
            for (Draft.Frame other : planned) {
                Draft.Rect next = other.area();
                if (large && other != frame || !large && other == planned.get(0)) {
                    Draft.Rect to = large ? next : main;
                    x0 = to.x1() == area.x0() ? area.x0() : x0;
                    x1 = to.x0() == area.x1() ? area.x1() : x1;
                    z0 = to.z1() == area.z0() ? area.z0() : z0;
                    z1 = to.z0() == area.z1() ? area.z1() : z1;
                }
            }
            frames.add(new Draft.Frame(new Draft.Rect(x0, z0, x1, z1), frame.top()));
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
        frames.forEach(frame -> all.add(frame.area()));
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
        if (frames.isEmpty()) {
            switch (site.entrance()) {
                case NORTH -> offsetZ = -z0;
                case SOUTH -> offsetZ = site.length() - 1 - z1;
                case WEST -> offsetX = -x0;
                case EAST -> offsetX = site.width() - 1 - x1;
            }
        }
    }

    /** The frame a room is in, or null below ground. */
    private Draft.Frame frameOf(int spot) {
        if (draft.frames[floor(spot)] == null) {
            return null;
        }
        for (Draft.Frame frame : frames) {
            if (frame.area().covers(draft.placed[spot].rect)) {
                return frame;
            }
        }
        return null;
    }

    private void heights() {
        for (int spot = 0; spot < roomHeight.length; spot++) {
            roomHeight[spot] = Math.min(headroom[floor(spot)], size[spot].height().max());
        }
        if (frames.size() < 2) {
            return;
        }
        // The large part rises over the side buildings: its top rooms take what height they may.
        int top = headroom.length - 1;
        int bottom = 0;
        for (int floor = 0; floor < top; floor++) {
            bottom += headroom[floor] + 1;
        }
        for (int spot = 0; spot < roomHeight.length; spot++) {
            if (floor(spot) == top && frameOf(spot) == frames.get(0)) {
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

    private List<Volume> volumes() {
        List<Volume> volumes = new ArrayList<>();
        for (Draft.Frame frame : frames) {
            int roof = 0;
            for (int spot = 0; spot < roomHeight.length; spot++) {
                if (frameOf(spot) == frame) {
                    roof = Math.max(roof, base[floor(spot)] + roomHeight[spot] + 1);
                }
            }
            if (roof == 0) {
                continue;
            }
            Draft.Rect area = frame.area();
            int wide = 2 * (area.x1() - area.x0()) + 1;
            int deep = 2 * (area.z1() - area.z0()) + 1;
            String kind =
                    frame != frames.get(0)
                            ? "side_building"
                            : roof + 1 > Math.max(wide, deep) ? "tower" : "hall";
            volumes.add(
                    new Volume(kind, box(2 * area.x0(), 0, 2 * area.z0(), wide, roof + 1, deep)));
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
        if (draft.frames[floor(spot)] == null) {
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
                if (frames.stream()
                        .noneMatch(frame ->
                                frame.top() >= level && frame.area().covers(module))) {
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
