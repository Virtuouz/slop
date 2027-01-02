package io.github.virtuouz.slop.poi.planner;

import io.github.virtuouz.slop.poi.planner.data.History;
import io.github.virtuouz.slop.poi.planner.data.Inside;
import io.github.virtuouz.slop.poi.planner.data.Piece;
import io.github.virtuouz.slop.poi.planner.data.RoomType;
import io.github.virtuouz.slop.poi.planner.data.Weighted;
import io.github.virtuouz.slop.poi.planner.plan.Damage;
import io.github.virtuouz.slop.poi.planner.plan.Door;
import io.github.virtuouz.slop.poi.planner.plan.Facing;
import io.github.virtuouz.slop.poi.planner.plan.Marker;
import io.github.virtuouz.slop.poi.planner.plan.Opening;
import io.github.virtuouz.slop.poi.planner.plan.Pos;
import io.github.virtuouz.slop.poi.planner.plan.Room;
import io.github.virtuouz.slop.poi.planner.plan.RoomMap;
import io.github.virtuouz.slop.poi.planner.plan.SpotFacts;
import io.github.virtuouz.slop.poi.planner.plan.Stairs;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;

/**
 * Fills the rooms: their pieces in the order of importance, carpets, chests with loot by depth,
 * mobs and the space for a boss. It comes before the walk, which checks it.
 */
final class FurnishStep implements Step {
    static final String NAME = "furnish";

    /** Until the history step, keep track of which blocks belong together. */
    record Group(List<Marker> blocks, boolean dark, boolean keep) {}

    static final Key<List<Group>> GROUPS = new Key<>("groups");

    /** What nobody takes away again: pieces that are to be kept, the key and the vaults. */
    static final Key<Set<Marker>> KEPT = new Key<>("kept");

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public Set<Key<?>> inputs() {
        return Set.of(
                Key.THEME,
                Key.ROOM_MAP,
                Key.SPOT_FACTS,
                Key.ROOMS,
                Key.DOORS,
                Key.STAIRS,
                Key.OPENINGS,
                Key.MARKERS);
    }

    @Override
    public Set<Key<?>> outputs() {
        return Set.of(Key.MARKERS, Key.ROOMS, GROUPS, KEPT);
    }

    /** Blocks of floor from which on a room counts as a hall. */
    private static final int WIDE = 65;

    /** How many containers besides chests have something in them in one room. */
    private static final int MOST_FILLED = 3;

    /** A room being filled. */
    private static final class Filling {
        final Room room;
        final SpotFacts facts;
        final Optional<String> name;
        final Optional<RoomType> type;
        final RoomSpace space;
        final Random random;
        final List<Group> groups = new ArrayList<>();

        /** The pieces that stand, and the blocks of those that are to be kept. */
        final Set<String> placed = new HashSet<>();

        final List<Marker> kept = new ArrayList<>();

        /** The cell before the door that is come through, from the room's corner. */
        int[] door;

        /** The wall that door is in: 0 north, 1 east, 2 south, 3 west, as pieces are turned. */
        int doorWall;

        /** The first piece's columns, which the carpet leads to. */
        List<int[]> first = List.of();

        boolean dry;

        /** Whether it is in a place of parts. */
        boolean large;

        /** Its floors are all the same height, as in a dungeon: halls stay halls. */
        boolean halls;

        boolean boss;
        int chests;

        /** Barrels and the like that have something in them. */
        int filled;

        /** Where pieces want somebody to stand, in the plan's coordinates. */
        final List<Piece.Post> posts = new ArrayList<>();

        Filling(
                Room room,
                SpotFacts facts,
                Optional<String> name,
                Optional<RoomType> type,
                RoomSpace space,
                Random random) {
            this.room = room;
            this.facts = facts;
            this.name = name;
            this.type = type;
            this.space = space;
            this.random = random;
        }

        Inside inside() {
            return type.map(RoomType::inside).orElse(Inside.NOTHING);
        }
    }

    @Override
    public Optional<String> run(StepContext context) {
        Recipe recipe = context.recipe();
        RoomMap map = context.get(Key.ROOM_MAP);
        History history = recipe.histories().get(context.get(Key.THEME).history());
        List<Door> doors = context.get(Key.DOORS);
        List<Stairs> stairs = context.get(Key.STAIRS);
        List<Opening> openings = context.get(Key.OPENINGS);
        List<Marker> markers = new ArrayList<>(context.get(Key.MARKERS));
        Random random = context.random();
        long forms = context.steadyRandom().nextLong();
        List<Filling> filled = new ArrayList<>();
        List<Room> rooms = new ArrayList<>();
        for (Room room : context.get(Key.ROOMS)) {
            int spot = room.spot();
            Optional<String> name = map.spots().get(spot).room();
            Filling filling =
                    new Filling(
                            room,
                            context.get(Key.SPOT_FACTS).get(spot),
                            name,
                            name.map(recipe.rooms()::get),
                            new RoomSpace(
                                    room,
                                    doors,
                                    stairs,
                                    openings,
                                    name.map(recipe.rooms()::get)
                                            .map(RoomType::inside)
                                            .orElse(Inside.NOTHING)
                                            .clear()),
                            new Random(random.nextLong()));
            filling.dry = context.site().climate() == Damage.Climate.NETHER;
            filling.large = context.grounds().isPresent();
            filling.halls = context.recipe().poi().storey() > 0;
            filling.door = door(filling, doors);
            filling.doorWall = wall(filling, doors);
            rooms.add(
                    filling.type
                            .filter(type -> !history.damaged())
                            .map(type ->
                                    Form.cut(
                                            type.form(),
                                            filling.space,
                                            new Random(forms + seed(room))))
                            .map(room::cut)
                            .orElse(room));
            fill(recipe, context.get(Key.THEME).style(), history, map, filling, markers);
            filled.add(filling);
        }
        mobs(recipe, context.site(), history, map, filled, markers, random);
        boolean shuts = recipe.styles().get(context.get(Key.THEME).style()).doors().isPresent();
        Optional<String> noKey =
                new Keys(recipe, map, history, markers, random, shuts).put(hooks(filled));
        if (noKey.isPresent()) {
            return noKey;
        }
        for (Filling filling : filled) {
            for (String need : filling.type.map(RoomType::needs).orElse(List.of())) {
                if (!filling.placed.contains(need)) {
                    return Optional.of(filling.name.orElse("a room") + " has no room for " + need);
                }
            }
        }
        Set<Marker> kept = new HashSet<>();
        filled.forEach(filling -> kept.addAll(filling.kept));
        for (Marker marker : markers) {
            if (marker.kind() == Marker.Kind.KEY) {
                markers.stream().filter(m -> m.pos().equals(marker.pos())).forEach(kept::add);
            } else if (Keys.vault(marker)) {
                kept.add(marker);
            }
        }
        context.put(Key.ROOMS, List.copyOf(rooms));
        context.put(KEPT, kept);
        context.put(GROUPS, filled.stream().flatMap(f -> f.groups.stream()).toList());
        context.put(Key.MARKERS, List.copyOf(markers));
        return Optional.empty();
    }

    /** A form has random numbers of its own, so that giving a room one changes no other room. */
    private static long seed(Room room) {
        Pos from = room.box().from();
        return 31L * (31L * from.x() + from.z()) + 7L * from.y() + room.spot();
    }

    /** Where a key may hang, by spot. */
    private static Map<Integer, List<Piece.Post>> hooks(List<Filling> filled) {
        Map<Integer, List<Piece.Post>> hooks = new HashMap<>();
        for (Filling filling : filled) {
            hooks.put(
                    filling.room.spot(),
                    filling.posts.stream()
                            .filter(post -> post.role() == Piece.Post.Role.KEY)
                            .toList());
        }
        return hooks;
    }

    /** Where the room is entered: from the neighbor nearest the entrance. */
    private static int[] door(Filling filling, List<Door> doors) {
        List<int[]> ways = filling.space.ways;
        if (ways.isEmpty()) {
            return new int[] {filling.space.width / 2, filling.space.length / 2};
        }
        int spot = filling.room.spot();
        Optional<Door> from = doors.stream().filter(door -> door.to() == spot).findFirst();
        if (from.isEmpty()) {
            return ways.get(0);
        }
        Door door = from.get();
        Pos at = door.passage().isEmpty() ? door.box().from() : last(door);
        Pos corner = filling.space.box.from();
        return ways.stream()
                .min(
                        Comparator.comparingInt(way ->
                                Math.abs(corner.x() + way[0] - at.x())
                                        + Math.abs(corner.z() + way[1] - at.z())))
                .orElseThrow();
    }

    private static int wall(Filling filling, List<Door> doors) {
        int spot = filling.room.spot();
        Pos corner = filling.space.box.from();
        Optional<Door> from = doors.stream().filter(door -> door.to() == spot).findFirst();
        if (from.isPresent()) {
            Door door = from.get();
            Pos at = door.passage().isEmpty() ? door.box().from() : last(door);
            if (at.z() < corner.z()) {
                return 0;
            }
            if (at.x() >= corner.x() + filling.space.width) {
                return 1;
            }
            if (at.z() >= corner.z() + filling.space.length) {
                return 2;
            }
            if (at.x() < corner.x()) {
                return 3;
            }
        }
        if (filling.door[1] == 0) {
            return 0;
        }
        if (filling.door[0] == filling.space.width - 1) {
            return 1;
        }
        return filling.door[1] == filling.space.length - 1 ? 2 : 3;
    }

    private static Pos last(Door door) {
        return door.passage().get(door.passage().size() - 1).from();
    }

    private static void fill(
            Recipe recipe,
            String style,
            History history,
            RoomMap map,
            Filling filling,
            List<Marker> markers) {
        boolean dark = filling.random.nextDouble() >= history.light();
        boolean goal = filling.room.spot() == map.goal();
        filling.inside()
                .boss()
                .filter(boss -> goal || boss.anywhere())
                .ifPresent(boss -> reserve(boss, filling, markers));
        List<String> pieces =
                filling.type
                        .map(type ->
                                type.pieces()
                                        .getOrDefault(
                                                style,
                                                type.pieces()
                                                        .getOrDefault(
                                                                RoomType.ANY_STYLE, List.of())))
                        .orElse(List.of());
        boolean first = true;
        for (String id : pieces) {
            Piece piece = recipe.pieces().get(id);
            if (piece == null || piece.light() && dark && !history.damaged()) {
                continue;
            }
            int count =
                    piece.count().min()
                            + filling.random.nextInt(piece.count().max() - piece.count().min() + 1);
            // A large room holds more of what a small one has a few of.
            if (piece.count().max() > 1 && count > 0) {
                int area = filling.space.width * filling.space.length;
                // Halls of a place of parts are meant to look wide, not to be full.
                if (filling.halls) {
                    count += Math.max(0, area - 49) * piece.count().max() / 100;
                } else {
                    count +=
                            filling.large && area > WIDE
                                    ? (WIDE - 25) / 8 + (area - WIDE) / 50
                                    : Math.max(0, area - 25) / 8;
                }
            }
            for (int i = count; i > 0; i--) {
                int start = markers.size();
                if (!place(piece, filling, first, dark, history, markers)) {
                    break;
                }
                filling.placed.add(id);
                if (piece.keep()) {
                    filling.kept.addAll(markers.subList(start, markers.size()));
                }
                first = false;
            }
        }
        Piece chest = recipe.pieces().get(Catalog.CHEST_PIECE);
        if ((goal
                        || history.kind() == History.Kind.OCCUPIED
                                && filling.room.spot() != map.entrance())
                && filling.chests == 0
                && (goal || filling.filled == 0)
                && chest != null) {
            place(chest, filling, false, dark, history, markers);
        }
        filling.inside().carpet().ifPresent(carpet -> carpet(carpet, filling, markers));
    }

    /** Where a variant can stand: its lowest corner in the room. */
    private record Spot(int turn, int x, int y, int z, double order) {}

    /**
     * Puts the piece where it fits, in its best variant that fits anywhere. What makes a room what
     * it is goes against a wall if the middle is taken, as it is around a spiral.
     */
    private static boolean place(
            Piece piece,
            Filling filling,
            boolean first,
            boolean dark,
            History history,
            List<Marker> markers) {
        return place(piece, piece.at(), filling, first, dark, history, markers)
                || first
                        && piece.at() == Piece.At.MIDDLE
                        && place(piece, Piece.At.WALL, filling, first, dark, history, markers);
    }

    private static boolean place(
            Piece piece,
            Piece.At at,
            Filling filling,
            boolean first,
            boolean dark,
            History history,
            List<Marker> markers) {
        RoomSpace space = filling.space;
        for (Piece.Variant variant : piece.variants()) {
            if (variant.height() > space.height - (at == Piece.At.CEILING ? 2 : 0)) {
                continue;
            }
            List<Spot> spots = spots(at, variant, filling, first);
            spots.sort(Comparator.comparingDouble(Spot::order));
            for (Spot spot : spots) {
                int start = markers.size();
                if (put(piece, variant, at, spot, filling, first, dark, history, markers)) {
                    if (history.damaged()) {
                        filling.groups.add(
                                new Group(
                                        List.copyOf(markers.subList(start, markers.size())),
                                        piece.light() && dark,
                                        piece.keep()));
                    }
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Every place in the room that suits the piece's kind, best first once sorted. The first piece
     * of a room faces whoever comes in; the others go anywhere.
     */
    private static List<Spot> spots(
            Piece.At at, Piece.Variant variant, Filling filling, boolean first) {
        RoomSpace space = filling.space;
        Random random = filling.random;
        List<Spot> spots = new ArrayList<>();
        for (int turn = 0; turn < 4; turn++) {
            int across = variant.width(turn);
            int deep = variant.length(turn);
            int lastX = space.width - across;
            int lastZ = space.length - deep;
            if (lastX < 0 || lastZ < 0) {
                continue;
            }
            int y = at == Piece.At.CEILING ? space.height - variant.height() : 0;
            for (int x = 0; x <= lastX; x++) {
                for (int z = 0; z <= lastZ; z++) {
                    boolean fits =
                            switch (at) {
                                case WALL ->
                                        turn == 0 && z == 0
                                                || turn == 1 && x == lastX
                                                || turn == 2 && z == lastZ
                                                || turn == 3 && x == 0;
                                case CORNER ->
                                        x == (turn == 1 || turn == 2 ? lastX : 0)
                                                && z == (turn >= 2 ? lastZ : 0);
                                // With a way all around.
                                case MIDDLE -> x > 0 && x < lastX && z > 0 && z < lastZ;
                                case CEILING, FLOOR -> true;
                                case OUTSIDE -> false;
                            };
                    if (!fits) {
                        continue;
                    }
                    double middleX = x + across / 2.0;
                    double middleZ = z + deep / 2.0;
                    double centre =
                            Math.abs(middleX - space.width / 2.0)
                                    + Math.abs(middleZ - space.length / 2.0);
                    double order = random.nextDouble();
                    if (at == Piece.At.CEILING || at == Piece.At.MIDDLE) {
                        order = centre + order * (first ? 0.1 : 2);
                    } else if (first && at != Piece.At.FLOOR) {
                        double far =
                                Math.abs(middleX - filling.door[0] - 0.5)
                                        + Math.abs(middleZ - filling.door[1] - 0.5);
                        // Facing whoever comes in: on the wall across from the door, else at a
                        // side, far from the door and in the middle of its wall.
                        int rank =
                                turn == (filling.doorWall + 2) % 4
                                        ? 0
                                        : turn == filling.doorWall ? 2 : 1;
                        double aside =
                                turn % 2 == 0
                                        ? Math.abs(middleX - space.width / 2.0)
                                        : Math.abs(middleZ - space.length / 2.0);
                        order = 100 * rank - far + 2 * aside + order * 0.1;
                    }
                    spots.add(new Spot(turn, x, y, z, order));
                }
            }
        }
        return spots;
    }

    private static boolean put(
            Piece piece,
            Piece.Variant variant,
            Piece.At at,
            Spot spot,
            Filling filling,
            boolean first,
            boolean dark,
            History history,
            List<Marker> markers) {
        RoomSpace space = filling.space;
        List<Piece.Cell> cells = variant.turns().get(spot.turn());
        List<int[]> standing = new ArrayList<>();
        List<int[]> fronts = new ArrayList<>();
        for (Piece.Cell cell : cells) {
            int x = spot.x() + cell.x();
            int y = spot.y() + cell.y();
            int z = spot.z() + cell.z();
            // Nobody gets from a candle or a slab through a low doorway. Single buildings can have
            // them there, as their seeds must keep giving the same.
            boolean lies =
                    !filling.large && at == Piece.At.FLOOR && cell.kind() == Marker.Kind.DECOR;
            if (space.taken(x, y, z) || space.kept(x, z) && !lies) {
                return false;
            }
            // Head height and below is where a player walks.
            // A basin is one piece: the water within its rim isn't floor that was cut off.
            boolean basin = filling.halls && cell.id().startsWith("minecraft:water");
            if ((cell.kind() != Marker.Kind.DECOR || basin) && y < 2) {
                standing.add(new int[] {x, z});
            } else if (at == Piece.At.CEILING && y < 2) {
                return false;
            }
            // A fire needs the column above it for its chimney.
            if (cell.id().equals(Marker.FIREPLACE)) {
                for (int above = y + 1; above < space.height; above++) {
                    if (space.taken(x, above, z)) {
                        return false;
                    }
                }
            }
            if (cell.kind() == Marker.Kind.LOOT) {
                int front = x + RoomSpace.dx(cell.facing());
                int side = z + RoomSpace.dz(cell.facing());
                // Nothing may stand on a chest, or it wouldn't open.
                if (!space.free(front, side) || space.taken(x, y + 1, z)) {
                    return false;
                }
                fronts.add(new int[] {front, side});
            }
        }
        for (int[] front : fronts) {
            if (standing.stream().anyMatch(c -> c[0] == front[0] && c[1] == front[1])) {
                return false;
            }
        }
        List<Piece.Post> posts = variant.posts().get(spot.turn());
        for (Piece.Post post : posts) {
            int x = spot.x() + post.x();
            int y = spot.y() + post.y();
            int z = spot.z() + post.z();
            if (space.taken(x, y, z)) {
                return false;
            }
            if (post.role() == Piece.Post.Role.KEY) {
                continue;
            }
            if (space.taken(x, y + 1, z) || y == 0 && !space.free(x, z)) {
                return false;
            }
            // Nobody has to get into a cell.
            if (post.captive() && y < 2) {
                standing.add(new int[] {x, z});
            }
        }
        if (!standing.isEmpty() && space.cuts(standing)) {
            return false;
        }
        Pos corner = space.box.from();
        Optional<String> table = Optional.empty();
        Map<Piece.Fill, Integer> fills = new HashMap<>();
        for (Piece.Cell cell : cells) {
            int x = spot.x() + cell.x();
            int y = spot.y() + cell.y();
            int z = spot.z() + cell.z();
            space.take(x, y, z);
            if (cell.id().equals(Marker.FIREPLACE)) {
                for (int above = y + 1; above < space.height; above++) {
                    space.take(x, above, z);
                }
            }
            Pos pos = new Pos(corner.x() + x, corner.y() + y, corner.z() + z);
            String id = dark ? cell.id().replace("lit=true", "lit=false") : cell.id();
            if (filling.dry) {
                if (id.startsWith("minecraft:water_cauldron")) {
                    id = "minecraft:cauldron";
                } else if (id.equals("slop_poi:water")
                        || id.equals("minecraft:water")
                        || id.startsWith("minecraft:water[")) {
                    continue;
                } else {
                    id = id.replace("waterlogged=true", "waterlogged=false");
                }
            }
            Marker.Kind kind = cell.kind();
            Optional<Piece.Fill> fill =
                    piece.fill().stream().filter(of -> of.of(cell.id())).findFirst();
            if (kind == Marker.Kind.LOOT) {
                table = fill.flatMap(Piece.Fill::table);
                if (table.isPresent()) {
                    filling.filled++;
                } else {
                    table = loot(filling, history);
                    filling.chests++;
                }
                if (table.isEmpty()) {
                    filling.chests--;
                    continue;
                }
                id = table.get();
                space.take(x, y + 1, z);
            } else if (fill.isPresent() && cell.id().startsWith(Keys.VAULT)) {
                // The key is for it, so it is never an empty one. The walk sees whether one gets
                // there.
                Optional<String> has = fill.get().table().or(() -> small(filling, history));
                if (has.isPresent()) {
                    kind = Marker.Kind.LOOT;
                    id = Marker.filled(id, has.get());
                }
            } else if (fill.flatMap(Piece.Fill::trial).isPresent()) {
                // A ruin is a ruin because nobody fights there any more.
                if (!history.damaged() && history.kind() != History.Kind.ABANDONED) {
                    kind = Marker.Kind.LOOT;
                    id = Marker.filled(id, fill.get().trial().get());
                }
            } else if (fill.isPresent()
                    && filling.filled < MOST_FILLED
                    && open(space, x, y, z, standing)
                    && fills.getOrDefault(fill.get(), 0) < fill.get().most()
                    && filling.random.nextDouble() < fill.get().chance()) {
                Optional<String> has = fill.get().table().or(() -> small(filling, history));
                if (has.isPresent()) {
                    fills.merge(fill.get(), 1, Integer::sum);
                    filling.filled++;
                    kind = Marker.Kind.LOOT;
                    id = Marker.filled(id, has.get());
                }
            }
            markers.add(new Marker(kind, id, pos, cell.facing(), filling.room.spot()));
        }
        for (Piece.Post post : posts) {
            int x = spot.x() + post.x();
            int y = spot.y() + post.y();
            int z = spot.z() + post.z();
            space.take(x, y, z);
            if (post.role() != Piece.Post.Role.KEY) {
                space.take(x, y + 1, z);
            }
            filling.posts.add(
                    new Piece.Post(
                            corner.x() + x,
                            corner.y() + y,
                            corner.z() + z,
                            post.facing(),
                            post.who(),
                            post.role()));
        }
        standing.forEach(column -> space.stand(column[0], column[1]));
        fronts.forEach(front -> space.keep(front[0], front[1]));
        if (first) {
            filling.first = standing;
        }
        return true;
    }

    /** Whether somebody on the floor beside it can open it. */
    private static boolean open(RoomSpace space, int x, int y, int z, List<int[]> standing) {
        for (Facing side : Facing.values()) {
            int i = x + RoomSpace.dx(side);
            int j = z + RoomSpace.dz(side);
            if (y <= 2
                    && space.free(i, j)
                    && standing.stream().noneMatch(c -> c[0] == i && c[1] == j)) {
                return true;
            }
        }
        return false;
    }

    /** What is in a filled barrel that names nothing itself: never the room's good things. */
    private static Optional<String> small(Filling filling, History history) {
        Inside inside = filling.inside();
        if (inside.small().isPresent() && !(history.damaged() && !history.loot().isEmpty())) {
            return inside.small();
        }
        double least = inside.loot().stream().mapToDouble(Inside.Loot::minDepth).min().orElse(0);
        List<Weighted> choices =
                inside.loot().stream()
                        .filter(loot -> loot.minDepth() == least)
                        .map(loot -> new Weighted(loot.id(), loot.weight()))
                        .toList();
        if (choices.isEmpty() || history.damaged() && !history.loot().isEmpty()) {
            choices = history.loot();
        }
        return choices.isEmpty()
                ? Optional.empty()
                : Optional.of(Weighted.pick(choices, filling.random));
    }

    /**
     * The table of the room's next chest. The first one gets the best that the depth allows, the
     * others only what is worth less, so that a room holds one good chest and no more.
     */
    private static Optional<String> loot(Filling filling, History history) {
        double depth =
                filling.facts.hidden() || filling.facts.depth() >= 1 ? 1 : filling.facts.depth();
        List<Inside.Loot> tables =
                filling.inside().loot().stream().filter(loot -> loot.minDepth() <= depth).toList();
        double best = tables.stream().mapToDouble(Inside.Loot::minDepth).max().orElse(0);
        if (filling.chests > 0 && best > 0) {
            double limit = best;
            tables = tables.stream().filter(loot -> loot.minDepth() < limit).toList();
            best = tables.stream().mapToDouble(Inside.Loot::minDepth).max().orElse(0);
        }
        double wanted = best;
        List<Weighted> choices =
                tables.stream()
                        .filter(loot -> loot.minDepth() == wanted)
                        .map(loot -> new Weighted(loot.id(), loot.weight()))
                        .toList();
        if (choices.isEmpty() || history.damaged() && !history.loot().isEmpty()) {
            choices = history.loot();
        }
        return choices.isEmpty()
                ? Optional.empty()
                : Optional.of(Weighted.pick(choices, filling.random));
    }

    /** Keeps the space for the boss in the middle of the room, if there is enough of it. */
    private static void reserve(Inside.Boss boss, Filling filling, List<Marker> markers) {
        RoomSpace space = filling.space;
        if (boss.height() > space.height) {
            return;
        }
        int[] best = null;
        double least = Double.MAX_VALUE;
        for (int x = 0; x + boss.width() <= space.width; x++) {
            for (int z = 0; z + boss.length() <= space.length; z++) {
                boolean free = true;
                for (int i = x; i < x + boss.width(); i++) {
                    for (int j = z; j < z + boss.length(); j++) {
                        free &= space.free(i, j);
                    }
                }
                double aside =
                        Math.abs(x + boss.width() / 2.0 - space.width / 2.0)
                                + Math.abs(z + boss.length() / 2.0 - space.length / 2.0);
                if (free && aside < least) {
                    least = aside;
                    best = new int[] {x, z};
                }
            }
        }
        if (best == null) {
            return;
        }
        for (int i = best[0]; i < best[0] + boss.width(); i++) {
            for (int j = best[1]; j < best[1] + boss.length(); j++) {
                for (int y = 0; y < space.height; y++) {
                    space.take(i, y, j);
                }
            }
        }
        filling.boss = true;
        Pos corner = space.box.from();
        int x = best[0] + boss.width() / 2;
        int z = best[1] + boss.length() / 2;
        markers.add(
                new Marker(
                        Marker.Kind.BOSS,
                        boss.id(),
                        new Pos(corner.x() + x, corner.y(), corner.z() + z),
                        toward(filling.door[0] - x, filling.door[1] - z),
                        filling.room.spot()));
    }

    private static Facing toward(int x, int z) {
        if (Math.abs(x) > Math.abs(z)) {
            return x > 0 ? Facing.EAST : Facing.WEST;
        }
        return z > 0 ? Facing.SOUTH : Facing.NORTH;
    }

    /** A runner from the door to the first piece. */
    private static void carpet(String block, Filling filling, List<Marker> markers) {
        RoomSpace space = filling.space;
        if (filling.first.isEmpty() || !space.free(filling.door[0], filling.door[1])) {
            return;
        }
        int width = space.width;
        int[] from = new int[width * space.length];
        Arrays.fill(from, -1);
        List<Integer> open = new ArrayList<>();
        int start = filling.door[1] * width + filling.door[0];
        from[start] = start;
        open.add(start);
        for (int next = 0; next < open.size(); next++) {
            int x = open.get(next) % width;
            int z = open.get(next) / width;
            boolean there =
                    filling.first.stream()
                            .anyMatch(c -> Math.abs(c[0] - x) + Math.abs(c[1] - z) == 1);
            if (there) {
                Pos corner = space.box.from();
                for (int cell = open.get(next); ; cell = from[cell]) {
                    int i = cell % width;
                    int j = cell / width;
                    // Worn through in places.
                    if (!space.taken(i, 0, j) && (cell == start || filling.random.nextInt(4) > 0)) {
                        space.take(i, 0, j);
                        markers.add(
                                new Marker(
                                        Marker.Kind.DECOR,
                                        block,
                                        new Pos(corner.x() + i, corner.y(), corner.z() + j),
                                        Facing.NORTH,
                                        filling.room.spot()));
                    }
                    if (cell == start) {
                        return;
                    }
                }
            }
            for (Facing side : Facing.values()) {
                int i = x + RoomSpace.dx(side);
                int j = z + RoomSpace.dz(side);
                if (space.free(i, j) && from[j * width + i] < 0) {
                    from[j * width + i] = open.get(next);
                    open.add(j * width + i);
                }
            }
        }
    }

    /** The guards of the rooms, the deepest first, as many as the place may have. */
    private static void mobs(
            Recipe recipe,
            Site site,
            History history,
            RoomMap map,
            List<Filling> filled,
            List<Marker> markers,
            Random random) {
        List<Filling> rooms = new ArrayList<>(filled);
        // The goal before all others, so that a slot without its boss is never left unguarded.
        rooms.sort(
                Comparator.comparing((Filling f) -> f.room.spot() != map.goal())
                        .thenComparingDouble(f -> -f.facts.depth()));
        int left = recipe.poi().maxMobs();
        for (Filling filling : rooms) {
            int spot = filling.room.spot();
            Inside inside = filling.inside();
            List<Piece.Post> posts =
                    filling.posts.stream()
                            .filter(post -> post.role() == Piece.Post.Role.GUARD)
                            // What it stood on may be gone.
                            .filter(post ->
                                    !history.damaged() || post.y() == filling.room.box().from().y())
                            .toList();
            captives(inside, site, history, filling, markers);
            if (spot == map.entrance() && posts.isEmpty() || filling.boss) {
                continue;
            }
            List<Weighted> who =
                    inside.mobs().stream()
                            .filter(mob ->
                                    mob.dimensions().isEmpty()
                                            || mob.dimensions().contains(site.dimension()))
                            .map(mob -> new Weighted(mob.id(), mob.weight()))
                            .toList();
            // Also when none of the room's own live in this dimension.
            if (who.isEmpty() || history.damaged() && !history.mobs().isEmpty()) {
                who = history.mobs();
            }
            int count =
                    inside.guards().min()
                            + filling.random.nextInt(
                                    inside.guards().max() - inside.guards().min() + 1);
            if (history.kind() == History.Kind.OCCUPIED) {
                count = Math.max(1, count);
            } else if (history.damaged()) {
                count = Math.min(count, 1);
            }
            // A goal too small for its boss is guarded instead.
            if (inside.boss().filter(boss -> spot == map.goal() || boss.anywhere()).isPresent()) {
                count = Math.max(count, 2);
            }
            if (!posts.isEmpty() && history.kind() != History.Kind.ABANDONED) {
                // Nobody waits at the door who doesn't have to.
                count = spot == map.entrance() ? posts.size() : Math.max(count, posts.size());
            }
            count = Math.min(count, left);
            for (Piece.Post post : posts) {
                if (count == 0 || post.who().isEmpty() && who.isEmpty()) {
                    break;
                }
                List<Weighted> choices = who;
                markers.add(
                        new Marker(
                                Marker.Kind.POST,
                                post.who().orElseGet(() -> Weighted.pick(choices, filling.random)),
                                new Pos(post.x(), post.y(), post.z()),
                                post.facing(),
                                spot));
                count--;
                left--;
            }
            if (count == 0 || who.isEmpty() || spot == map.entrance()) {
                continue;
            }
            RoomSpace space = filling.space;
            List<int[]> free = new ArrayList<>();
            for (int x = 0; x < space.width; x++) {
                for (int z = 0; z < space.length; z++) {
                    if (space.free(x, z) && !space.kept(x, z) && !space.taken(x, 1, z)) {
                        free.add(new int[] {x, z});
                    }
                }
            }
            Collections.shuffle(free, filling.random);
            Pos corner = space.box.from();
            for (int i = 0; i < Math.min(count, free.size()); i++) {
                int x = free.get(i)[0];
                int z = free.get(i)[1];
                markers.add(
                        new Marker(
                                Marker.Kind.MOB,
                                Weighted.pick(who, filling.random),
                                new Pos(corner.x() + x, corner.y(), corner.z() + z),
                                toward(filling.door[0] - x, filling.door[1] - z),
                                spot));
                left--;
            }
        }
    }

    /** How likely each cell after the first has somebody in it. */
    private static final double HELD = 0.6;

    /** Who is held in the room. In a ruin they are long gone. */
    private static void captives(
            Inside inside, Site site, History history, Filling filling, List<Marker> markers) {
        List<Piece.Post> cells = filling.posts.stream().filter(Piece.Post::captive).toList();
        if (cells.isEmpty() || history.damaged()) {
            return;
        }
        List<Weighted> who =
                inside.captives().stream()
                        .filter(mob ->
                                mob.dimensions().isEmpty()
                                        || mob.dimensions().contains(site.dimension()))
                        .map(mob -> new Weighted(mob.id(), mob.weight()))
                        .toList();
        boolean first = true;
        for (Piece.Post cell : cells) {
            if (cell.who().isEmpty() && who.isEmpty()
                    || !first && filling.random.nextDouble() >= HELD) {
                continue;
            }
            first = false;
            markers.add(
                    new Marker(
                            Marker.Kind.CAPTIVE,
                            cell.who().orElseGet(() -> Weighted.pick(who, filling.random)),
                            new Pos(cell.x(), cell.y(), cell.z()),
                            cell.facing(),
                            filling.room.spot()));
        }
    }
}
