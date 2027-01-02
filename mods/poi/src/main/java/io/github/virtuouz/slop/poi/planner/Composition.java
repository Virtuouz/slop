package io.github.virtuouz.slop.poi.planner;

import io.github.virtuouz.slop.poi.planner.data.Floors;
import io.github.virtuouz.slop.poi.planner.data.IntRange;
import io.github.virtuouz.slop.poi.planner.data.Parts;
import io.github.virtuouz.slop.poi.planner.data.Place;
import io.github.virtuouz.slop.poi.planner.data.Poi;
import io.github.virtuouz.slop.poi.planner.data.Purpose;
import io.github.virtuouz.slop.poi.planner.data.Rule;
import io.github.virtuouz.slop.poi.planner.data.SiteRules;
import io.github.virtuouz.slop.poi.planner.data.Size;
import io.github.virtuouz.slop.poi.planner.plan.Box;
import io.github.virtuouz.slop.poi.planner.plan.Door;
import io.github.virtuouz.slop.poi.planner.plan.Facing;
import io.github.virtuouz.slop.poi.planner.plan.Grounds;
import io.github.virtuouz.slop.poi.planner.plan.Opening;
import io.github.virtuouz.slop.poi.planner.plan.Plan;
import io.github.virtuouz.slop.poi.planner.plan.Pos;
import io.github.virtuouz.slop.poi.planner.plan.Room;
import io.github.virtuouz.slop.poi.planner.plan.RoomMap;
import io.github.virtuouz.slop.poi.planner.plan.SpotFacts;
import io.github.virtuouz.slop.poi.planner.plan.Stairs;
import io.github.virtuouz.slop.poi.planner.plan.Volume;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Random;

/**
 * One try at a place made of parts. All of it is planned with the front to the south and turned at
 * the end. First every part gets its size, storeys and spot, then each is planned by the steps for
 * a single building and joined to what stands already.
 */
final class Composition {
    /** How often a part is drawn before the whole try is given up. */
    private static final int DRAWS = 6;

    /** How often a spot in the yard is drawn for a scattered part. */
    private static final int SPOTS = 60;

    /** Free ground around a scattered part. */
    private static final int APART = 5;

    /** How far apart posts on a wall are, about, and those in a yard. */
    private static final int BETWEEN_POSTS = 14;

    private static final String SURFACE = "slop_poi:surface";

    /** A building: its ground plan and storeys first, then what is in it. */
    private static final class Built {
        final String name;
        final Parts.Part file;

        /** The outer walls, with the lowest floor and the roof. */
        final Box box;

        /** The floor block of its entrance. */
        final int y;

        final Floors floors;

        /** The side its own way in faces. */
        final Facing front;

        /** What it lies by, and what it is entered from; null for the yard. */
        final Built parent;

        final Built from;

        /** Whether it stands on the yard and takes ground away from it. */
        final boolean grounded;

        Plan plan;
        int first;

        Built(
                String name,
                Parts.Part file,
                Box box,
                int y,
                Floors floors,
                Facing front,
                Built parent,
                Built from,
                boolean grounded) {
            this.name = name;
            this.file = file;
            this.box = box;
            this.y = y;
            this.floors = floors;
            this.front = front;
            this.parent = parent;
            this.from = from;
            this.grounded = grounded;
        }

        int roof() {
            return Joints.endY(box) - 1;
        }

        String look() {
            return file.look().orElse(name);
        }
    }

    private final StepContext context;
    private final Recipe recipe;
    private final Parts file;
    private final Random random;
    private final Turn turn;
    private final int width;
    private final int length;
    private final int storey;
    private final int height;

    /** Blocks from the edge of the site to the outside of the wall. */
    private int inset;

    /** The inside of the wall: x0, z0, x1, z1, the ends not included. */
    private int[] yard;

    private final List<Built> parts = new ArrayList<>();
    private final Joints joints = new Joints();

    private final List<RoomMap.Spot> spots = new ArrayList<>();
    private final List<RoomMap.Connection> ways = new ArrayList<>();
    private final List<Room> rooms = new ArrayList<>();
    private final List<Door> doors = new ArrayList<>();
    private final List<Stairs> stairs = new ArrayList<>();
    private final List<Opening> openings = new ArrayList<>();
    private final List<Grounds.Open> open = new ArrayList<>();
    private final List<Box> walls = new ArrayList<>();
    private final List<Grounds.Post> posts = new ArrayList<>();

    /** The ground, as the front in the south sees it: the floor block's y of each column. */
    private final List<Integer> land;

    /** Where feet are in each column of the site, for a yard on a slope; else null. */
    private int[] slope;

    private int yardSpot;

    Composition(StepContext context) {
        this.context = context;
        recipe = context.recipe();
        file = recipe.assembly().orElseThrow().file();
        random = context.random();
        Site site = context.site();
        boolean turned = site.entrance() == Facing.EAST || site.entrance() == Facing.WEST;
        width = turned ? site.length() : site.width();
        length = turned ? site.width() : site.length();
        turn = Turn.to(site.entrance(), width, length);
        land = turn.back(site.ground());
        storey = file.storey();
        height = site.height();
    }

    /** Null, or why it didn't work. */
    String compose() {
        String failure = outlines();
        if (failure == null) {
            failure = clashes();
        }
        if (failure != null) {
            return failure;
        }
        ground();
        yardSpot = spot(file.yard().room());
        for (Built part : parts) {
            failure = build(part);
            if (failure != null) {
                return part.name + ": " + failure;
            }
        }
        failure = wall();
        if (failure == null) {
            failure = tops();
        }
        if (failure == null) {
            failure = moreWays();
        }
        return failure;
    }

    private int spot(String room) {
        spots.add(new RoomMap.Spot(spots.size(), Optional.of(room)));
        return spots.size() - 1;
    }

    private int between(IntRange range) {
        return range.min() + random.nextInt(range.max() - range.min() + 1);
    }

    /** Rooms sit on a grid of two blocks between walls, so buildings are an odd number wide. */
    private int odd(IntRange range, int most) {
        int drawn = Math.min(between(range), most);
        return drawn % 2 == 0 ? drawn - 1 : drawn;
    }

    // Where everything stands.

    /** The size, storeys and spot of every part. */
    private String outlines() {
        Map<String, int[]> sizes = new LinkedHashMap<>();
        int thick = file.wall().map(Parts.Wall::thick).orElse(0);
        file.parts()
                .forEach((name, part) -> {
                    int[] like = part.like().map(sizes::get).orElse(null);
                    int[] size =
                            like != null
                                    ? like
                                    : new int[] {
                                        odd(part.size().width(), width),
                                        odd(part.size().length(), length)
                                    };
                    sizes.put(name, size);
                    if (part.place().onWall()) {
                        inset = Math.max(inset, (size[1] - thick) / 2);
                        if (part.place().at() == Parts.At.CORNERS) {
                            inset = Math.max(inset, (size[0] - thick) / 2);
                        }
                    }
                });
        int in = inset + thick;
        yard = new int[] {in, in, width - in, length - in};
        for (Map.Entry<String, Parts.Part> entry : file.parts().entrySet()) {
            String failure = outline(entry.getKey(), entry.getValue(), sizes.get(entry.getKey()));
            if (failure != null) {
                return entry.getKey() + ": " + failure;
            }
        }
        return null;
    }

    private String outline(String name, Parts.Part part, int[] size) {
        Parts.Lie lie = part.place();
        int w = size[0];
        int l = size[1];
        Floors floors = exact(part.floors());
        Built by = lie.of().map(this::first).orElse(null);
        Built from = lie.from().map(this::first).orElse(by);
        if (lie.of().isPresent() && by == null || lie.from().isPresent() && from == null) {
            return "what it lies by isn't there";
        }
        int margin = file.yard().margin();
        switch (lie.at()) {
            case CORNERS -> {
                int thick = file.wall().orElseThrow().thick();
                int offX = inset - (w - thick) / 2;
                int offZ = inset - (l - thick) / 2;
                for (int corner = 0; corner < 4; corner++) {
                    boolean left = corner % 2 == 0;
                    boolean front = corner < 2;
                    int x = left ? offX : width - offX - w;
                    int z = front ? length - offZ - l : offZ;
                    Facing side = left ? Facing.EAST : Facing.WEST;
                    String failure = stand(name, part, x, z, w, l, floors, side);
                    if (failure != null) {
                        return failure;
                    }
                }
                return null;
            }
            case WALL -> {
                int thick = file.wall().orElseThrow().thick();
                boolean across = lie.side() == Parts.Side.FRONT || lie.side() == Parts.Side.BACK;
                int far = inset - (l - thick) / 2;
                // As seen from outside of its own side it is as wide as the file says.
                int alongX = across ? w : l;
                int alongZ = across ? l : w;
                int x =
                        switch (lie.side()) {
                            case LEFT -> far;
                            case RIGHT -> width - far - alongX;
                            default -> lerp(yard[0], yard[2] - alongX, lie.across());
                        };
                int z =
                        switch (lie.side()) {
                            case FRONT -> length - far - alongZ;
                            case BACK -> far;
                            default -> lerp(yard[3] - alongZ, yard[1], lie.deep());
                        };
                Facing out =
                        switch (lie.side()) {
                            case FRONT -> Facing.SOUTH;
                            case BACK -> Facing.NORTH;
                            case LEFT -> Facing.WEST;
                            case RIGHT -> Facing.EAST;
                        };
                Facing front = name.equals(file.entrance()) ? out : Joints.opposite(out);
                return stand(name, part, x, z, alongX, alongZ, floors, front);
            }
            case YARD -> {
                int x = lerp(yard[0] + margin, yard[2] - margin - w, lie.across());
                int z = lerp(yard[3] - margin - l, yard[1] + margin, lie.deep());
                if (x < yard[0] + margin || z < yard[1] + margin) {
                    return "the yard is too small for it";
                }
                return stand(name, part, x, z, w, l, floors, Facing.SOUTH);
            }
            case SCATTER -> {
                int count = between(part.count());
                int placed = 0;
                for (int i = 0; i < SPOTS && placed < count; i++) {
                    int roomX = yard[2] - yard[0] - 2 * margin - w;
                    int roomZ = yard[3] - yard[1] - 2 * margin - l;
                    if (roomX < 0 || roomZ < 0) {
                        break;
                    }
                    int x = yard[0] + margin + random.nextInt(roomX + 1);
                    int z = yard[1] + margin + random.nextInt(roomZ + 1);
                    Box box = Joints.grown(new Box(new Pos(x, 0, z), w, 1, l), APART);
                    boolean free =
                            parts.stream()
                                    .filter(other -> other.grounded)
                                    .noneMatch(other -> meetFromAbove(other.box, box));
                    if (free) {
                        Facing front = Facing.values()[random.nextInt(4)];
                        Floors own = exact(part.floors());
                        String failure = stand(name, part, x, z, w, l, own, front);
                        if (failure != null) {
                            return failure;
                        }
                        placed++;
                    }
                }
                return placed < part.count().min() ? "no room for enough of them" : null;
            }
            case BESIDE -> {
                Box box = by.box;
                int x =
                        switch (lie.side()) {
                            case LEFT -> box.from().x() - w + 1;
                            case RIGHT -> Joints.endX(box) - 1;
                            default -> lerp(box.from().x(), Joints.endX(box) - w, lie.across());
                        };
                int z =
                        switch (lie.side()) {
                            case FRONT -> Joints.endZ(box) - 1;
                            case BACK -> box.from().z() - l + 1;
                            default -> lerp(Joints.endZ(box) - l, box.from().z(), lie.deep());
                        };
                int y = by.y + lie.storey() * storey;
                Box own = box(x, z, w, l, y, floors);
                boolean grounded = by.grounded && lie.storey() == 0;
                return add(name, part, own, y, floors, towards(own, from), by, from, grounded);
            }
            default -> {
                Box box = by.box;
                int x = lerp(box.from().x(), Joints.endX(box) - w, lie.across());
                int z = lerp(Joints.endZ(box) - l, box.from().z(), lie.deep());
                boolean above = lie.at() == Parts.At.ABOVE;
                int y = above ? by.roof() : box.from().y() - storey;
                Box own = box(x, z, w, l, y, floors);
                return add(name, part, own, y, floors, towards(own, from), by, from, false);
            }
        }
    }

    private static int lerp(int from, int to, double share) {
        return from + (int) Math.round((to - from) * share);
    }

    private Built first(String name) {
        return parts.stream().filter(part -> part.name.equals(name)).findFirst().orElse(null);
    }

    /** As many storeys as this one has, drawn from what the file allows. */
    private Floors exact(Floors floors) {
        int up = between(floors.up());
        int down = between(floors.down());
        return new Floors(new IntRange(up, up), new IntRange(down, down));
    }

    private Box box(int x, int z, int w, int l, int y, Floors floors) {
        int low = y - floors.down().min() * storey;
        int high = y + (floors.up().min() + 1) * storey;
        return new Box(new Pos(x, low, z), w, high - low + 1, l);
    }

    /** The side of the box that what it is entered from is on; the front if there is none. */
    private static Facing towards(Box box, Built from) {
        if (from != null) {
            if (from.box.from().x() == Joints.endX(box) - 1) {
                return Facing.EAST;
            }
            if (Joints.endX(from.box) - 1 == box.from().x()) {
                return Facing.WEST;
            }
            if (Joints.endZ(from.box) - 1 == box.from().z()) {
                return Facing.NORTH;
            }
        }
        return Facing.SOUTH;
    }

    /** A part that stands on the yard or in the wall, at the height of the land there. */
    private String stand(
            String name, Parts.Part part, int x, int z, int w, int l, Floors floors, Facing front) {
        int y = 0;
        if (file.yard().ground() == Parts.Ground.SLOPE && !land.isEmpty()) {
            if (x < 0 || z < 0 || x + w > width || z + l > length) {
                return "it is larger than the site";
            }
            y = name.equals(file.entrance()) ? 0 : median(x, z, w, l);
            Box flat = new Box(new Pos(x, 0, z), w, 1, l);
            // Two buildings can't be further apart in height than the way between them is long.
            for (Built other : parts) {
                if (other.grounded) {
                    int most = Math.max(0, apart(flat, other.box) - 6) / 2;
                    y = Math.max(other.y - most, Math.min(other.y + most, y));
                }
            }
        }
        return add(name, part, box(x, z, w, l, y, floors), y, floors, front, null, null, true);
    }

    private int median(int x, int z, int w, int l) {
        int[] heights = new int[w * l];
        for (int i = 0; i < heights.length; i++) {
            heights[i] = land.get((z + i / w) * width + x + i % w);
        }
        Arrays.sort(heights);
        return heights[heights.length / 2];
    }

    /** Blocks between two ground plans, along both sides together. */
    private static int apart(Box a, Box b) {
        int x = Math.max(b.from().x() - Joints.endX(a), a.from().x() - Joints.endX(b)) + 1;
        int z = Math.max(b.from().z() - Joints.endZ(a), a.from().z() - Joints.endZ(b)) + 1;
        return Math.max(0, x) + Math.max(0, z);
    }

    private String add(
            String name,
            Parts.Part part,
            Box box,
            int y,
            Floors floors,
            Facing front,
            Built parent,
            Built from,
            boolean grounded) {
        if (box.from().x() < 0
                || box.from().z() < 0
                || Joints.endX(box) > width
                || Joints.endZ(box) > length) {
            return "it reaches out of the site";
        }
        if (Joints.endY(box) > height) {
            return "it is higher than the site allows";
        }
        parts.add(new Built(name, part, box, y, floors, front, parent, from, grounded));
        return null;
    }

    /** Buildings may share a wall, a floor or a ceiling, but no more. */
    private String clashes() {
        for (int i = 0; i < parts.size(); i++) {
            for (int j = 0; j < i; j++) {
                Box a = parts.get(i).box;
                Box b = parts.get(j).box;
                Box inner =
                        new Box(
                                new Pos(a.from().x() + 1, a.from().y() + 1, a.from().z() + 1),
                                a.width() - 2,
                                a.height() - 2,
                                a.length() - 2);
                if (Joints.meet(inner, b)) {
                    return parts.get(i).name + " runs into " + parts.get(j).name;
                }
            }
        }
        return null;
    }

    private static boolean meetFromAbove(Box a, Box b) {
        return a.from().x() < Joints.endX(b)
                && b.from().x() < Joints.endX(a)
                && a.from().z() < Joints.endZ(b)
                && b.from().z() < Joints.endZ(a);
    }

    // The yard.

    /** Where feet are in the yard. On a slope no two columns side by side differ by more than 1. */
    private void ground() {
        if (file.yard().ground() == Parts.Ground.LEVEL || land.isEmpty()) {
            return;
        }
        slope = new int[width * length];
        for (int i = 0; i < slope.length; i++) {
            slope[i] = land.get(i) + 1;
        }
        spread(slope);
        for (Built part : parts) {
            if (!part.grounded) {
                continue;
            }
            // Level for some blocks around each building, for its door.
            Box pad = Joints.grown(part.box, 3);
            for (int z = 0; z < length; z++) {
                for (int x = 0; x < width; x++) {
                    int far =
                            Math.max(0, Math.max(pad.from().x() - x, x - Joints.endX(pad) + 1))
                                    + Math.max(
                                            0,
                                            Math.max(pad.from().z() - z, z - Joints.endZ(pad) + 1));
                    int at = z * width + x;
                    slope[at] = Math.max(part.y + 1 - far, Math.min(part.y + 1 + far, slope[at]));
                }
            }
        }
        // Two pads that touch may be a block apart.
        spread(slope);
    }

    /** Lowers what is more than a block higher than what lies beside it. */
    private void spread(int[] heights) {
        for (int i = 0; i < heights.length; i++) {
            lower(heights, i, i % width > 0 ? i - 1 : i);
            lower(heights, i, i >= width ? i - width : i);
        }
        for (int i = heights.length - 1; i >= 0; i--) {
            lower(heights, i, i % width < width - 1 ? i + 1 : i);
            lower(heights, i, i < heights.length - width ? i + width : i);
        }
    }

    private static void lower(int[] heights, int at, int beside) {
        heights[at] = Math.min(heights[at], heights[beside] + 1);
    }

    private int feet(int x, int z) {
        return slope == null ? 1 : slope[z * width + x];
    }

    /** Whether a column of the yard is free of buildings and can be walked on at this height. */
    private boolean yard(int x, int feet, int z) {
        return x >= yard[0]
                && z >= yard[1]
                && x < yard[2]
                && z < yard[3]
                && feet(x, z) == feet
                && parts.stream()
                        .filter(part -> part.grounded)
                        .noneMatch(part ->
                                x >= part.box.from().x()
                                        && z >= part.box.from().z()
                                        && x < Joints.endX(part.box)
                                        && z < Joints.endZ(part.box));
    }

    // The buildings.

    /** Plans the part and joins it to what it is entered from. */
    private String build(Built part) {
        Recipe own = recipe(part);
        Planner planner =
                new Planner(
                        List.of(
                                new GivenTheme(context.get(Key.THEME)),
                                new MapStep(),
                                new RoomStep(),
                                new LayoutStep(storey)));
        Site site =
                new Site(
                        SURFACE,
                        part.box.width(),
                        part.box.length(),
                        part.box.height(),
                        part.front,
                        List.of());
        String failure = "";
        for (int draw = 0; draw < DRAWS; draw++) {
            Planner.Result result = planner.plan(own, site, random.nextLong());
            if (result.plan().isEmpty()) {
                failure = result.reason();
                continue;
            }
            part.plan =
                    moved(result.plan().get(), part.box.from().x(), part.y, part.box.from().z());
            part.first = spots.size();
            failure = join(part);
            if (failure == null) {
                return null;
            }
        }
        return failure;
    }

    /** The place's recipe for this part, for a building of exactly its size and storeys. */
    private Recipe recipe(Built part) {
        Recipe own = recipe.assembly().orElseThrow().of().get(part.name);
        Poi poi =
                new Poi(
                        own.poi().purpose(),
                        own.poi().styles(),
                        own.poi().histories(),
                        SiteRules.of(SURFACE),
                        new Size(
                                exactly(part.box.width()),
                                exactly(part.box.length()),
                                exactly(part.box.height())),
                        1,
                        part.floors,
                        Poi.USUAL_MOBS,
                        Optional.empty(),
                        recipe.poi().snug(),
                        Optional.empty(),
                        0,
                        false,
                        false);
        return new Recipe(
                own.id(),
                poi,
                own.purpose(),
                own.shape(),
                own.rooms(),
                own.roomTags(),
                own.styles(),
                own.histories(),
                own.pieces());
    }

    private static IntRange exactly(int size) {
        return new IntRange(size, size);
    }

    private static Pos moved(Pos pos, int x, int y, int z) {
        return new Pos(pos.x() + x, pos.y() + y, pos.z() + z);
    }

    private static Box moved(Box box, int x, int y, int z) {
        return new Box(moved(box.from(), x, y, z), box.width(), box.height(), box.length());
    }

    private static Plan moved(Plan plan, int x, int y, int z) {
        return new Plan(
                plan.poi(),
                plan.theme(),
                plan.seed(),
                plan.map(),
                List.of(),
                plan.rooms().stream()
                        .map(room ->
                                new Room(
                                        room.spot(),
                                        moved(room.box(), x, y, z),
                                        room.floor(),
                                        room.outer()))
                        .toList(),
                plan.doors().stream()
                        .map(door ->
                                new Door(
                                        door.from(),
                                        door.to(),
                                        door.mark(),
                                        moved(door.box(), x, y, z),
                                        door.passage().stream()
                                                .map(box -> moved(box, x, y, z))
                                                .toList(),
                                        door.facing()))
                        .toList(),
                plan.stairs().stream()
                        .map(flight ->
                                new Stairs(
                                        flight.from(),
                                        flight.to(),
                                        flight.mark(),
                                        flight.kind(),
                                        moved(flight.box(), x, y, z),
                                        flight.facing()))
                        .toList(),
                plan.openings().stream()
                        .map(opening ->
                                new Opening(
                                        opening.kind(),
                                        moved(opening.box(), x, y, z),
                                        opening.facing()))
                        .toList(),
                List.of());
    }

    /** Looks for a way in, and only then keeps the part. */
    private String join(Built part) {
        Joints with = joints.copy();
        part.plan.rooms().forEach(room -> with.room(room.box()));
        part.plan.doors().forEach(with::door);
        part.plan.stairs().forEach(with::stairs);
        boolean gate = part.name.equals(file.entrance());
        if (gate) {
            part.plan.openings().forEach(opening -> with.way(opening.box()));
        }
        Room entrance = part.plan.rooms().get(part.plan.map().entrance());
        List<Room> ground = new ArrayList<>(List.of(entrance));
        part.plan.rooms().stream()
                .filter(room -> room != entrance && room.floor() == 0)
                .forEach(ground::add);
        Door door = null;
        Stairs flight = null;
        if (part.from == null) {
            for (Room room : ground) {
                door =
                        with.outside(
                                        room.spot() + part.first,
                                        room.box(),
                                        yardSpot,
                                        part.box,
                                        this::yard,
                                        3,
                                        !gate)
                                .orElse(null);
                if (door != null) {
                    break;
                }
            }
        } else {
            List<Room> there = new ArrayList<>(part.from.plan.rooms());
            Collections.shuffle(there, random);
            // Into passages and halls rather than bedrooms.
            there.sort(java.util.Comparator.comparingInt(this::privacy));
            for (Room other : there) {
                int from = other.spot() + part.from.first;
                int to = entrance.spot() + part.first;
                door =
                        with.door(from, other.box(), to, entrance.box(), RoomMap.Mark.OPEN, 3)
                                .orElse(null);
                if (door == null) {
                    flight = with.flight(from, other.box(), to, entrance.box(), random);
                }
                if (door != null || flight != null) {
                    break;
                }
            }
        }
        if (door == null && flight == null) {
            return "no way leads into it from " + (part.from == null ? "the yard" : part.from.name);
        }
        keep(part);
        if (gate) {
            openings.addAll(part.plan.openings());
            part.plan.openings().forEach(opening -> joints.way(opening.box()));
        }
        if (door != null) {
            add(door);
        } else {
            add(flight);
        }
        return null;
    }

    private int privacy(Room room) {
        return parts.stream()
                .filter(part -> part.plan != null && part.plan.rooms().contains(room))
                .findFirst()
                .flatMap(part -> part.plan.map().spots().get(room.spot()).room())
                .map(id ->
                        switch (recipe.rooms().get(id).category()) {
                            case PASSAGE, ENTRANCE -> 0;
                            case SERVICE, DEFENSE, STORAGE -> 1;
                            case SACRED, CEREMONIAL, LIVING -> 2;
                            default -> 3;
                        })
                .orElse(1);
    }

    private void add(Door door) {
        doors.add(door);
        joints.door(door);
        connect(door.from(), door.to(), door.mark());
    }

    private void add(Stairs flight) {
        stairs.add(flight);
        joints.stairs(flight);
        connect(flight.from(), flight.to(), flight.mark());
    }

    private void connect(int from, int to, RoomMap.Mark mark) {
        ways.add(new RoomMap.Connection(from, to, mark, Optional.empty()));
    }

    /** Takes over all of a planned part, its spots counted on from those there are. */
    private void keep(Built part) {
        int first = part.first;
        Plan plan = part.plan;
        plan.map()
                .spots()
                .forEach(spot -> spots.add(new RoomMap.Spot(spot.id() + first, spot.room())));
        for (RoomMap.Connection way : plan.map().connections()) {
            ways.add(
                    new RoomMap.Connection(
                            way.from() + first,
                            way.to() + first,
                            way.mark(),
                            way.key().map(key -> key + first)));
        }
        for (Room room : plan.rooms()) {
            joints.room(room.box());
            rooms.add(
                    new Room(
                            room.spot() + first,
                            room.box(),
                            Math.floorDiv(room.box().from().y() - 1, storey),
                            outer(part, room)));
        }
        for (Door door : plan.doors()) {
            joints.door(door);
            doors.add(
                    new Door(
                            door.from() + first,
                            door.to() + first,
                            door.mark(),
                            door.box(),
                            door.passage(),
                            door.facing()));
        }
        for (Stairs flight : plan.stairs()) {
            joints.stairs(flight);
            stairs.add(
                    new Stairs(
                            flight.from() + first,
                            flight.to() + first,
                            flight.mark(),
                            flight.kind(),
                            flight.box(),
                            flight.facing()));
        }
    }

    /** The outer sides of a room that no other building stands against. */
    private List<Facing> outer(Built part, Room room) {
        Box box = room.box();
        return room.outer().stream()
                .filter(side -> {
                    int x =
                            switch (side) {
                                case EAST -> Joints.endX(part.box);
                                case WEST -> part.box.from().x() - 1;
                                default -> box.from().x() + box.width() / 2;
                            };
                    int z =
                            switch (side) {
                                case SOUTH -> Joints.endZ(part.box);
                                case NORTH -> part.box.from().z() - 1;
                                default -> box.from().z() + box.length() / 2;
                            };
                    Box beyond = new Box(new Pos(x, box.from().y() + 1, z), 1, 1, 1);
                    return parts.stream()
                            .noneMatch(other -> other != part && Joints.meet(other.box, beyond));
                })
                .toList();
    }

    // The wall.

    /** The pieces of wall between the parts that stand in it, and the way along their tops. */
    private String wall() {
        Parts.Wall wall = file.wall().orElse(null);
        if (wall == null) {
            return null;
        }
        int thick = wall.thick();
        int high = wall.storey() * storey;
        List<Built> inWall = parts.stream().filter(part -> part.file.place().onWall()).toList();
        List<Box> walks = new ArrayList<>();
        List<Integer> spotOf = new ArrayList<>();
        List<Facing> sideOf = new ArrayList<>();
        for (Facing side : Facing.values()) {
            boolean alongX = side == Facing.NORTH || side == Facing.SOUTH;
            int across =
                    switch (side) {
                        case NORTH, WEST -> inset;
                        case SOUTH -> length - inset - thick;
                        case EAST -> width - inset - thick;
                    };
            // The front and back take the corners.
            int from = alongX ? inset : inset + thick;
            int end = (alongX ? width : length) - from;
            Box line =
                    alongX
                            ? new Box(new Pos(from, 0, across), end - from, 1, thick)
                            : new Box(new Pos(across, 0, from), thick, 1, end - from);
            List<int[]> gaps = new ArrayList<>(List.of(new int[] {from, end}));
            for (Built part : inWall) {
                if (!meetFromAbove(part.box, line)) {
                    continue;
                }
                int lo = alongX ? part.box.from().x() : part.box.from().z();
                int hi = alongX ? Joints.endX(part.box) : Joints.endZ(part.box);
                List<int[]> cut = new ArrayList<>();
                for (int[] gap : gaps) {
                    cut.add(new int[] {gap[0], Math.min(gap[1], lo)});
                    cut.add(new int[] {Math.max(gap[0], hi), gap[1]});
                }
                cut.removeIf(gap -> gap[0] >= gap[1]);
                gaps = cut;
            }
            for (int[] gap : gaps) {
                int size = gap[1] - gap[0];
                if (slope != null) {
                    climbing(alongX, gap, across, thick, high);
                    continue;
                }
                walls.add(
                        alongX
                                ? new Box(new Pos(gap[0], 0, across), size, high + 1, thick)
                                : new Box(new Pos(across, 0, gap[0]), thick, high + 1, size));
                if (wall.walk().isPresent()) {
                    walks.add(
                            alongX
                                    ? new Box(
                                            new Pos(gap[0], high + 1, across + 1),
                                            size,
                                            Grounds.HEADROOM,
                                            thick - 2)
                                    : new Box(
                                            new Pos(across + 1, high + 1, gap[0]),
                                            thick - 2,
                                            Grounds.HEADROOM,
                                            size));
                    spotOf.add(spot(wall.walk().get()));
                    sideOf.add(side);
                }
            }
        }
        return walks.isEmpty() ? null : walk(walks, spotOf, sideOf, inWall);
    }

    /** A wall over sloping ground: as high everywhere, in steps. */
    private void climbing(boolean alongX, int[] gap, int across, int thick, int high) {
        int start = gap[0];
        int before = Integer.MIN_VALUE;
        for (int at = gap[0]; at <= gap[1]; at++) {
            int top = Integer.MIN_VALUE;
            for (int i = 0; at < gap[1] && i < thick; i++) {
                top = Math.max(top, alongX ? feet(at, across + i) : feet(across + i, at));
            }
            if (top != before && at > start) {
                // From well below the feet, as the other side may lie lower.
                int low = before - thick - 1;
                Pos from = alongX ? new Pos(start, low, across) : new Pos(across, low, start);
                int tall = high + thick + 1;
                walls.add(
                        alongX
                                ? new Box(from, at - start, tall, thick)
                                : new Box(from, thick, tall, at - start));
                start = at;
            }
            before = top;
        }
    }

    /** Joins every walk to the towers at its ends, or to the walk around the corner. */
    private String walk(
            List<Box> walks, List<Integer> spotOf, List<Facing> sideOf, List<Built> inWall) {
        int all = walks.size();
        boolean[] reached = new boolean[all];
        walks.forEach(joints::room);
        for (int i = 0; i < all; i++) {
            Box walk = walks.get(i);
            open.add(new Grounds.Open(spotOf.get(i), Grounds.WALK, walk, List.of()));
            for (Built part : inWall) {
                if (!meetFromAbove(part.box, Joints.grown(walk, 1))) {
                    continue;
                }
                for (Room room : part.plan.rooms()) {
                    Optional<Door> door =
                            joints.door(
                                    room.spot() + part.first,
                                    room.box(),
                                    spotOf.get(i),
                                    walk,
                                    RoomMap.Mark.OPEN,
                                    1);
                    if (door.isPresent()) {
                        add(door.get());
                        reached[i] = true;
                        break;
                    }
                }
            }
            posts(walk, spotOf.get(i), sideOf.get(i));
        }
        // Around a corner without a tower.
        for (boolean more = true; more; ) {
            more = false;
            for (int i = 0; i < all; i++) {
                for (int j = 0; j < all; j++) {
                    if (reached[i] && !reached[j]) {
                        Optional<Door> door =
                                joints.door(
                                        spotOf.get(i),
                                        walks.get(i),
                                        spotOf.get(j),
                                        walks.get(j),
                                        RoomMap.Mark.OPEN,
                                        1);
                        if (door.isPresent()) {
                            add(door.get());
                            reached[j] = true;
                            more = true;
                        }
                    }
                }
            }
        }
        for (boolean one : reached) {
            if (!one) {
                return "a walk on the wall can't be reached from any tower";
            }
        }
        return null;
    }

    private void posts(Box walk, int spot, Facing out) {
        boolean alongX = walk.width() > walk.length();
        int size = alongX ? walk.width() : walk.length();
        int count = Math.max(1, size / BETWEEN_POSTS);
        for (int i = 0; i < count; i++) {
            int at = (2 * i + 1) * size / (2 * count);
            int x = walk.from().x() + (alongX ? at : walk.width() / 2);
            int z = walk.from().z() + (alongX ? walk.length() / 2 : at);
            posts.add(new Grounds.Post("wall_walk", new Pos(x, walk.from().y(), z), out, spot));
        }
    }

    // Roofs to stand on, and further ways.

    private String tops() {
        for (Built part : parts) {
            if (part.file.top().isEmpty()) {
                continue;
            }
            Box box = part.box;
            Box top =
                    new Box(
                            new Pos(box.from().x() + 1, part.roof() + 1, box.from().z() + 1),
                            box.width() - 2,
                            Grounds.HEADROOM,
                            box.length() - 2);
            int spot = spot(part.file.top().get());
            Stairs flight = null;
            for (Room room : part.plan.rooms()) {
                if (Joints.endY(room.box()) == part.roof()) {
                    int from = room.spot() + part.first;
                    flight = joints.flight(from, room.box(), spot, top, random);
                }
                if (flight != null) {
                    break;
                }
            }
            if (flight == null) {
                return part.name + ": no stairs lead up to its roof";
            }
            joints.room(top);
            add(flight);
            open.add(new Grounds.Open(spot, Grounds.TOP, top, List.of()));
            int y = top.from().y();
            for (Facing side : Facing.values()) {
                int x = top.from().x() + (top.width() - 1) * (1 + Joints.dx(side)) / 2;
                int z = top.from().z() + (top.length() - 1) * (1 + Joints.dz(side)) / 2;
                Box flightAround = Joints.grown(flight.box(), 1);
                if (!Joints.meet(flightAround, new Box(new Pos(x, y, z), 1, 2, 1))) {
                    posts.add(new Grounds.Post("tower_top", new Pos(x, y, z), side, spot));
                }
            }
        }
        return null;
    }

    /** The ways that the file wants besides, where there is a place for them. */
    private String moreWays() {
        for (Parts.Join join : file.joins()) {
            if (random.nextDouble() >= join.chance()) {
                continue;
            }
            RoomMap.Mark mark = RoomMap.Mark.valueOf(join.mark().toUpperCase(Locale.ROOT));
            List<Room[]> pairs = new ArrayList<>();
            Built from = first(join.from());
            Built to = first(join.to());
            if (from == null || to == null) {
                continue;
            }
            for (Room a : from.plan.rooms()) {
                for (Room b : to.plan.rooms()) {
                    if (!connected(a.spot() + from.first, b.spot() + to.first)) {
                        pairs.add(new Room[] {a, b});
                    }
                }
            }
            Collections.shuffle(pairs, random);
            for (Room[] pair : pairs) {
                Optional<Door> door =
                        joints.door(
                                pair[0].spot() + from.first,
                                pair[0].box(),
                                pair[1].spot() + to.first,
                                pair[1].box(),
                                mark,
                                1);
                if (door.isPresent()) {
                    add(door.get());
                    break;
                }
            }
        }
        return null;
    }

    private boolean connected(int a, int b) {
        return ways.stream()
                .anyMatch(way ->
                        way.from() == a && way.to() == b || way.from() == b && way.to() == a);
    }

    // The whole.

    /** Checks the rules for the whole place and hands everything on, turned to the front. */
    String write() {
        Built gate = first(file.entrance());
        Built last = first(file.goal());
        int entrance = gate.first + gate.plan.map().entrance();
        List<Integer> route = route(entrance, last.first + last.plan.map().goal());
        if (route == null) {
            return "no open way leads from the entrance to the goal";
        }
        RoomMap map = new RoomMap(spots, ways, route);
        for (int reached : MapFacts.distances(spots.size(), MapFacts.ways(map), entrance, -1)) {
            if (reached < 0) {
                return "not every spot can be reached";
            }
        }
        List<SpotFacts> facts = MapFacts.of(map);
        String broken = broken(map, facts);
        if (broken != null) {
            return broken;
        }
        yardOpen();
        posts(gate);
        Box area = area();
        Grounds grounds =
                new Grounds(
                        storey,
                        area,
                        open,
                        walls,
                        parts.stream()
                                .map(part ->
                                        new Grounds.Part(
                                                part.name,
                                                part.first,
                                                part.plan.map().spots().size(),
                                                part.box))
                                .toList(),
                        posts);
        context.put(Key.ROOM_MAP, map);
        context.put(Key.SPOT_FACTS, facts);
        context.put(
                Key.VOLUMES,
                parts.stream().map(part -> turn.of(new Volume(part.look(), part.box))).toList());
        context.put(Key.ROOMS, rooms.stream().map(turn::of).toList());
        context.put(Key.DOORS, doors.stream().map(turn::of).toList());
        context.put(Key.STAIRS, stairs.stream().map(turn::of).toList());
        context.put(Key.OPENINGS, openings.stream().map(turn::of).toList());
        context.put(Key.MARKERS, List.of());
        context.put(Key.GROUNDS, Optional.of(turn.of(grounds)));
        return null;
    }

    /** The shortest way without locks being picked or hidden doors found; null if there is none. */
    private List<Integer> route(int from, int to) {
        Map<Integer, Integer> before = new HashMap<>();
        before.put(from, from);
        Deque<Integer> next = new ArrayDeque<>(List.of(from));
        while (!next.isEmpty()) {
            int spot = next.remove();
            for (RoomMap.Connection way : ways) {
                if (way.mark() != RoomMap.Mark.OPEN && way.mark() != RoomMap.Mark.LOCKED) {
                    continue;
                }
                int other = way.from() == spot ? way.to() : way.to() == spot ? way.from() : -1;
                if (other >= 0 && before.putIfAbsent(other, spot) == null) {
                    next.add(other);
                }
            }
        }
        if (!before.containsKey(to)) {
            return null;
        }
        List<Integer> route = new ArrayList<>(List.of(to));
        while (route.get(0) != from) {
            route.add(0, before.get(route.get(0)));
        }
        return route;
    }

    /** The first rule for the whole place that a room breaks, or null. */
    private String broken(RoomMap map, List<SpotFacts> facts) {
        if (file.rules().isEmpty()) {
            return null;
        }
        Placing placing = new Placing(recipe, map, facts);
        int most =
                rooms.stream()
                        .mapToInt(room -> room.box().width() * room.box().length())
                        .max()
                        .orElse(0);
        Map<Integer, Room> bySpot = new HashMap<>();
        rooms.forEach(room -> bySpot.put(room.spot(), room));
        for (Purpose.Added added : file.rules()) {
            for (RoomMap.Spot spot : spots) {
                String id = spot.room().orElseThrow();
                if (!RoomRules.matches(id, added.rooms(), recipe.roomTags())) {
                    continue;
                }
                Room room = bySpot.get(spot.id());
                Place.Space space = null;
                if (room != null) {
                    int size = room.box().width() * room.box().length();
                    space =
                            new Place.Space(
                                    room.box().width(),
                                    room.box().length(),
                                    room.box().height(),
                                    room.floor(),
                                    !room.outer().isEmpty(),
                                    size >= most,
                                    Writer.top(room, rooms),
                                    Writer.bottom(room, rooms));
                }
                Place place = placing.at(spot.id(), space);
                for (Rule rule : added.requires()) {
                    if (!rule.check().holds(place)) {
                        return "rules: " + id + " breaks " + rule;
                    }
                }
            }
        }
        return null;
    }

    private void yardOpen() {
        int w = yard[2] - yard[0];
        int l = yard[3] - yard[1];
        if (slope == null) {
            Box box = new Box(new Pos(yard[0], 1, yard[1]), w, Grounds.HEADROOM, l);
            open.add(0, new Grounds.Open(yardSpot, Grounds.YARD, box, List.of()));
            return;
        }
        List<Integer> feet = new ArrayList<>(w * l);
        int low = Integer.MAX_VALUE;
        int high = Integer.MIN_VALUE;
        for (int z = yard[1]; z < yard[3]; z++) {
            for (int x = yard[0]; x < yard[2]; x++) {
                int here = feet(x, z);
                feet.add(here);
                low = Math.min(low, here);
                high = Math.max(high, here);
            }
        }
        Box box = new Box(new Pos(yard[0], low, yard[1]), w, high - low + Grounds.HEADROOM, l);
        open.add(0, new Grounds.Open(yardSpot, Grounds.YARD, box, feet));
    }

    /** Beside the way in, and wherever the yard is wide enough to come down in. */
    private void posts(Built gate) {
        int inside = gate.box.from().z() - 2;
        for (int x : new int[] {gate.box.from().x() + 1, Joints.endX(gate.box) - 2}) {
            if (gate.box.from().z() > yard[1] + 2 && yard(x, feet(x, inside), inside)) {
                Pos pos = new Pos(x, feet(x, inside), inside);
                posts.add(new Grounds.Post("gate", pos, Facing.SOUTH, yardSpot));
            }
        }
        for (int z = yard[1] + 5; z < yard[3] - 5; z += BETWEEN_POSTS / 2) {
            for (int x = yard[0] + 5; x < yard[2] - 5; x += BETWEEN_POSTS / 2) {
                boolean free = true;
                for (int i = -4; i <= 4 && free; i += 2) {
                    for (int j = -4; j <= 4 && free; j += 2) {
                        free = yard(x + i, feet(x + i, z + j), z + j);
                    }
                }
                if (free) {
                    Pos pos = new Pos(x, feet(x, z), z);
                    posts.add(new Grounds.Post("yard", pos, Facing.SOUTH, yardSpot));
                }
            }
        }
    }

    private Box area() {
        int low = 0;
        int high = 1;
        for (Built part : parts) {
            low = Math.min(low, part.box.from().y());
            high = Math.max(high, Joints.endY(part.box));
        }
        for (Box wall : walls) {
            low = Math.min(low, wall.from().y());
            high = Math.max(high, Joints.endY(wall));
        }
        return new Box(new Pos(0, low, 0), width, high - low, length);
    }

    /** The theme of the whole place, for the steps of one part. */
    private record GivenTheme(io.github.virtuouz.slop.poi.planner.plan.Theme theme)
            implements Step {
        @Override
        public String name() {
            return ThemeStep.NAME;
        }

        @Override
        public java.util.Set<Key<?>> inputs() {
            return java.util.Set.of();
        }

        @Override
        public java.util.Set<Key<?>> outputs() {
            return java.util.Set.of(Key.THEME);
        }

        @Override
        public Optional<String> run(StepContext context) {
            context.put(Key.THEME, theme);
            return Optional.empty();
        }
    }
}
