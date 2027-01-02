package io.github.virtuouz.slop.poi.planner;

import io.github.virtuouz.slop.poi.planner.data.Place;
import io.github.virtuouz.slop.poi.planner.plan.Facing;
import io.github.virtuouz.slop.poi.planner.plan.RoomMap;
import io.github.virtuouz.slop.poi.planner.plan.Stairs;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * One try at fitting the rooms of a map into floors, on a grid of modules. A module is one block of
 * wall and one of floor: module {@code m} spans blocks {@code 2m} to {@code 2m + 1}. Rooms take
 * whole modules, so that walls line up across a floor and between floors.
 */
final class Draft {
    private static final int FREE = 0;
    private static final int DONE = Integer.MAX_VALUE;
    private static final int CORRIDOR = -1;

    /** How many places are tried for each room, and how many rooms are placed before giving up. */
    private static final int CHOICES = 5;

    private static final int SPARE = 30;

    /** How far apart two rooms may be that no corridor has to bend for. */
    private static final int REACH = 2;

    /** The same in a place with storeys of its own height, where many rooms share a floor. */
    private static final int FAR_REACH = 6;

    /** Modules, the far ends not included. */
    record Rect(int x0, int z0, int x1, int z1) {
        boolean covers(Rect other) {
            return x0 <= other.x0 && z0 <= other.z0 && x1 >= other.x1 && z1 >= other.z1;
        }

        boolean meets(Rect other) {
            return x0 < other.x1 && other.x0 < x1 && z0 < other.z1 && other.z0 < z1;
        }
    }

    /** A part of the building above ground, up to and including a storey. */
    record Frame(Rect area, int top) {}

    /** A size along one side: modules taken and blocks inside, which may be one fewer. */
    record Side(int modules, int blocks) {}

    /** What the room of one spot may be. {@code floor} counts from the lowest storey. */
    record Want(int floor, List<Side> x, List<Side> z) {}

    /** A room in its place. Blocks of the inside, both ends included. */
    static final class Placed {
        Rect rect;
        int width;
        int length;

        Placed(Rect rect, int width, int length) {
            this.rect = rect;
            this.width = width;
            this.length = length;
        }

        int bx0() {
            return 2 * rect.x0 + 1;
        }

        int bz0() {
            return 2 * rect.z0 + 1;
        }

        int bx1() {
            return 2 * rect.x0 + width;
        }

        int bz1() {
            return 2 * rect.z0 + length;
        }
    }

    final int width;
    final int length;
    final RoomMap map;
    final Want[] want;
    final Placed[] placed;

    /** For each connection, the modules of its corridor, empty if the rooms share a wall. */
    final List<int[]> corridors;

    final List<Stairwell> stairwells;

    /** Whether the place has no outer shape at all. */
    final boolean underground;

    /** Null for a floor that rooms may use all of, as below ground. */
    final List<Frame>[] frames;

    private final LayoutRules rules;

    /** How high each room will be, and its storey counted from the entrance's. */
    private final int[] high;

    private final int[] level;

    /** How many storeys each room is high. */
    private final int[] span;

    private final int[][] taken;
    private final int[][] reserved;
    private final int[][] besides;
    private final int entrance;
    private final boolean wide;
    private final int reach;
    private final Facing front;
    private final Random random;

    /** How often a wall stands on each grid line, over all floors. */
    private final int[] linesX;

    private final int[] linesZ;

    /** How many rooms of any floor cover each module. */
    private final int[] covered;

    private final List<Integer> order;
    private int budget;
    private boolean anyLargest;

    /** At what step each spot is placed. */
    private final int[] turn;

    /** The spot that the furthest try got stuck at. */
    int stuckAt = -1;

    private int furthest = -1;

    /**
     * @param wide whether corridors may be long, for a place with many rooms on a floor
     * @param ground what every floor above ground may use; a floor without frames may use it all
     */
    @SuppressWarnings("unchecked") // an array of lists
    Draft(
            RoomMap map,
            Want[] want,
            LayoutRules rules,
            int[] high,
            int[] level,
            int[] span,
            int width,
            int length,
            int floors,
            List<Frame>[] ground,
            boolean underground,
            boolean wide,
            List<Stairwell> stairwells,
            Map<Integer, Map<Integer, Rect>> claims,
            Facing front,
            Random random) {
        this.map = map;
        this.want = want;
        this.rules = rules;
        this.high = high;
        this.level = level;
        this.span = span;
        this.width = width;
        this.length = length;
        this.frames = ground;
        this.underground = underground;
        this.wide = wide;
        reach = wide ? FAR_REACH : REACH;
        this.stairwells = stairwells;
        this.front = front;
        this.random = random;
        entrance = map.entrance();
        placed = new Placed[map.spots().size()];
        corridors = new ArrayList<>();
        for (int i = 0; i < map.connections().size(); i++) {
            corridors.add(null);
        }
        taken = new int[floors][width * length];
        reserved = new int[floors][width * length];
        for (int[] floor : reserved) {
            Arrays.fill(floor, -1);
        }
        claims.forEach((floor, held) ->
                held.forEach((spot, rect) ->
                        fill(reserved[floor], rect, spot < 0 ? Stairwell.SHAFT : spot)));
        besides = new int[map.spots().size()][];
        for (int spot = 0; spot < besides.length; spot++) {
            int here = spot;
            besides[spot] =
                    map.connections().stream()
                            .filter(way -> way.from() == here || way.to() == here)
                            .mapToInt(way -> way.from() == here ? way.to() : way.from())
                            .filter(other -> want[other].floor() == want[here].floor())
                            .toArray();
        }
        linesX = new int[width + 1];
        linesZ = new int[length + 1];
        covered = new int[width * length];
        order = order();
        turn = new int[order.size()];
        for (int i = 0; i < order.size(); i++) {
            turn[order.get(i)] = i;
        }
        budget = 3 * order.size() + SPARE;
        for (int spot : order) {
            anyLargest |= rules.largest(spot);
        }
    }

    /** The modules under a stairwell, with the walls around it on their edges. */
    static Rect footprint(Stairwell well) {
        return new Rect((well.x0 - 1) / 2, (well.z0 - 1) / 2, well.x1 / 2 + 1, well.z1 / 2 + 1);
    }

    private void fill(int[] floor, Rect rect, int value) {
        for (int z = rect.z0; z < rect.z1; z++) {
            for (int x = rect.x0; x < rect.x1; x++) {
                floor[z * width + x] = value;
            }
        }
    }

    /**
     * The entrance, the rooms with stairs, then their neighbors, their neighbors' neighbors and so
     * on, so that the rooms behind a room are placed while there is still floor beside it.
     */
    private List<Integer> order() {
        int spots = map.spots().size();
        List<Integer> order = new ArrayList<>(spots);
        boolean[] in = new boolean[spots];
        order.add(entrance);
        in[entrance] = true;
        for (Stairwell well : stairwells) {
            for (int spot : well.holder.values()) {
                if (spot >= 0 && !in[spot]) {
                    order.add(spot);
                    in[spot] = true;
                }
            }
        }
        // Every spot is joined to the entrance, by its own floor or by stairs.
        for (int i = 0; i < order.size(); i++) {
            int[] next = besides[order.get(i)];
            // Those with more behind them first, as they need the most space.
            for (int other :
                    Arrays.stream(next)
                            .boxed()
                            .sorted(Comparator.comparingInt(spot -> -besides[spot].length))
                            .mapToInt(Integer::intValue)
                            .toArray()) {
                if (!in[other]) {
                    order.add(other);
                    in[other] = true;
                }
            }
        }
        return order;
    }

    int high(int spot) {
        return high[spot];
    }

    boolean solve() {
        return place(0) == DONE;
    }

    private record Choice(Placed room, double cost) {}

    /**
     * Places the spot of this step and all after it. Returns {@link #DONE}, or the step whose room
     * has to move for anything to change.
     */
    private int place(int index) {
        if (index == order.size()) {
            return DONE;
        }
        int spot = order.get(index);
        if (index > furthest) {
            furthest = index;
            stuckAt = spot;
        }
        List<Choice> choices = choices(spot);
        choices.sort(Comparator.comparingDouble(Choice::cost));
        Rect last = null;
        int tried = 0;
        for (Choice choice : choices) {
            if (budget <= 0) {
                return -1;
            }
            if (tried >= CHOICES) {
                break;
            }
            // A place found beside two neighbors is in the list twice.
            if (choice.room().rect.equals(last)) {
                continue;
            }
            last = choice.room().rect;
            List<Integer> dug = commit(spot, choice.room());
            if (dug == null) {
                continue;
            }
            tried++;
            budget--;
            int back = roomToGo() ? place(index + 1) : index;
            if (back == DONE) {
                return DONE;
            }
            remove(spot, dug);
            if (back < index) {
                return back;
            }
        }
        // Where there is no place at all, only moving a neighbor helps.
        if (tried == 0) {
            int neighbor = -1;
            for (int other : besides[spot]) {
                if (turn[other] < index) {
                    neighbor = Math.max(neighbor, turn[other]);
                }
            }
            if (neighbor >= 0) {
                return neighbor;
            }
        }
        return index - 1;
    }

    /** Puts the room down and digs the corridors it needs. Null if one of them can't be. */
    private List<Integer> commit(int spot, Placed room) {
        int floor = want[spot].floor();
        placed[spot] = room;
        take(spot, room.rect, spot + 1);
        line(room.rect, 1);
        List<Integer> dug = new ArrayList<>();
        for (int i = 0; i < map.connections().size(); i++) {
            RoomMap.Connection way = map.connections().get(i);
            int other = way.from() == spot ? way.to() : way.to() == spot ? way.from() : -1;
            if (other < 0 || want[other].floor() != floor || placed[other] == null) {
                continue;
            }
            if (door(way.from(), way.to()) != null) {
                corridors.set(i, new int[0]);
                continue;
            }
            int[] path = corridor(way.from(), way.to());
            if (path == null) {
                remove(spot, dug);
                return null;
            }
            for (int module : path) {
                taken[floor][module] = CORRIDOR;
            }
            corridors.set(i, path);
            dug.add(i);
        }
        return dug;
    }

    /** Marks the rect on every storey that the spot's room reaches through. */
    private void take(int spot, Rect rect, int value) {
        int floor = want[spot].floor();
        for (int storey = floor; storey < floor + span[spot]; storey++) {
            fill(taken[storey], rect, value);
        }
    }

    private void remove(int spot, List<Integer> dug) {
        int floor = want[spot].floor();
        for (int i : dug) {
            for (int module : corridors.get(i)) {
                taken[floor][module] = FREE;
            }
        }
        for (int i = 0; i < map.connections().size(); i++) {
            RoomMap.Connection way = map.connections().get(i);
            if (way.from() == spot || way.to() == spot) {
                corridors.set(i, null);
            }
        }
        take(spot, placed[spot].rect, FREE);
        line(placed[spot].rect, -1);
        placed[spot] = null;
    }

    private void line(Rect rect, int by) {
        linesX[rect.x0] += by;
        linesX[rect.x1] += by;
        linesZ[rect.z0] += by;
        linesZ[rect.z1] += by;
        for (int z = rect.z0; z < rect.z1; z++) {
            for (int x = rect.x0; x < rect.x1; x++) {
                covered[z * width + x] += by;
            }
        }
    }

    /** Whether every room with neighbors still to come has floor beside it for them. */
    private boolean roomToGo() {
        for (int spot = 0; spot < placed.length; spot++) {
            if (placed[spot] == null) {
                continue;
            }
            int waiting = 0;
            for (int other : besides[spot]) {
                waiting += placed[other] == null && !holds(other) ? 1 : 0;
            }
            if (waiting > 0 && freeAround(spot) < waiting) {
                return false;
            }
        }
        return true;
    }

    private boolean holds(int spot) {
        for (Stairwell well : stairwells) {
            if (well.holder.containsValue(spot)) {
                return true;
            }
        }
        return false;
    }

    private int freeAround(int spot) {
        Rect rect = placed[spot].rect;
        int floor = want[spot].floor();
        int free = 0;
        for (int x = rect.x0; x < rect.x1; x++) {
            free += open(floor, x, rect.z0 - 1) ? 1 : 0;
            free += open(floor, x, rect.z1) ? 1 : 0;
        }
        for (int z = rect.z0; z < rect.z1; z++) {
            free += open(floor, rect.x0 - 1, z) ? 1 : 0;
            free += open(floor, rect.x1, z) ? 1 : 0;
        }
        return free;
    }

    /** Whether a module is inside the building, or anywhere below ground, and nobody has it. */
    private boolean open(int floor, int x, int z) {
        if (x < 0 || z < 0 || x >= width || z >= length) {
            return false;
        }
        int at = z * width + x;
        if (taken[floor][at] != FREE || reserved[floor][at] != -1) {
            return false;
        }
        if (frames[floor] == null) {
            return true;
        }
        for (Frame frame : frames[floor]) {
            Rect area = frame.area();
            if (x >= area.x0 && z >= area.z0 && x < area.x1 && z < area.z1) {
                return true;
            }
        }
        return false;
    }

    /** Takes a module that nobody has and that is no room's wall, for a wider corridor. */
    boolean widen(int floor, int x, int z) {
        if (!open(floor, x, z)) {
            return false;
        }
        taken[floor][z * width + x] = CORRIDOR;
        return true;
    }

    boolean isFree(int floor, int x, int z) {
        return open(floor, x, z);
    }

    /** Whether the whole rect is free for the spot, inside one part of the building. */
    private boolean fits(int spot, Rect rect) {
        int floor = want[spot].floor();
        if (rect.x0 < 0 || rect.z0 < 0 || rect.x1 > width || rect.z1 > length) {
            return false;
        }
        if (frames[floor] != null) {
            boolean inside = false;
            for (Frame frame : frames[floor]) {
                inside |= frame.area().covers(rect);
            }
            if (!inside) {
                return false;
            }
        }
        for (int z = rect.z0; z < rect.z1; z++) {
            for (int x = rect.x0; x < rect.x1; x++) {
                int at = z * width + x;
                for (int storey = floor; storey < floor + span[spot]; storey++) {
                    if (taken[storey][at] != FREE
                            || reserved[storey][at] != -1 && reserved[storey][at] != spot) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    private List<Choice> choices(int spot) {
        List<Choice> choices = new ArrayList<>();
        Want wanted = want[spot];
        int floor = wanted.floor();
        List<Stairwell> own = new ArrayList<>();
        for (Stairwell well : stairwells) {
            if (Integer.valueOf(spot).equals(well.holder.get(floor))) {
                own.add(well);
            }
        }
        // The smallest rect that has all of the spot's stairs in it.
        Rect core = null;
        for (Stairwell well : own) {
            Rect rect = footprint(well);
            core =
                    core == null
                            ? rect
                            : new Rect(
                                    Math.min(core.x0, rect.x0),
                                    Math.min(core.z0, rect.z0),
                                    Math.max(core.x1, rect.x1),
                                    Math.max(core.z1, rect.z1));
        }
        List<Rect> anchors = new ArrayList<>(2);
        for (int other : besides[spot]) {
            if (placed[other] != null && anchors.size() < 2) {
                anchors.add(placed[other].rect);
            }
        }
        double[] bounds = bounds(floor);
        // Rooms grow into what is left over, so two sizes are enough to start from, unless the
        // room has to meet something.
        boolean every = core != null || rules.ruled(spot) || rules.prefersSomething(spot);
        List<Side> alongX =
                every ? wanted.x() : wanted.x().subList(0, Math.min(2, wanted.x().size()));
        List<Side> alongZ =
                every ? wanted.z() : wanted.z().subList(0, Math.min(2, wanted.z().size()));
        for (Side x : alongX) {
            for (Side z : alongZ) {
                if (spot == entrance) {
                    entrances(spot, x, z, own, bounds, choices);
                } else if (core != null) {
                    for (int x0 = core.x1 - x.modules(); x0 <= core.x0; x0++) {
                        for (int z0 = core.z1 - z.modules(); z0 <= core.z0; z0++) {
                            consider(spot, x, z, x0, z0, own, bounds, choices);
                        }
                    }
                } else {
                    for (Rect by : anchors) {
                        beside(spot, by, x, z, own, bounds, choices);
                    }
                }
            }
        }
        return choices;
    }

    /** Places wall to wall with a neighbor, or a corridor away. */
    private void beside(
            int spot,
            Rect by,
            Side x,
            Side z,
            List<Stairwell> own,
            double[] bounds,
            List<Choice> choices) {
        for (int gap = 0; gap <= reach; gap++) {
            int before = choices.size();
            for (int z0 = by.z0 - z.modules() + 1; z0 < by.z1; z0++) {
                consider(spot, x, z, by.x1 + gap, z0, own, bounds, choices);
                consider(spot, x, z, by.x0 - gap - x.modules(), z0, own, bounds, choices);
            }
            for (int x0 = by.x0 - x.modules() + 1; x0 < by.x1; x0++) {
                consider(spot, x, z, x0, by.z1 + gap, own, bounds, choices);
                consider(spot, x, z, x0, by.z0 - gap - z.modules(), own, bounds, choices);
            }
            // Further off only where nothing fits wall to wall, or below ground now and then, for
            // the sake of a corridor.
            if (choices.size() > before && (gap > 0 || !underground || random.nextInt(3) > 0)) {
                return;
            }
        }
    }

    /** The entrance stands against the front, so that its door leads straight out. */
    private void entrances(
            int spot, Side x, Side z, List<Stairwell> own, double[] bounds, List<Choice> choices) {
        Rect main =
                frames[want[spot].floor()] == null
                        ? new Rect(0, 0, width, length)
                        : frames[want[spot].floor()].get(0).area();
        boolean alongX = front == Facing.NORTH || front == Facing.SOUTH;
        int from = alongX ? main.x0 : main.z0;
        int to = (alongX ? main.x1 - x.modules() : main.z1 - z.modules());
        double middle = (from + to) / 2.0;
        for (int at = from; at <= to; at++) {
            int x0 =
                    switch (front) {
                        case WEST -> main.x0;
                        case EAST -> main.x1 - x.modules();
                        default -> at;
                    };
            int z0 =
                    switch (front) {
                        case NORTH -> main.z0;
                        case SOUTH -> main.z1 - z.modules();
                        default -> at;
                    };
            int before = choices.size();
            consider(spot, x, z, x0, z0, own, bounds, choices);
            if (choices.size() > before && !wayIn(spot, choices.get(before).room())) {
                choices.remove(before);
            }
            if (choices.size() > before) {
                Choice choice = choices.get(before);
                choices.set(
                        before,
                        new Choice(choice.room(), choice.cost() + Math.abs(at - middle) * 1.5));
            }
        }
    }

    /** Whether some block inside the front wall is free of stairs, for the way in. */
    private boolean wayIn(int spot, Placed room) {
        boolean alongX = front == Facing.NORTH || front == Facing.SOUTH;
        int inside =
                switch (front) {
                    case NORTH -> room.bz0();
                    case SOUTH -> room.bz1();
                    case WEST -> room.bx0();
                    case EAST -> room.bx1();
                };
        int lo = alongX ? room.bx0() : room.bz0();
        int hi = alongX ? room.bx1() : room.bz1();
        for (int at = lo; at <= hi; at++) {
            if (!stairsAt(spot, alongX ? at : inside, alongX ? inside : at)) {
                return true;
            }
        }
        return false;
    }

    /** The bounding box of a floor's rooms: x0, z0, x1, z1, or null. */
    private double[] bounds(int floor) {
        double[] bounds = null;
        for (int spot = 0; spot < placed.length; spot++) {
            if (placed[spot] == null || want[spot].floor() != floor) {
                continue;
            }
            Rect rect = placed[spot].rect;
            if (bounds == null) {
                bounds = new double[] {rect.x0, rect.z0, rect.x1, rect.z1};
            } else {
                bounds[0] = Math.min(bounds[0], rect.x0);
                bounds[1] = Math.min(bounds[1], rect.z0);
                bounds[2] = Math.max(bounds[2], rect.x1);
                bounds[3] = Math.max(bounds[3], rect.z1);
            }
        }
        return bounds;
    }

    private void consider(
            int spot,
            Side x,
            Side z,
            int x0,
            int z0,
            List<Stairwell> own,
            double[] bounds,
            List<Choice> choices) {
        Rect rect = new Rect(x0, z0, x0 + x.modules(), z0 + z.modules());
        if (!fits(spot, rect)) {
            return;
        }
        Placed room = new Placed(rect, x.blocks(), z.blocks());
        for (Stairwell well : own) {
            if (room.bx0() > well.x0
                    || room.bz0() > well.z0
                    || room.bx1() < well.x1
                    || room.bz1() < well.z1
                    // A room that is nothing but its stairs is no room.
                    || well.kind.equals(Stairs.SPIRAL) && (room.width < 5 || room.length < 5)
                    || well.kind.equals(Stairs.STRAIGHT)
                            && Math.min(room.width, room.length) < 2 + well.across) {
                return;
            }
        }
        double cost = random.nextDouble() * 4;
        if (rules.ruled(spot) || rules.prefersSomething(spot)) {
            boolean outer = outer(want[spot].floor(), rect);
            Place.Space space = space(spot, x.blocks(), z.blocks(), outer);
            if (!rules.allows(spot, space)) {
                return;
            }
            cost -= Math.min(10, 2 * rules.liked(spot, space));
        }
        if (tooLarge(spot, x.blocks() * z.blocks())) {
            return;
        }
        // Many doors want long walls.
        if (besides[spot].length > 3) {
            cost -= 0.5 * (x.modules() + z.modules());
        }
        placed[spot] = room;
        for (int other : besides[spot]) {
            if (placed[other] != null && door(spot, other) == null) {
                int apart = apart(rect, placed[other].rect);
                if (apart > 2 * reach + 2) {
                    placed[spot] = null;
                    return;
                }
                cost += 8 + 4 * apart;
            }
        }
        placed[spot] = null;
        // Walls in line with walls, on this floor or another, and against the outer wall.
        cost -= (linesX[rect.x0] > 0 ? 1.5 : 0) + (linesX[rect.x1] > 0 ? 1.5 : 0);
        cost -= (linesZ[rect.z0] > 0 ? 1.5 : 0) + (linesZ[rect.z1] > 0 ? 1.5 : 0);
        int floor = want[spot].floor();
        int shut = 0;
        for (int i = rect.x0; i < rect.x1; i++) {
            shut += open(floor, i, rect.z0 - 1) ? 0 : 1;
            shut += open(floor, i, rect.z1) ? 0 : 1;
        }
        for (int i = rect.z0; i < rect.z1; i++) {
            shut += open(floor, rect.x0 - 1, i) ? 0 : 1;
            shut += open(floor, rect.x1, i) ? 0 : 1;
        }
        // Packed tight, but not where many rooms share a floor: their corridors need a way between.
        cost -= wide ? 0 : 0.6 * shut;
        if (bounds != null) {
            double broad = Math.max(bounds[2], rect.x1) - Math.min(bounds[0], rect.x0);
            double deep = Math.max(bounds[3], rect.z1) - Math.min(bounds[1], rect.z0);
            cost += 0.25 * (broad * deep - (bounds[2] - bounds[0]) * (bounds[3] - bounds[1]));
        }
        // Floors on top of each other make a tower; those beside each other a heap.
        if (taken.length > 1) {
            for (int j = rect.z0; j < rect.z1; j++) {
                for (int i = rect.x0; i < rect.x1; i++) {
                    cost += covered[j * width + i] == 0 ? 0.35 : 0;
                }
            }
        }
        choices.add(new Choice(room, cost));
    }

    private Place.Space space(int spot, int width, int length, boolean outer) {
        boolean largest = true;
        for (int other = 0; other < placed.length; other++) {
            if (other != spot && placed[other] != null) {
                largest &= width * length >= placed[other].width * placed[other].length;
            }
        }
        boolean top = true;
        boolean bottom = true;
        for (int other = 0; other < level.length; other++) {
            top &= level[other] < level[spot] + span[spot];
            bottom &= level[other] >= level[spot];
        }
        return new Place.Space(width, length, high[spot], level[spot], outer, largest, top, bottom);
    }

    /** Whether another room has to stay the largest and this would be larger. */
    private boolean tooLarge(int spot, int area) {
        if (!anyLargest || rules.largest(spot)) {
            return false;
        }
        for (int other = 0; other < placed.length; other++) {
            if (other != spot
                    && placed[other] != null
                    && rules.largest(other)
                    && area > placed[other].width * placed[other].length) {
                return true;
            }
        }
        return false;
    }

    /** Whether a side of the rect has part of the open air beyond. */
    private boolean outer(int floor, Rect rect) {
        if (underground || frames[floor] == null) {
            return false;
        }
        for (int x = rect.x0; x < rect.x1; x++) {
            if (!built(floor, x, rect.z0 - 1) || !built(floor, x, rect.z1)) {
                return true;
            }
        }
        for (int z = rect.z0; z < rect.z1; z++) {
            if (!built(floor, rect.x0 - 1, z) || !built(floor, rect.x1, z)) {
                return true;
            }
        }
        return false;
    }

    private boolean built(int floor, int x, int z) {
        for (Frame frame : frames[floor]) {
            Rect area = frame.area();
            if (x >= area.x0 && z >= area.z0 && x < area.x1 && z < area.z1) {
                return true;
            }
        }
        return false;
    }

    /** Modules between two rects, along both axes together. */
    private static int apart(Rect a, Rect b) {
        int x = Math.max(0, Math.max(b.x0 - a.x1, a.x0 - b.x1));
        int z = Math.max(0, Math.max(b.z0 - a.z1, a.z0 - b.z1));
        // Corner to corner is a corridor with a bend.
        boolean overX = a.x0 < b.x1 && b.x0 < a.x1;
        boolean overZ = a.z0 < b.z1 && b.z0 < a.z1;
        return x + z + (overX || overZ ? 0 : 1);
    }

    /**
     * The doorway of two rooms that share a wall: x, z, how far it reaches along x and along z, and
     * the side of {@code from} it is on. Null if they don't share one, or stairs are in the way.
     *
     * @param wide most blocks of doorway to take
     */
    Doorway door(int from, int to, int wide) {
        Placed a = placed[from];
        Placed b = placed[to];
        boolean east = a.rect.x1 == b.rect.x0;
        boolean west = b.rect.x1 == a.rect.x0;
        boolean south = a.rect.z1 == b.rect.z0;
        boolean north = b.rect.z1 == a.rect.z0;
        if (east || west) {
            int lo = Math.max(a.bz0(), b.bz0());
            int hi = Math.min(a.bz1(), b.bz1());
            int start = east ? a.bx1() + 1 : b.bx1() + 1;
            int deep = (east ? b.bx0() : a.bx0()) - start;
            for (int size = wide; size >= 1; size -= 2) {
                int at = opening(lo, hi, size, from, to, start - 1, start + deep, true);
                if (at >= 0) {
                    return new Doorway(start, at, deep, size, east ? Facing.EAST : Facing.WEST);
                }
            }
        }
        if (south || north) {
            int lo = Math.max(a.bx0(), b.bx0());
            int hi = Math.min(a.bx1(), b.bx1());
            int start = south ? a.bz1() + 1 : b.bz1() + 1;
            int deep = (south ? b.bz0() : a.bz0()) - start;
            for (int size = wide; size >= 1; size -= 2) {
                int at = opening(lo, hi, size, from, to, start - 1, start + deep, false);
                if (at >= 0) {
                    return new Doorway(at, start, size, deep, south ? Facing.SOUTH : Facing.NORTH);
                }
            }
        }
        return null;
    }

    private Doorway door(int from, int to) {
        return door(from, to, 1);
    }

    /** A doorway: its lowest block, how many blocks along x and z, and the side it faces. */
    record Doorway(int x, int z, int width, int length, Facing facing) {}

    /** Where a doorway of this size goes, nearest the middle of the shared wall, or -1. */
    private int opening(int lo, int hi, int size, int a, int b, int near, int far, boolean alongZ) {
        int middle = (lo + hi - size + 1) / 2;
        for (int off = 0; off <= hi - lo; off++) {
            for (int sign = 1; sign >= -1; sign -= 2) {
                int at = middle + sign * off;
                if (at < lo || at + size - 1 > hi) {
                    continue;
                }
                boolean clear = true;
                for (int i = at; i < at + size; i++) {
                    for (int side : new int[] {near, far}) {
                        clear &= !stairsAt(a, alongZ ? side : i, alongZ ? i : side);
                        clear &= !stairsAt(b, alongZ ? side : i, alongZ ? i : side);
                    }
                }
                if (clear) {
                    return at;
                }
            }
        }
        return -1;
    }

    /** Whether the block of the spot's room is taken by stairs. */
    boolean stairsAt(int spot, int x, int z) {
        for (Stairwell well : stairwells) {
            if (Integer.valueOf(spot).equals(well.holder.get(want[spot].floor()))
                    && well.blocks(x, z)) {
                return true;
            }
        }
        return false;
    }

    /** The module of the room that a corridor module beside it opens into, or -1. */
    private int inside(int spot, int x, int z) {
        Placed room = placed[spot];
        Rect rect = room.rect;
        int bx = 2 * x + 1;
        int bz = 2 * z + 1;
        boolean besideX =
                (x == rect.x0 - 1 || x == rect.x1) && bz >= room.bz0() && bz <= room.bz1();
        boolean besideZ =
                (z == rect.z0 - 1 || z == rect.z1) && bx >= room.bx0() && bx <= room.bx1();
        if (besideX) {
            int at = x < rect.x0 ? room.bx0() : room.bx1();
            return stairsAt(spot, at, bz) ? -1 : z * width + (x < rect.x0 ? rect.x0 : rect.x1 - 1);
        }
        if (besideZ) {
            int at = z < rect.z0 ? room.bz0() : room.bz1();
            return stairsAt(spot, bx, at) ? -1 : (z < rect.z0 ? rect.z0 : rect.z1 - 1) * width + x;
        }
        return -1;
    }

    /** The shortest way through free modules from one room to the other, or null. */
    private int[] corridor(int from, int to) {
        int floor = want[from].floor();
        // Below ground a corridor may wind a little further.
        int longest = wide ? 24 : underground || frames[floor] == null ? 9 : 6;
        int[] before = new int[width * length];
        int[] steps = new int[width * length];
        Arrays.fill(before, -1);
        Deque<Integer> next = new ArrayDeque<>();
        Rect rect = placed[from].rect;
        for (int z = rect.z0 - 1; z <= rect.z1; z++) {
            for (int x = rect.x0 - 1; x <= rect.x1; x++) {
                if (open(floor, x, z) && inside(from, x, z) >= 0) {
                    steps[z * width + x] = 1;
                    next.add(z * width + x);
                }
            }
        }
        while (!next.isEmpty()) {
            int at = next.remove();
            int x = at % width;
            int z = at / width;
            if (inside(to, x, z) >= 0) {
                int[] path = new int[steps[at]];
                for (int i = path.length - 1, module = at; i >= 0; i--, module = before[module]) {
                    path[i] = module;
                }
                return path;
            }
            if (steps[at] >= longest) {
                continue;
            }
            for (int side = 0; side < 4; side++) {
                int nx = x + (side == 0 ? 1 : side == 1 ? -1 : 0);
                int nz = z + (side == 2 ? 1 : side == 3 ? -1 : 0);
                if (open(floor, nx, nz) && steps[nz * width + nx] == 0) {
                    steps[nz * width + nx] = steps[at] + 1;
                    before[nz * width + nx] = at;
                    next.add(nz * width + nx);
                }
            }
        }
        return null;
    }

    /**
     * Widens rooms into floor that is left over, so that they meet the outer walls and each other
     * and few dead corners stay.
     *
     * @param most the most modules and blocks of each spot along x and z
     */
    void grow(Side[] mostX, Side[] mostZ) {
        List<Integer> spots = new ArrayList<>();
        for (int spot = 0; spot < placed.length; spot++) {
            spots.add(spot);
        }
        java.util.Collections.shuffle(spots, random);
        // Those that are to be large take the space first.
        spots.sort(
                Comparator.comparingInt(
                        spot -> rules.largest(spot) ? 0 : rules.prefersSomething(spot) ? 1 : 2));
        boolean grown = true;
        while (grown) {
            grown = false;
            for (int spot : spots) {
                for (int side = 0; side < 4; side++) {
                    grown |= grow(spot, side, mostX[spot], mostZ[spot]);
                }
            }
        }
    }

    private boolean grow(int spot, int side, Side mostX, Side mostZ) {
        Placed room = placed[spot];
        Rect rect = room.rect;
        boolean alongX = side < 2;
        Side most = alongX ? mostX : mostZ;
        int modules = alongX ? rect.x1 - rect.x0 : rect.z1 - rect.z0;
        int blocks = alongX ? room.width : room.length;
        // A room that is narrower than its modules has nothing to gain.
        if (blocks != 2 * modules - 1 || blocks + 2 > most.blocks()) {
            return false;
        }
        // The front of the entrance stays where it is.
        Rect strip =
                switch (side) {
                    case 0 -> new Rect(rect.x0 - 1, rect.z0, rect.x0, rect.z1);
                    case 1 -> new Rect(rect.x1, rect.z0, rect.x1 + 1, rect.z1);
                    case 2 -> new Rect(rect.x0, rect.z0 - 1, rect.x1, rect.z0);
                    default -> new Rect(rect.x0, rect.z1, rect.x1, rect.z1 + 1);
                };
        if (spot == entrance
                && side
                        == switch (front) {
                            case WEST -> 0;
                            case EAST -> 1;
                            case NORTH -> 2;
                            case SOUTH -> 3;
                        }) {
            return false;
        }
        Rect wider =
                new Rect(
                        Math.min(rect.x0, strip.x0),
                        Math.min(rect.z0, strip.z0),
                        Math.max(rect.x1, strip.x1),
                        Math.max(rect.z1, strip.z1));
        int floor = want[spot].floor();
        take(spot, rect, FREE);
        int wide = room.width + (alongX ? 2 : 0);
        int deep = room.length + (alongX ? 0 : 2);
        boolean fits =
                fits(spot, wider)
                        && !tooLarge(spot, wide * deep)
                        && rules.allows(spot, space(spot, wide, deep, outer(floor, wider)));
        if (fits) {
            room.rect = wider;
            if (alongX) {
                room.width += 2;
            } else {
                room.length += 2;
            }
        }
        take(spot, room.rect, spot + 1);
        return fits;
    }
}
