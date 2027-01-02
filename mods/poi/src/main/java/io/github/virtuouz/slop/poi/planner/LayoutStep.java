package io.github.virtuouz.slop.poi.planner;

import io.github.virtuouz.slop.poi.planner.data.Floors;
import io.github.virtuouz.slop.poi.planner.data.IntRange;
import io.github.virtuouz.slop.poi.planner.data.Place;
import io.github.virtuouz.slop.poi.planner.data.Size;
import io.github.virtuouz.slop.poi.planner.plan.Facing;
import io.github.virtuouz.slop.poi.planner.plan.RoomMap;
import io.github.virtuouz.slop.poi.planner.plan.Stairs;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;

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
    private static final double[] SLACK = {1.2, 1.7, 0};

    /** How often the floors are drawn anew for the sake of a rule. */
    private static final int DRAWS = 12;

    /** The share of a storey that rooms can be expected to fill. */
    private static final double FILL = 0.55;

    /** The same for a part of a large place, whose rooms are given sizes that fill it. */
    private static final double FILL_PART = 0.95;

    /** A lower floor with this many modules more than those above gets a side building. */
    private static final int SIDE_BUILDING = 8;

    /** Ground floors of more modules than this may get side buildings. */
    private static final int LARGE = 45;

    /** The most a building of a place of parts is wide and long. */
    static final int MOST_WIDE_PART = 127;

    /** How wide the stairs between large rooms of a dungeon are. */
    private static final int GREAT = 3;

    /** How often the storeys of a building with tall rooms are drawn, as fewer of them will do. */
    private static final int TALL_DRAWS = 400;

    /** Blocks from floor to floor for a building that fills its ground plan, or 0. */
    private final int storey;

    public LayoutStep() {
        this(0);
    }

    /**
     * @param storey blocks from every floor to the next. The rooms then fill the whole site, and
     *     one whose least height is more than a storey takes as many as it needs
     */
    LayoutStep(int storey) {
        this.storey = storey;
    }

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public Set<Key<?>> inputs() {
        return Set.of(Key.THEME, Key.ROOM_MAP, Key.SPOT_FACTS);
    }

    @Override
    public Set<Key<?>> outputs() {
        return Set.of(Key.VOLUMES, Key.ROOMS, Key.DOORS, Key.STAIRS, Key.OPENINGS, Key.MARKERS);
    }

    @Override
    public Optional<String> run(StepContext context) {
        RoomMap map = context.get(Key.ROOM_MAP);
        Recipe recipe = context.recipe();
        Site site = context.site();
        Size allowed = recipe.poi().size();
        int storey = this.storey > 0 ? this.storey : recipe.poi().storey();
        int most = storey > 0 ? MOST_WIDE_PART : MOST_WIDE;
        int width = (Math.min(most, Math.min(site.width(), allowed.width().max())) - 1) / 2;
        int length = (Math.min(most, Math.min(site.length(), allowed.length().max())) - 1) / 2;
        int height = Math.min(site.height(), allowed.height().max());
        if (width < 2 || length < 2 || height < LOWEST_ROOM + 2) {
            return Optional.of("there is no space for a single room");
        }
        LayoutRules rules = new LayoutRules(recipe, map, context.get(Key.SPOT_FACTS));
        Layout layout = new Layout(context, map, rules, width, length, height, storey);
        String failure = layout.measure();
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
                if (layout.write(draft)) {
                    return Optional.empty();
                }
                continue;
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
        private final int storey;

        /** How many storeys each room is high. */
        private final int[] span;

        private final LayoutRules rules;
        private final Size[] size;
        private final List<List<Draft.Side>> sidesX = new ArrayList<>();
        private final List<List<Draft.Side>> sidesZ = new ArrayList<>();

        private Levels levels;
        private int floors;

        /** The least each room must be high to keep its rules. */
        private final int[] lowest;

        /** The headroom of each floor, and the y of its floor slab. */
        private int[] headroom;

        private int[] base;

        int stuck = -1;

        /**
         * For each floor and each spot with stairs on it, the modules kept for its room, so that no
         * other room takes the space it needs beside its stairs.
         */
        private Map<Integer, Map<Integer, Draft.Rect>> claims = new TreeMap<>();

        Layout(
                StepContext context,
                RoomMap map,
                LayoutRules rules,
                int width,
                int length,
                int height,
                int storey) {
            this.rules = rules;
            this.storey = storey;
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
            lowest = new int[spots];
            span = new int[spots];
            Arrays.fill(span, 1);
        }

        private String name(int spot) {
            return "spot "
                    + spot
                    + map.spots().get(spot).room().map(room -> " (" + room + ")").orElse("");
        }

        /** The sizes each room can have. */
        String measure() {
            for (int spot = 0; spot < spots; spot++) {
                size[spot] = rules.size(spot);
                sidesX.add(sides(size[spot].width(), width));
                sidesZ.add(sides(size[spot].length(), length));
                IntRange high = size[spot].height();
                if (sidesX.get(spot).isEmpty() || sidesZ.get(spot).isEmpty()) {
                    return "the room of " + name(spot) + " is too small or too large for the site";
                }
                if (storey > 0) {
                    span[spot] = Math.max(1, (high.min() + storey) / storey);
                    continue;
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
                lowest[spot] = height(spot, false);
                if (lowest[spot] == 0) {
                    return "no size of the room of " + name(spot) + " keeps its rules";
                }
            }
            return null;
        }

        /**
         * The least height at which some size of the room keeps its rules, or is one it likes; 0 if
         * there is none.
         */
        private int height(int spot, boolean liked) {
            IntRange high = size[spot].height();
            int from = Math.max(LOWEST_ROOM, high.min());
            int to = Math.min(HIGHEST_ROOM, high.max());
            if (!rules.ruled(spot) && !liked) {
                return from;
            }
            for (int tall = from; tall <= to; tall++) {
                for (Draft.Side x : sidesX.get(spot)) {
                    for (Draft.Side z : sidesZ.get(spot)) {
                        for (int i = 0; i < 4; i++) {
                            Place.Space space =
                                    new Place.Space(
                                            x.blocks(),
                                            z.blocks(),
                                            tall,
                                            0,
                                            (i & 1) == 0,
                                            (i & 2) == 0);
                            if (rules.allows(spot, space)
                                    && (!liked || rules.liked(spot, space) > 0)) {
                                return tall;
                            }
                        }
                    }
                }
            }
            return 0;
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
            int capacity =
                    Math.max(largest, (int) (width * length * (storey > 0 ? FILL_PART : FILL)));
            int most = (height - 1) / (LOWEST_ROOM + 1);
            Floors allowed = context.recipe().poi().floors();
            int draws = DRAWS;
            if (storey > 0) {
                most = (height - 1) / storey;
                allowed = belowTheGoal(allowed);
                draws = Arrays.stream(span).max().orElse(1) > 1 ? TALL_DRAWS : DRAWS;
            }
            // Drawn again until every room is on a floor it may be on.
            String failure = "";
            double best = -1;
            for (int i = 0; i < draws && (levels == null || best >= 0 && i < 4); i++) {
                Levels.Result result = Levels.of(map, allowed, area, capacity, most, random);
                if (result.levels() == null) {
                    failure = result.failure();
                    continue;
                }
                if (storey > 0) {
                    result = new Levels.Result(lofts(result.levels(), allowed), "");
                }
                String tall = tall(result.levels());
                if (tall != null) {
                    failure = tall;
                    continue;
                }
                double liked = 0;
                int wrong = -1;
                for (int spot = 0; spot < spots; spot++) {
                    int level = result.levels().of()[spot];
                    boolean top = top(result.levels().of(), spot);
                    boolean bottom = level == result.levels().lowest();
                    if (!rules.onFloor(spot, level, top, bottom)) {
                        wrong = spot;
                    }
                    liked +=
                            rules.liked(
                                    spot,
                                    new Place.Space(0, 0, 0, level, false, false, top, bottom));
                }
                if (wrong >= 0) {
                    failure = name(wrong) + " may not be on the floor the map puts it on";
                } else if (liked > best) {
                    best = liked;
                    levels = result.levels();
                }
            }
            if (levels == null) {
                return failure;
            }
            floors = levels.highest() - levels.lowest() + 1;
            if (storey > 0) {
                int highest = levels.highest();
                for (int spot = 0; spot < spots; spot++) {
                    highest = Math.max(highest, levels.of()[spot] + span[spot] - 1);
                }
                // The storeys that only a tall room reaches into are storeys too.
                levels = new Levels(levels.of(), levels.lowest(), highest);
                floors = levels.highest() - levels.lowest() + 1;
                headroom = new int[floors];
                Arrays.fill(headroom, storey - 1);
                base = new int[floors];
                for (int floor = 0; floor < floors; floor++) {
                    base[floor] = (floor + levels.lowest()) * storey;
                }
                return null;
            }
            int[] needs = new int[floors];
            Arrays.fill(needs, LOWEST_ROOM);
            for (int spot = 0; spot < spots; spot++) {
                int floor = floor(spot);
                needs[floor] = Math.max(needs[floor], lowest[spot]);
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
            // Higher where a room would like it and there is height to spare.
            for (int spot = 0; spot < spots; spot++) {
                if (rules.prefersSomething(spot)) {
                    int more = height(spot, true) - headroom[floor(spot)];
                    if (more > 0 && more <= spare) {
                        headroom[floor(spot)] += more;
                        spare -= more;
                    }
                }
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

        /** The main route climbs to the floor of the goal, which may be high itself. */
        private Floors belowTheGoal(Floors floors) {
            int more = span[map.goal()] - 1;
            return new Floors(
                    new IntRange(
                            Math.max(0, floors.up().min() - more),
                            Math.max(0, floors.up().max() - more)),
                    floors.down());
        }

        /**
         * Beside a tall goal there is room on the storeys it reaches into, which the route never
         * climbs to. A room at the end of a side branch that has to be up there moves up.
         */
        private Levels lofts(Levels levels, Floors reached) {
            int up = context.recipe().poi().floors().up().max();
            if (reached.up().max() >= up) {
                return levels;
            }
            int[] level = levels.of().clone();
            for (int spot = 0; spot < spots; spot++) {
                int at = spot;
                List<RoomMap.Connection> ways =
                        map.connections().stream()
                                .filter(way -> way.from() == at || way.to() == at)
                                .toList();
                if (map.route().contains(spot) || ways.size() != 1) {
                    continue;
                }
                RoomMap.Connection way = ways.get(0);
                int below = way.from() == spot ? way.to() : way.from();
                int above = level[below] + 1;
                if (span[below] == 1
                        && above <= up
                        && !rules.onFloor(spot, level[spot], false, false)
                        && rules.onFloor(spot, above, above == up, false)) {
                    level[spot] = above;
                }
            }
            return new Levels(
                    level,
                    Arrays.stream(level).min().orElse(0),
                    Arrays.stream(level).max().orElse(0));
        }

        private boolean top(int[] level, int spot) {
            for (int other : level) {
                if (other >= level[spot] + span[spot]) {
                    return false;
                }
            }
            return true;
        }

        /**
         * Why the tall rooms don't fit with these storeys, or null. Stairs would have to come up
         * inside of a tall room, so none lead up from one.
         */
        private String tall(Levels levels) {
            int up = context.recipe().poi().floors().up().max();
            if (underground && storey > 0) {
                // Nothing shows above the entrance: a hall may reach as far up as the site does.
                up = Math.max(up, (height - 1) / storey - 1 + levels.lowest());
            }
            for (int spot = 0; spot < spots; spot++) {
                if (span[spot] > 1 && levels.of()[spot] + span[spot] - 1 > up) {
                    return name(spot) + " is higher than the storeys above its floor";
                }
            }
            for (RoomMap.Connection way : map.connections()) {
                int from = levels.of()[way.from()];
                int to = levels.of()[way.to()];
                if (from != to && span[from < to ? way.from() : way.to()] > 1) {
                    return "stairs would lead up from " + name(from < to ? way.from() : way.to());
                }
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
            int[] high = new int[spots];
            for (int spot = 0; spot < spots; spot++) {
                high[spot] =
                        Math.min(
                                headroom[floor(spot)] + (span[spot] - 1) * storey,
                                size[spot].height().max());
            }
            return new Draft(
                    map,
                    want,
                    rules,
                    high,
                    levels.of(),
                    span,
                    width,
                    length,
                    floors,
                    ground,
                    underground,
                    context.recipe().poi().storey() > 0,
                    wells,
                    claims,
                    front,
                    random);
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
                well.across = great(well) ? GREAT : 1;
            } else if (spiral) {
                well.kind = Stairs.SPIRAL;
            }
        }

        /** In a dungeon, stairs between two large rooms are mostly wide ones. */
        private boolean great(Stairwell well) {
            if (storey == 0) {
                return false;
            }
            for (int spot : well.holder.values()) {
                if (Math.min(widest(sidesX.get(spot)), widest(sidesZ.get(spot))) < 3 * GREAT) {
                    return false;
                }
            }
            return random.nextInt(3) > 0;
        }

        /** One large part of the building and, if the ground floor is wide, side buildings. */
        @SuppressWarnings({"unchecked", "rawtypes"}) // an array of lists
        private List<Draft.Frame>[] frames(double slack) {
            List<Draft.Frame>[] ground = new List[floors];
            int level0 = -levels.lowest();
            if (storey > 0) {
                var all = new Draft.Frame(new Draft.Rect(0, 0, width, length), levels.highest());
                Arrays.fill(ground, level0, floors, List.of(all));
                return ground;
            }
            int top = underground ? 0 : levels.highest();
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
                if (underground ? levels.of()[spot] == 0 : levels.of()[spot] >= 0) {
                    narrow = Math.max(narrow, x.get(0).modules());
                    narrowZ = Math.max(narrowZ, z.get(0).modules());
                }
            }
            if (underground) {
                // Room enough for stairs that are some way apart.
                narrow = Math.max(narrow, Math.min(width, 10));
                narrowZ = Math.max(narrowZ, Math.min(length, 10));
            }
            // Side buildings take what the lowest floors have more than those above them, so
            // that a tower stays slim over its foot.
            int low = 0;
            int upper = 0;
            for (int storeys = 1; storeys <= Math.min(2, top) && low == 0; storeys++) {
                upper = most(demand, level0 + storeys, level0 + top);
                if (most(demand, level0, level0 + storeys - 1) >= upper + SIDE_BUILDING) {
                    low = storeys;
                }
            }
            if (low == 0) {
                upper = most(demand, level0 + 1, level0 + top);
            }
            int foot = most(demand, level0, level0 + Math.max(0, low - 1));
            List<Draft.Frame> frames = new ArrayList<>();
            // Below ground the outline is only there for the way in to have a front, and roomy.
            if (underground) {
                slack = slack == 0 ? 0 : slack * 2;
            }
            if (slack == 0) {
                frames.add(new Draft.Frame(new Draft.Rect(0, 0, width, length), top));
            } else {
                int wings = 0;
                if (!underground && (low > 0 || demand[level0] > Math.max(LARGE, upper * 3 / 2))) {
                    wings = foot - upper < LARGE / 2 || random.nextInt(4) == 0 ? 1 : 2;
                }
                int inWings =
                        wings == 0
                                ? 0
                                : low > 0
                                        ? foot - upper
                                        : Math.min(
                                                demand[level0] - upper,
                                                demand[level0] * (wings == 1 ? 3 : 5) / 10);
                double area = Math.max(upper, foot - inWings) * slack;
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
                    wings(frames, wings, inWings * slack, Math.max(0, low - 1));
                }
            }
            for (int floor = level0; floor < (underground ? level0 + 1 : floors); floor++) {
                int level = floor + levels.lowest();
                ground[floor] = frames.stream().filter(frame -> frame.top() >= level).toList();
            }
            return ground;
        }

        private static int most(int[] demand, int from, int to) {
            int most = 0;
            for (int floor = from; floor <= to; floor++) {
                most = Math.max(most, demand[floor]);
            }
            return most;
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
                if (wing.x0() >= 0 && wing.z0() >= 0 && wing.x1() <= width && wing.z1() <= length) {
                    frames.add(new Draft.Frame(wing, top));
                }
            }
        }

        /** Reserves the ground plan of every stairwell, by walls and in corners if it can. */
        private boolean place(List<Stairwell> wells, List<Draft.Frame>[] ground) {
            // Those that are hardest to fit first.
            wells.sort(
                    java.util.Comparator.<Stairwell>comparingInt(
                                    well -> well.holder.containsValue(map.entrance()) ? 0 : 1)
                            .thenComparingInt(well -> -well.holder.size()));
            int[][] hops = hops(wells);
            claims = new TreeMap<>();
            List<Draft.Rect> used = new ArrayList<>();
            for (int i = 0; i < wells.size(); i++) {
                Stairwell well = wells.get(i);
                // Above ground every flight stands in the large part of the building.
                Draft.Rect area = new Draft.Rect(0, 0, width, length);
                Draft.Rect middle = area;
                for (int floor : well.holder.keySet()) {
                    if (ground[floor] != null) {
                        middle = ground[floor].get(0).area();
                        area = underground ? area : middle;
                    }
                }
                // If nowhere is near enough to the stairs it shares rooms' doors with, a corridor
                // may still make up for it.
                if (!put(well, area, middle, ground, wells, used, hops[i])
                        && !ladder(well, area, middle, ground, wells, used, hops[i])
                        && !put(well, area, middle, ground, wells, used, new int[i])) {
                    return false;
                }
                used.add(Draft.footprint(well));
            }
            return true;
        }

        private boolean ladder(
                Stairwell well,
                Draft.Rect area,
                Draft.Rect middle,
                List<Draft.Frame>[] ground,
                List<Stairwell> wells,
                List<Draft.Rect> used,
                int[] hops) {
            if (well.kind.equals(Stairs.LADDER)) {
                return false;
            }
            well.kind = Stairs.LADDER;
            return put(well, area, middle, ground, wells, used, hops);
        }

        /**
         * For every two stairwells, the fewest doors on one floor from a room of the one to another
         * room of the other; 0 if there is no such way.
         */
        private int[][] hops(List<Stairwell> wells) {
            int[][] hops = new int[wells.size()][wells.size()];
            List<RoomMap.Connection> flat =
                    map.connections().stream()
                            .filter(way -> floor(way.from()) == floor(way.to()))
                            .toList();
            for (int a = 0; a < wells.size(); a++) {
                for (var held : wells.get(a).holder.entrySet()) {
                    if (held.getValue() < 0) {
                        continue;
                    }
                    int[] from = MapFacts.distances(spots, flat, held.getValue(), -1);
                    for (int b = 0; b < wells.size(); b++) {
                        Integer other = wells.get(b).holder.get(held.getKey());
                        if (other != null
                                && other >= 0
                                && from[other] > 0
                                && (hops[a][b] == 0 || from[other] < hops[a][b])) {
                            hops[a][b] = from[other];
                        }
                    }
                }
            }
            return hops;
        }

        /** One of the places the stairwell can go, corners and walls before the open floor. */
        private boolean put(
                Stairwell well,
                Draft.Rect area,
                Draft.Rect middle,
                List<Draft.Frame>[] ground,
                List<Stairwell> wells,
                List<Draft.Rect> used,
                int[] hops) {
            int sizeX = 1;
            int sizeZ = 1;
            boolean alongX = false;
            if (well.kind.equals(Stairs.SPIRAL)) {
                sizeX = 3;
                sizeZ = 3;
            } else if (well.kind.equals(Stairs.STRAIGHT)) {
                alongX = random.nextBoolean();
                sizeX = alongX ? climb(well) + 2 : well.across;
                sizeZ = alongX ? well.across : climb(well) + 2;
            }
            record At(int x, int z, double cost) {}
            List<At> places = new ArrayList<>();
            // Footprints start on odd blocks, the first ones inside a room.
            for (int x = area.x0(); x <= area.x1() - 1 - sizeX / 2; x++) {
                for (int z = area.z0(); z <= area.z1() - 1 - sizeZ / 2; z++) {
                    Draft.Rect rect = modules(x, z, sizeX, sizeZ);
                    if (rect.x1() > area.x1()
                            || rect.z1() > area.z1()
                            || !reachable(well, rect, middle, wells, used, hops)) {
                        continue;
                    }
                    int walls =
                            (rect.x0() == middle.x0() || rect.x1() == middle.x1() ? 1 : 0)
                                    + (rect.z0() == middle.z0() || rect.z1() == middle.z1()
                                            ? 1
                                            : 0);
                    double cost = random.nextDouble() * 8 - 2 * walls;
                    // Near the other stairs, and near the middle where nothing else holds them.
                    for (int i = 0; i < used.size(); i++) {
                        cost += 0.3 * apart(rect, used.get(i));
                    }
                    int offX = Math.abs(rect.x0() + rect.x1() - middle.x0() - middle.x1());
                    int offZ = Math.abs(rect.z0() + rect.z1() - middle.z0() - middle.z1());
                    places.add(new At(x, z, cost + 0.15 * (offX + offZ)));
                }
            }
            places.sort(java.util.Comparator.comparingDouble(At::cost));
            int wide = sizeX;
            int deep = sizeZ;
            At chosen =
                    places.stream()
                            .filter(at -> claim(well, modules(at.x(), at.z(), wide, deep), ground))
                            .findFirst()
                            .orElse(null);
            if (chosen == null) {
                return false;
            }
            int bestX = chosen.x();
            int bestZ = chosen.z();
            well.x0 = 2 * bestX + 1;
            well.z0 = 2 * bestZ + 1;
            well.x1 = well.x0 + sizeX - 1;
            well.z1 = well.z0 + sizeZ - 1;
            well.facing =
                    switch (well.kind) {
                        case Stairs.STRAIGHT ->
                                random.nextBoolean()
                                        ? alongX ? Facing.WEST : Facing.NORTH
                                        : alongX ? Facing.EAST : Facing.SOUTH;
                        // A ladder has its back to the nearest side.
                        default ->
                                bestX == middle.x0()
                                        ? Facing.EAST
                                        : bestX == middle.x1() - 1
                                                ? Facing.WEST
                                                : bestZ == middle.z0()
                                                        ? Facing.SOUTH
                                                        : Facing.NORTH;
                    };
            return true;
        }

        /** The modules a footprint takes, as {@link Draft#footprint} counts them. */
        private static Draft.Rect modules(int x, int z, int sizeX, int sizeZ) {
            return new Draft.Rect(x, z, (2 * x + sizeX) / 2 + 1, (2 * z + sizeZ) / 2 + 1);
        }

        /**
         * Keeps room beside the stairs for each spot that holds them, if there is any left; says
         * whether there was, for all of them.
         */
        private boolean claim(Stairwell well, Draft.Rect rect, List<Draft.Frame>[] ground) {
            Map<Integer, Draft.Rect> made = new TreeMap<>();
            for (var held : well.holder.entrySet()) {
                int floor = held.getKey();
                int spot = held.getValue();
                if (spot < 0) {
                    // A shaft only needs its own modules.
                    if (claimed(floor, spot, rect)) {
                        return false;
                    }
                    continue;
                }
                Draft.Rect before = claims.getOrDefault(floor, Map.of()).get(spot);
                Draft.Rect all = before == null ? rect : join(before, rect);
                int least = well.kind.equals(Stairs.SPIRAL) ? 3 : 2;
                int wide = Math.max(all.x1() - all.x0(), least);
                int deep = Math.max(all.z1() - all.z0(), least);
                if (wide > sidesX.get(spot).get(sidesX.get(spot).size() - 1).modules()
                        || deep > sidesZ.get(spot).get(sidesZ.get(spot).size() - 1).modules()) {
                    return false;
                }
                Draft.Rect found = null;
                for (int x = all.x1() - wide; x <= all.x0() && found == null; x++) {
                    for (int z = all.z1() - deep; z <= all.z0() && found == null; z++) {
                        Draft.Rect around = new Draft.Rect(x, z, x + wide, z + deep);
                        if (inside(around, ground[floor]) && !claimed(floor, spot, around)) {
                            found = around;
                        }
                    }
                }
                if (found == null) {
                    return false;
                }
                made.put(floor, found);
            }
            well.holder.forEach((floor, spot) ->
                    claims.computeIfAbsent(floor, key -> new TreeMap<>())
                            .put(
                                    // Shafts don't share an entry.
                                    spot < 0
                                            ? Stairwell.SHAFT - 1 - claims.get(floor).size()
                                            : spot,
                                    spot < 0 ? rect : made.get(floor)));
            return true;
        }

        private boolean claimed(int floor, int spot, Draft.Rect rect) {
            return claims.getOrDefault(floor, Map.of()).entrySet().stream()
                    .anyMatch(entry -> entry.getKey() != spot && entry.getValue().meets(rect));
        }

        private boolean inside(Draft.Rect rect, List<Draft.Frame> frames) {
            if (frames != null) {
                return frames.stream().anyMatch(frame -> frame.area().covers(rect));
            }
            return rect.x0() >= 0 && rect.z0() >= 0 && rect.x1() <= width && rect.z1() <= length;
        }

        private static Draft.Rect join(Draft.Rect a, Draft.Rect b) {
            return new Draft.Rect(
                    Math.min(a.x0(), b.x0()),
                    Math.min(a.z0(), b.z0()),
                    Math.max(a.x1(), b.x1()),
                    Math.max(a.z1(), b.z1()));
        }

        /** Modules between two rects, along both axes together. */
        private static int apart(Draft.Rect a, Draft.Rect b) {
            return Math.max(0, Math.max(b.x0() - a.x1(), a.x0() - b.x1()))
                    + Math.max(0, Math.max(b.z0() - a.z1(), a.z0() - b.z1()));
        }

        /** Whether the rooms of the stairwell can be large and near enough for what they touch. */
        private boolean reachable(
                Stairwell well,
                Draft.Rect rect,
                Draft.Rect middle,
                List<Stairwell> wells,
                List<Draft.Rect> used,
                int[] hops) {
            for (int i = 0; i < used.size(); i++) {
                if (rect.meets(used.get(i))
                        || hops[i] > 0 && apart(rect, used.get(i)) > 3 * hops[i] - 1) {
                    return false;
                }
            }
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
                                case NORTH ->
                                        rect.z1() - middle.z0() > z || rect.z0() < middle.z0();
                                case SOUTH ->
                                        middle.z1() - rect.z0() > z || rect.z1() > middle.z1();
                                case WEST -> rect.x1() - middle.x0() > x || rect.x0() < middle.x0();
                                case EAST -> middle.x1() - rect.x0() > x || rect.x1() > middle.x1();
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
                                || Math.max(rect.z1(), other.z1()) - Math.min(rect.z0(), other.z0())
                                        > z) {
                            return false;
                        }
                    }
                }
            }
            return true;
        }

        /** Turns a finished draft into the parts of the plan. */
        boolean write(Draft draft) {
            Draft.Side[] mostX = new Draft.Side[spots];
            Draft.Side[] mostZ = new Draft.Side[spots];
            for (int spot = 0; spot < spots; spot++) {
                mostX[spot] = sidesX.get(spot).get(sidesX.get(spot).size() - 1);
                mostZ[spot] = sidesZ.get(spot).get(sidesZ.get(spot).size() - 1);
            }
            draft.grow(mostX, mostZ);
            return new Writer(
                            context,
                            map,
                            draft,
                            rules,
                            levels,
                            headroom,
                            base,
                            size,
                            height,
                            storey > 0)
                    .write();
        }
    }
}
