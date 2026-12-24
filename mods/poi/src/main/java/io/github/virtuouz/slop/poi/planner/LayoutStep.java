package io.github.virtuouz.slop.poi.planner;

import io.github.virtuouz.slop.poi.planner.data.IntRange;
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
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.Set;

/**
 * Turns the room map into space. Each spot gets a floor, then the stairwells are reserved, then the
 * rooms are fitted in around them, side by side where the map connects them or with a corridor
 * between them. Every connection becomes a door or a flight of stairs, and there are no others.
 *
 * <p>Above ground the rooms are fitted into one large part of a building and up to two side
 * buildings, which become the volumes. Below ground there is no outer shape.
 *
 * <p>Positions have their x and z from the site's corner. y is 0 in the entrance floor's floor, and
 * a room's inside starts one above.
 */
public final class LayoutStep implements Step {
    public static final String NAME = "layout";

    /** The most a place is wide and long, in blocks. */
    public static final int MOST_WIDE = 48;

    /** The least headroom of a room, and the most it can have. */
    public static final int LOWEST_ROOM = 3;

    public static final int HIGHEST_ROOM = 7;

    /** What floors are high where nothing asks for more or less. */
    private static final int USUAL_ROOM = 4;

    private static final String UNDERGROUND = "slop_poi:underground";

    /** How much more floor than the rooms need each try gives them. The last has all there is. */
    private static final double[] SLACK = {1.1, 1.4, 1.9, 0};

    /** The share of a storey that rooms can be expected to fill. */
    private static final double FILL = 0.55;

    /** Ground floors of more modules than this may get side buildings. */
    private static final int LARGE = 45;

    private final RoomSizes sizes;

    public LayoutStep() {
        this(RoomSizes.OF_TYPE);
    }

    public LayoutStep(RoomSizes sizes) {
        this.sizes = sizes;
    }

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public Set<Key<?>> inputs() {
        return Set.of(Key.ROOM_MAP);
    }

    @Override
    public Set<Key<?>> outputs() {
        return Set.of(Key.VOLUMES, Key.ROOMS, Key.DOORS, Key.STAIRS, Key.OPENINGS);
    }

    @Override
    public Optional<String> run(StepContext context) {
        RoomMap map = context.get(Key.ROOM_MAP);
        Recipe recipe = context.recipe();
        Site site = context.site();
        Size allowed = recipe.poi().size();
        int width = (Math.min(MOST_WIDE, Math.min(site.width(), allowed.width().max())) - 1) / 2;
        int length = (Math.min(MOST_WIDE, Math.min(site.length(), allowed.length().max())) - 1) / 2;
        int height = Math.min(site.height(), allowed.height().max());
        if (width < 2 || length < 2 || height < LOWEST_ROOM + 2) {
            return Optional.of("there is no space for a single room");
        }
        Layout layout = new Layout(context, map, width, length, height);
        String failure = layout.measure(sizes);
        if (failure == null) {
            failure = layout.storeys();
        }
        if (failure != null) {
            return Optional.of(failure);
        }
        for (int variant = 0; variant < SLACK.length; variant++) {
            Draft draft = layout.draft(SLACK[variant]);
            if (draft == null) {
                continue;
            }
            if (draft.solve()) {
                layout.write(draft);
                return Optional.empty();
            }
            layout.stuck = draft.stuckAt;
        }
        return Optional.of(layout.reason());
    }

    /** One run of the step. Floors are counted from the lowest one here. */
    private static final class Layout {
        private final StepContext context;
        private final RoomMap map;
        private final Random random;
        private final int width;
        private final int length;
        private final int height;
        private final boolean underground;
        private final Facing front;
        private final int spots;

        private final Size[] size;
        private final List<List<Draft.Side>> sidesX = new ArrayList<>();
        private final List<List<Draft.Side>> sidesZ = new ArrayList<>();

        private Levels levels;
        private int floors;

        /** The headroom of each floor, and the y of its floor slab. */
        private int[] headroom;

        private int[] base;

        int stuck = -1;

        Layout(StepContext context, RoomMap map, int width, int length, int height) {
            this.context = context;
            this.map = map;
            this.random = context.random();
            this.width = width;
            this.length = length;
            this.height = height;
            underground = context.site().kind().equals(UNDERGROUND);
            front = context.site().entrance();
            spots = map.spots().size();
            size = new Size[spots];
        }

        private String name(int spot) {
            return "spot "
                    + spot
                    + map.spots().get(spot).room().map(room -> " (" + room + ")").orElse("");
        }

        /** The sizes each room can have. */
        String measure(RoomSizes sizes) {
            for (int spot = 0; spot < spots; spot++) {
                size[spot] = sizes.of(context.recipe(), map, spot);
                sidesX.add(sides(size[spot].width(), width));
                sidesZ.add(sides(size[spot].length(), length));
                IntRange high = size[spot].height();
                if (sidesX.get(spot).isEmpty() || sidesZ.get(spot).isEmpty()) {
                    return "the room of " + name(spot) + " is too small or too large for the site";
                }
                if (high.max() < LOWEST_ROOM || high.min() > HIGHEST_ROOM) {
                    return "the room of "
                            + name(spot)
                            + " can't be between "
                            + LOWEST_ROOM
                            + " and "
                            + HIGHEST_ROOM
                            + " high";
                }
            }
            return null;
        }

        /** Narrowest first. A range of one even number gets a thicker wall on one side. */
        private static List<Draft.Side> sides(IntRange range, int most) {
            List<Draft.Side> sides = new ArrayList<>();
            int min = Math.max(range.min(), LOWEST_ROOM);
            for (int modules = (min + 2) / 2; modules <= most; modules++) {
                int blocks = Math.min(2 * modules - 1, range.max());
                if (blocks < min) {
                    break;
                }
                sides.add(new Draft.Side(modules, blocks));
                if (blocks >= range.max()) {
                    break;
                }
            }
            return sides;
        }

        /** Which floor each spot is on, and how high the floors are. */
        String storeys() {
            int[] area = new int[spots];
            int largest = 0;
            for (int spot = 0; spot < spots; spot++) {
                area[spot] = sidesX.get(spot).get(0).modules() * sidesZ.get(spot).get(0).modules();
                largest = Math.max(largest, area[spot]);
            }
            int capacity = Math.max(largest, (int) (width * length * FILL));
            int most = (height - 1) / (LOWEST_ROOM + 1);
            Levels.Result result =
                    Levels.of(
                            map,
                            context.recipe().poi().floors(),
                            area,
                            capacity,
                            most,
                            random);
            if (result.levels() == null) {
                return result.failure();
            }
            levels = result.levels();
            floors = levels.highest() - levels.lowest() + 1;
            int[] needs = new int[floors];
            Arrays.fill(needs, LOWEST_ROOM);
            for (int spot = 0; spot < spots; spot++) {
                int floor = floor(spot);
                needs[floor] = Math.max(needs[floor], size[spot].height().min());
            }
            headroom = new int[floors];
            int spare = height - 1 - Arrays.stream(needs).map(high -> high + 1).sum();
            if (spare < 0) {
                return "the floors are higher than the site allows";
            }
            for (int floor = 0; floor < floors; floor++) {
                int more = Math.min(spare, Math.max(0, USUAL_ROOM - needs[floor]));
                headroom[floor] = needs[floor] + more;
                spare -= more;
            }
            base = new int[floors];
            int ground = -levels.lowest();
            for (int floor = ground + 1; floor < floors; floor++) {
                base[floor] = base[floor - 1] + headroom[floor - 1] + 1;
            }
            for (int floor = ground - 1; floor >= 0; floor--) {
                base[floor] = base[floor + 1] - headroom[floor] - 1;
            }
            return null;
        }

        private int floor(int spot) {
            return levels.of()[spot] - levels.lowest();
        }

        String reason() {
            if (stuck < 0) {
                return "there is no room for the stairs";
            }
            return "no room for "
                    + name(stuck)
                    + " on floor "
                    + levels.of()[stuck]
                    + " beside what it connects to";
        }

        /** The outline and the stairwells of one try, or null if the stairs don't go in. */
        Draft draft(double slack) {
            List<Stairwell> wells = stairwells();
            List<Draft.Frame>[] ground = frames(slack);
            if (!place(wells, ground)) {
                return null;
            }
            Draft.Want[] want = new Draft.Want[spots];
            for (int spot = 0; spot < spots; spot++) {
                want[spot] = new Draft.Want(floor(spot), sidesX.get(spot), sidesZ.get(spot));
            }
            return new Draft(map, want, width, length, floors, ground, wells, front, random);
        }

        /** Which flights there are and which of them stand on top of each other. */
        private List<Stairwell> stairwells() {
            record Climb(Stairwell.Flight flight, int lower, int upper) {}
            List<Climb> climbs = new ArrayList<>();
            for (int i = 0; i < map.connections().size(); i++) {
                RoomMap.Connection way = map.connections().get(i);
                if (floor(way.from()) != floor(way.to())) {
                    boolean up = floor(way.from()) < floor(way.to());
                    int lower = up ? way.from() : way.to();
                    int upper = up ? way.to() : way.from();
                    climbs.add(
                            new Climb(
                                    new Stairwell.Flight(i, floor(lower), floor(upper)),
                                    lower,
                                    upper));
                }
            }
            climbs.sort(java.util.Comparator.comparingInt(climb -> climb.flight().lower()));
            List<Stairwell> wells = new ArrayList<>();
            for (Climb climb : climbs) {
                Stairwell well =
                        wells.stream()
                                .filter(other ->
                                        other.takes(climb.flight(), climb.lower(), climb.upper()))
                                .findFirst()
                                .orElse(null);
                if (well == null) {
                    well = new Stairwell();
                    wells.add(well);
                }
                well.add(climb.flight(), climb.lower(), climb.upper());
            }
            wells.forEach(this::choose);
            return wells;
        }

        /** How many blocks a straight flight of this stairwell has to climb, at most. */
        private int climb(Stairwell well) {
            return well.flights.stream()
                    .mapToInt(flight -> base[flight.upper()] - base[flight.lower()])
                    .max()
                    .orElse(0);
        }

        private int widest(List<Draft.Side> sides) {
            return sides.get(sides.size() - 1).blocks();
        }

        /** Stairs that every room of the stairwell has space for; a ladder always does. */
        private void choose(Stairwell well) {
            well.kind = Stairs.LADDER;
            boolean sly =
                    well.flights.stream()
                            .map(flight -> map.connections().get(flight.connection()).mark())
                            .anyMatch(mark ->
                                    mark == RoomMap.Mark.SECRET || mark == RoomMap.Mark.SHORTCUT);
            if (well.passesFloors() || sly) {
                return;
            }
            boolean straight = true;
            boolean spiral = true;
            for (int spot : well.holder.values()) {
                int x = widest(sidesX.get(spot));
                int z = widest(sidesZ.get(spot));
                spiral &= x >= 5 && z >= 5;
                straight &= Math.min(x, z) >= 3 && Math.max(x, z) >= climb(well) + 2;
            }
            if (straight && (!spiral || random.nextBoolean())) {
                well.kind = Stairs.STRAIGHT;
            } else if (spiral) {
                well.kind = Stairs.SPIRAL;
            }
        }

        /** One large part of the building and, if the ground floor is wide, side buildings. */
        @SuppressWarnings({"unchecked", "rawtypes"}) // an array of lists
        private List<Draft.Frame>[] frames(double slack) {
            List<Draft.Frame>[] ground = new List[floors];
            if (underground || levels.highest() < 0) {
                return ground;
            }
            int top = levels.highest();
            int[] demand = new int[floors];
            int narrow = 2;
            int narrowZ = 2;
            for (int spot = 0; spot < spots; spot++) {
                List<Draft.Side> x = sidesX.get(spot);
                List<Draft.Side> z = sidesZ.get(spot);
                // Between the smallest and the next size, as rooms grow into what is left.
                demand[floor(spot)] +=
                        x.get(Math.min(1, x.size() - 1)).modules()
                                * z.get(Math.min(1, z.size() - 1)).modules();
                if (levels.of()[spot] >= 0) {
                    narrow = Math.max(narrow, x.get(0).modules());
                    narrowZ = Math.max(narrowZ, z.get(0).modules());
                }
            }
            int level0 = -levels.lowest();
            int upper = 0;
            for (int floor = level0 + 1; floor < floors; floor++) {
                upper = Math.max(upper, demand[floor]);
            }
            List<Draft.Frame> frames = new ArrayList<>();
            if (slack == 0) {
                frames.add(new Draft.Frame(new Draft.Rect(0, 0, width, length), top));
            } else {
                int wings = 0;
                if (demand[level0] > Math.max(LARGE, upper * 3 / 2)) {
                    wings = random.nextInt(4) == 0 ? 1 : 2;
                }
                int inWings =
                        wings == 0
                                ? 0
                                : Math.min(
                                        demand[level0] - upper,
                                        demand[level0] * (wings == 1 ? 3 : 5) / 10);
                double area = Math.max(upper, demand[level0] - inWings) * slack;
                double aspect = 1 + random.nextDouble() * 0.7;
                int w = (int) Math.round(Math.sqrt(area * aspect));
                int l = (int) Math.ceil(area / Math.max(1, w));
                if (random.nextBoolean()) {
                    int swap = w;
                    w = l;
                    l = swap;
                }
                w = Math.min(width, Math.max(narrow, w));
                l = Math.min(length, Math.max(narrowZ, (int) Math.ceil(area / w)));
                int x0 = (width - w) / 2;
                int z0 = (length - l) / 2;
                frames.add(new Draft.Frame(new Draft.Rect(x0, z0, x0 + w, z0 + l), top));
                if (wings > 0) {
                    wings(frames, wings, inWings * slack, Math.min(top, 0));
                }
            }
            for (int floor = level0; floor < floors; floor++) {
                int level = floor + levels.lowest();
                ground[floor] = frames.stream().filter(frame -> frame.top() >= level).toList();
            }
            return ground;
        }

        /** Side buildings, to the left and right as seen from the front. */
        private void wings(List<Draft.Frame> frames, int wings, double area, int top) {
            Draft.Rect main = frames.get(0).area();
            boolean alongX = front == Facing.NORTH || front == Facing.SOUTH;
            int side = alongX ? main.z1() - main.z0() : main.x1() - main.x0();
            int room = alongX ? main.x0() : main.z0();
            int deep = Math.max(Math.min(3, side), side * (6 + random.nextInt(3)) / 10);
            int out = Math.min(room, Math.max(3, (int) Math.ceil(area / wings / deep)));
            if (out < 2) {
                return;
            }
            // Flush with the back or in the middle of the side.
            boolean middle = random.nextBoolean();
            boolean backIsLow = front == Facing.SOUTH || front == Facing.EAST;
            int from = middle ? (side - deep) / 2 : backIsLow ? 0 : side - deep;
            int first = random.nextInt(2);
            for (int i = 0; i < wings; i++) {
                boolean low = (first + i) % 2 == 0;
                Draft.Rect wing;
                if (alongX) {
                    int x0 = low ? main.x0() - out : main.x1();
                    wing = new Draft.Rect(x0, main.z0() + from, x0 + out, main.z0() + from + deep);
                } else {
                    int z0 = low ? main.z0() - out : main.z1();
                    wing = new Draft.Rect(main.x0() + from, z0, main.x0() + from + deep, z0 + out);
                }
                if (wing.x0() >= 0
                        && wing.z0() >= 0
                        && wing.x1() <= width
                        && wing.z1() <= length) {
                    frames.add(new Draft.Frame(wing, top));
                }
            }
        }

        /** Reserves the ground plan of every stairwell, by walls and in corners if it can. */
        private boolean place(List<Stairwell> wells, List<Draft.Frame>[] ground) {
            List<Draft.Rect> used = new ArrayList<>();
            for (Stairwell well : wells) {
                // Above ground every flight stands in the large part of the building.
                Draft.Rect area = new Draft.Rect(0, 0, width, length);
                for (int floor : well.holder.keySet()) {
                    if (ground[floor] != null) {
                        area = ground[floor].get(0).area();
                    }
                }
                boolean placed = false;
                for (int i = 0; i < 40 && !placed; i++) {
                    placed = put(well, area, wells, used, i < 30);
                }
                if (!placed) {
                    return false;
                }
                used.add(Draft.footprint(well));
            }
            return true;
        }

        private int along(int from, int to, boolean atAWall) {
            if (to <= from) {
                return from;
            }
            if (atAWall && random.nextInt(4) > 0) {
                return random.nextBoolean() ? from : to;
            }
            return from + random.nextInt(to - from + 1);
        }

        private boolean put(
                Stairwell well,
                Draft.Rect area,
                List<Stairwell> wells,
                List<Draft.Rect> used,
                boolean atAWall) {
            int sizeX = 1;
            int sizeZ = 1;
            boolean alongX = false;
            if (well.kind.equals(Stairs.SPIRAL)) {
                sizeX = 3;
                sizeZ = 3;
            } else if (well.kind.equals(Stairs.STRAIGHT)) {
                alongX = random.nextBoolean();
                sizeX = alongX ? climb(well) + 2 : 1;
                sizeZ = alongX ? 1 : climb(well) + 2;
            }
            // Footprints start on odd blocks, the first ones inside a room.
            int lastX = area.x1() - 1 - sizeX / 2;
            int lastZ = area.z1() - 1 - sizeZ / 2;
            if (lastX < area.x0() || lastZ < area.z0()) {
                well.kind = Stairs.LADDER;
                return false;
            }
            int x = along(area.x0(), lastX, atAWall);
            int z = along(area.z0(), lastZ, atAWall);
            well.x0 = 2 * x + 1;
            well.z0 = 2 * z + 1;
            well.x1 = well.x0 + sizeX - 1;
            well.z1 = well.z0 + sizeZ - 1;
            well.facing =
                    switch (well.kind) {
                        case Stairs.STRAIGHT ->
                                random.nextBoolean()
                                        ? alongX ? Facing.WEST : Facing.NORTH
                                        : alongX ? Facing.EAST : Facing.SOUTH;
                        default ->
                                x == area.x0()
                                        ? Facing.EAST
                                        : x == lastX
                                                ? Facing.WEST
                                                : z == area.z0() ? Facing.SOUTH : Facing.NORTH;
                    };
            Draft.Rect rect = Draft.footprint(well);
            if (rect.x1() > area.x1() || rect.z1() > area.z1()) {
                return false;
            }
            if (used.stream().anyMatch(rect::meets)) {
                return false;
            }
            return reachable(well, rect, area, wells, used);
        }

        /** Whether the rooms of the stairwell can be large enough for what else they touch. */
        private boolean reachable(
                Stairwell well,
                Draft.Rect rect,
                Draft.Rect area,
                List<Stairwell> wells,
                List<Draft.Rect> used) {
            for (int spot : well.holder.values()) {
                if (spot < 0) {
                    continue;
                }
                int x = sidesX.get(spot).get(sidesX.get(spot).size() - 1).modules();
                int z = sidesZ.get(spot).get(sidesZ.get(spot).size() - 1).modules();
                if (rect.x1() - rect.x0() > x || rect.z1() - rect.z0() > z) {
                    return false;
                }
                // The entrance has to reach from its stairs to the front.
                if (spot == map.entrance()) {
                    boolean far =
                            switch (front) {
                                case NORTH -> rect.z1() - area.z0() > z;
                                case SOUTH -> area.z1() - rect.z0() > z;
                                case WEST -> rect.x1() - area.x0() > x;
                                case EAST -> area.x1() - rect.x0() > x;
                            };
                    if (far) {
                        return false;
                    }
                }
                // One room with two stairwells has to span both.
                for (int i = 0; i < used.size(); i++) {
                    if (wells.get(i).holder.containsValue(spot)) {
                        Draft.Rect other = used.get(i);
                        if (Math.max(rect.x1(), other.x1()) - Math.min(rect.x0(), other.x0()) > x
                                || Math.max(rect.z1(), other.z1())
                                                - Math.min(rect.z0(), other.z0())
                                        > z) {
                            return false;
                        }
                    }
                }
            }
            return true;
        }

        /** Turns a finished draft into the parts of the plan. */
        void write(Draft draft) {
            Draft.Side[] mostX = new Draft.Side[spots];
            Draft.Side[] mostZ = new Draft.Side[spots];
            for (int spot = 0; spot < spots; spot++) {
                mostX[spot] = sidesX.get(spot).get(sidesX.get(spot).size() - 1);
                mostZ[spot] = sidesZ.get(spot).get(sidesZ.get(spot).size() - 1);
            }
            draft.grow(mostX, mostZ);
            new Writer(context, map, draft, levels, headroom, base, size, height, random).write();
        }
    }
}
