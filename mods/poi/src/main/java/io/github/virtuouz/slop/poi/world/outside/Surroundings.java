package io.github.virtuouz.slop.poi.world.outside;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.poi.planner.data.Around;
import io.github.virtuouz.slop.poi.planner.data.IntRange;
import io.github.virtuouz.slop.poi.planner.data.Piece;
import io.github.virtuouz.slop.poi.planner.plan.Box;
import io.github.virtuouz.slop.poi.planner.plan.Marker;
import io.github.virtuouz.slop.poi.planner.plan.Plan;
import io.github.virtuouz.slop.poi.planner.plan.Pos;
import io.github.virtuouz.slop.poi.planner.plan.Volume;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.function.BiFunction;
import java.util.function.BiPredicate;
import net.minecraft.core.Direction;

/**
 * Where the road, the fence and the things around a house are, chosen once when the place is
 * planned and saved with it, blocks and all.
 *
 * @param road its columns' outline, empty without one
 * @param fence the rectangle the fence runs along
 */
public record Surroundings(Optional<Box> road, Optional<Box> fence, List<Stand> stands) {
    static final Surroundings NONE =
            new Surroundings(Optional.empty(), Optional.empty(), List.of());

    /**
     * One thing.
     *
     * @param box what it is built in; its y is the height a player walks at beside it
     * @param states blocks; one that is filled has its loot table behind a bar, and somebody who
     *     stands there is {@code guard} or {@code captive}, a side and a mob, with bars between
     * @param cells for each block x, y, z and the number of its state, one after the other
     */
    public record Stand(Box box, boolean drape, List<String> states, List<Integer> cells) {
        static final Codec<Stand> CODEC =
                RecordCodecBuilder.create(instance ->
                        instance.group(
                                        Box.CODEC.fieldOf("box").forGetter(Stand::box),
                                        Codec.BOOL.fieldOf("drape").forGetter(Stand::drape),
                                        Codec.STRING
                                                .listOf()
                                                .fieldOf("states")
                                                .forGetter(Stand::states),
                                        Codec.INT.listOf().fieldOf("cells").forGetter(Stand::cells))
                                .apply(instance, Stand::new));
    }

    static final Codec<Surroundings> CODEC =
            RecordCodecBuilder.create(instance ->
                    instance.group(
                                    Box.CODEC.optionalFieldOf("road").forGetter(Surroundings::road),
                                    Box.CODEC
                                            .optionalFieldOf("fence")
                                            .forGetter(Surroundings::fence),
                                    Stand.CODEC
                                            .listOf()
                                            .fieldOf("stands")
                                            .forGetter(Surroundings::stands))
                            .apply(instance, Surroundings::new));

    static final String GUARD = "guard";
    static final String CAPTIVE = "captive";

    private static final String OVER = "over";

    private static final int FURTHER = 8;

    private static final int TRIES = 24;

    /** How much the land under a level thing may differ, and how far it may be from the door's. */
    private static final int UNEVEN = 3;

    private static final int OFF = 5;

    /** Flat rectangles, both ends included. */
    private record Area(int x0, int z0, int x1, int z1) {
        static Area of(int ax, int az, int bx, int bz) {
            return new Area(Math.min(ax, bx), Math.min(az, bz), Math.max(ax, bx), Math.max(az, bz));
        }

        static Area of(Box box) {
            return new Area(
                    box.from().x(),
                    box.from().z(),
                    box.from().x() + box.width() - 1,
                    box.from().z() + box.length() - 1);
        }

        Area wider(int by) {
            return new Area(x0 - by, z0 - by, x1 + by, z1 + by);
        }

        Area with(Area o) {
            return new Area(
                    Math.min(x0, o.x0), Math.min(z0, o.z0), Math.max(x1, o.x1), Math.max(z1, o.z1));
        }

        boolean meets(Area o) {
            return x0 <= o.x1 && o.x0 <= x1 && z0 <= o.z1 && o.z0 <= z1;
        }

        Box box(int y, int height) {
            return new Box(new Pos(x0, y, z0), x1 - x0 + 1, height, z1 - z0 + 1);
        }

        /** The last column in a direction. */
        int edge(Direction side) {
            return switch (side) {
                case NORTH -> z0;
                case SOUTH -> z1;
                case WEST -> x0;
                default -> x1;
            };
        }
    }

    /** All of what stands on the land, or null. */
    private static Area hull(Plan plan) {
        Area hull = null;
        for (Volume volume : plan.volumes()) {
            if (volume.box().from().y() <= 0 && Job.top(volume.box()) > 0) {
                Area one = Area.of(volume.box());
                hull = hull == null ? one : hull.with(one);
            }
        }
        return hull;
    }

    /** Steps from the door to the middle of the road, or 0 without one. */
    static int roadAt(Plan plan, Way way, Around around) {
        return roadAt(hull(plan), way, around);
    }

    private static int roadAt(Area hull, Way way, Around around) {
        if (hull == null || around.road().isEmpty()) {
            return 0;
        }
        Around.Road road = around.road().get();
        int door = way.front().getAxis() == Direction.Axis.X ? way.x() : way.z();
        int before = Math.abs(hull.edge(way.front()) - door);
        return before + road.out() + 1 + road.width() / 2;
    }

    /**
     * @param surface the land's height at a column, empty over water or nothing
     * @param path how many blocks the path from the door is long
     */
    static Surroundings plan(
            Around around,
            Map<String, Piece> pieces,
            Plan plan,
            Way way,
            int path,
            BiFunction<Integer, Integer, Optional<Integer>> surface,
            BiPredicate<Integer, Integer> reach) {
        Area hull = hull(plan);
        if (hull == null || way == null) {
            return NONE;
        }
        return plan(around, pieces, plan, hull, false, way, path, surface, reach);
    }

    /**
     * The same around the head of the stair down to a place below the ground.
     *
     * @param way out of the head
     */
    static Surroundings over(
            Around around,
            Map<String, Piece> pieces,
            Plan plan,
            Way way,
            Box head,
            BiFunction<Integer, Integer, Optional<Integer>> surface,
            BiPredicate<Integer, Integer> reach) {
        Area hull = Area.of(head);
        // What is over the stair is the house for everything else.
        for (Around.Thing thing : around.things()) {
            Piece piece = pieces.get(thing.piece());
            if (thing.from().equals(OVER) && piece != null) {
                int most =
                        piece.variants().stream()
                                .mapToInt(v -> Math.max(v.width(), v.length()))
                                .max()
                                .orElse(0);
                hull = Area.of(head).wider(Math.max(0, (most - head.width() + 1) / 2));
            }
        }
        int path = Math.max(1, roadAt(hull, way, around));
        return plan(around, pieces, plan, hull, true, way, path, surface, reach);
    }

    /** Whether something stands over the stair down, in place of a few broken walls. */
    boolean covered(Box head) {
        return stands.stream()
                .anyMatch(stand -> Job.covers(stand.box(), head.from().x(), head.from().z()));
    }

    private static Surroundings plan(
            Around around,
            Map<String, Piece> pieces,
            Plan plan,
            Area hull,
            boolean below,
            Way way,
            int path,
            BiFunction<Integer, Integer, Optional<Integer>> surface,
            BiPredicate<Integer, Integer> reach) {
        Random random = new Random(plan.seed() * 0x9E3779B97F4A7C15L ^ 0x59A2D);
        List<Area> taken = new ArrayList<>();
        if (below) {
            taken.add(hull.wider(2));
        } else {
            plan.volumes().forEach(v -> taken.add(Area.of(v.box()).wider(2)));
        }
        taken.add(Area.of(way.x(1, -2), way.z(1, -2), way.x(path, 2), way.z(path, 2)));
        Optional<Area> road = road(around, hull, way, reach);
        List<Stand> stands = new ArrayList<>();
        for (Around.Thing thing : around.things()) {
            Piece piece = pieces.get(thing.piece());
            if (random.nextDouble() >= thing.chance() || piece == null) {
                continue;
            }
            Piece.Variant variant = piece.variants().get(random.nextInt(piece.variants().size()));
            if (thing.from().equals(OVER)) {
                if (below) {
                    stands.add(over(piece, variant, way, hull, thing, random));
                }
                continue;
            }
            for (int i = 0; i < TRIES; i++) {
                boolean onRoad = thing.from().equals("road");
                if (onRoad && road.isEmpty()) {
                    break;
                }
                Direction out =
                        switch (thing.from()) {
                            case "left" -> way.front().getClockWise();
                            case "right" -> way.front().getCounterClockWise();
                            case "back" -> way.front().getOpposite();
                            default -> way.front();
                        };
                int turn = Math.floorMod(out.get2DDataValue() + thing.turn(), 4);
                Area area =
                        area(
                                way,
                                hull,
                                out,
                                onRoad ? roadAt(hull, way, around) : -1,
                                // Where its place is taken, a little further out is better than not
                                // at all.
                                pick(thing.out(), random) + (onRoad ? 0 : i * FURTHER / TRIES),
                                pick(thing.along(), random),
                                variant.width(turn),
                                variant.length(turn));
                boolean free =
                        taken.stream().noneMatch(area::meets)
                                && (onRoad || road.isEmpty() || !road.get().meets(area))
                                && reach.test(area.x0, area.z0)
                                && reach.test(area.x1, area.z1);
                Optional<Integer> floor = free ? floor(area, surface) : Optional.empty();
                if (floor.isPresent() && Math.abs(floor.get() - way.y()) <= OFF) {
                    taken.add(area.wider(1));
                    stands.add(
                            stand(
                                    piece,
                                    variant,
                                    turn,
                                    area.box(floor.get(), variant.height()),
                                    thing,
                                    random));
                    break;
                }
            }
        }
        Optional<Box> fence =
                around.fence()
                        .map(line -> hull.wider(line.out() + 1))
                        .filter(area ->
                                reach.test(area.x0, area.z0) && reach.test(area.x1, area.z1))
                        .map(area -> area.box(way.y(), 1));
        return new Surroundings(road.map(area -> area.box(way.y(), 1)), fence, List.copyOf(stands));
    }

    private static Stand over(
            Piece piece,
            Piece.Variant variant,
            Way way,
            Area hull,
            Around.Thing thing,
            Random random) {
        int turn = Math.floorMod(way.front().get2DDataValue() + thing.turn(), 4);
        int x = (hull.x0 + hull.x1) / 2 - variant.width(turn) / 2;
        int z = (hull.z0 + hull.z1) / 2 - variant.length(turn) / 2;
        Box box =
                new Box(
                        new Pos(x, way.y(), z),
                        variant.width(turn),
                        variant.height(),
                        variant.length(turn));
        return stand(piece, variant, turn, box, thing, random);
    }

    private static Optional<Area> road(
            Around around, Area hull, Way way, BiPredicate<Integer, Integer> reach) {
        if (around.road().isEmpty()) {
            return Optional.empty();
        }
        Around.Road road = around.road().get();
        int middle = roadAt(hull, way, around);
        int near = middle - road.width() / 2;
        // Shorter where the game wouldn't build it any more.
        for (int length = road.length(); length >= 6; length--) {
            Area area =
                    Area.of(
                            way.x(near, -length),
                            way.z(near, -length),
                            way.x(near + road.width() - 1, length),
                            way.z(near + road.width() - 1, length));
            if (reach.test(area.x0, area.z0) && reach.test(area.x1, area.z1)) {
                return Optional.of(area);
            }
        }
        return Optional.empty();
    }

    private static int pick(IntRange range, Random random) {
        return range.min() + random.nextInt(range.max() - range.min() + 1);
    }

    /** Where a thing of this size lies, seen from a side of the house or along the road. */
    private static Area area(
            Way way,
            Area hull,
            Direction out,
            int road,
            int away,
            int along,
            int width,
            int length) {
        Direction right = out.getCounterClockWise();
        boolean deepX = out.getAxis() == Direction.Axis.X;
        int deep = deepX ? width : length;
        int wide = deepX ? length : width;
        int nearest;
        int middle;
        if (road >= 0) {
            nearest =
                    (deepX ? way.x(road, 0) * out.getStepX() : way.z(road, 0) * out.getStepZ())
                            + away
                            - deep / 2;
            middle = deepX ? way.z() : way.x();
        } else {
            int step = deepX ? out.getStepX() : out.getStepZ();
            nearest = hull.edge(out) * step + 1 + away;
            middle =
                    out == way.front()
                            ? deepX ? way.z() : way.x()
                            : deepX ? (hull.z0 + hull.z1) / 2 : (hull.x0 + hull.x1) / 2;
        }
        int step = deepX ? out.getStepX() : out.getStepZ();
        int from = nearest * step;
        int to = (nearest + deep - 1) * step;
        int side = middle + along * (deepX ? right.getStepZ() : right.getStepX()) - wide / 2;
        return deepX
                ? Area.of(from, side, to, side + wide - 1)
                : Area.of(side, from, side + wide - 1, to);
    }

    /** The height in the middle, if the corners aren't far from it and nothing is wet. */
    private static Optional<Integer> floor(
            Area area, BiFunction<Integer, Integer, Optional<Integer>> surface) {
        List<Integer> heights = new ArrayList<>();
        int[][] points = {
            {(area.x0 + area.x1) / 2, (area.z0 + area.z1) / 2},
            {area.x0, area.z0},
            {area.x1, area.z0},
            {area.x0, area.z1},
            {area.x1, area.z1}
        };
        for (int[] at : points) {
            Optional<Integer> height = surface.apply(at[0], at[1]);
            if (height.isEmpty()) {
                return height;
            }
            heights.add(height.get());
        }
        if (Collections.max(heights) - Collections.min(heights) > UNEVEN) {
            return Optional.empty();
        }
        Collections.sort(heights);
        return Optional.of(heights.get(2));
    }

    private static Stand stand(
            Piece piece,
            Piece.Variant variant,
            int turn,
            Box box,
            Around.Thing thing,
            Random random) {
        Map<String, Integer> states = new LinkedHashMap<>();
        List<Integer> cells = new ArrayList<>();
        Map<Piece.Fill, Integer> filled = new HashMap<>();
        for (Piece.Cell cell : variant.turns().get(turn)) {
            String id = cell.id();
            Optional<Piece.Fill> fill =
                    piece.fill().stream()
                            .filter(of -> of.of(cell.id()) && of.table().isPresent())
                            .findFirst();
            if (fill.isPresent()
                    && filled.getOrDefault(fill.get(), 0) < fill.get().most()
                    && random.nextDouble() < fill.get().chance()) {
                filled.merge(fill.get(), 1, Integer::sum);
                id = Marker.filled(id, fill.get().table().get());
            }
            cells.add(cell.x());
            cells.add(cell.y() - thing.sink());
            cells.add(cell.z());
            cells.add(states.computeIfAbsent(id, key -> states.size()));
        }
        for (Piece.Post post : variant.posts().get(turn)) {
            if (post.who().isEmpty() || post.role() == Piece.Post.Role.KEY) {
                continue;
            }
            String id =
                    String.join(
                            "|",
                            post.captive() ? CAPTIVE : GUARD,
                            post.facing().name().toLowerCase(Locale.ROOT),
                            post.who().get());
            cells.add(post.x());
            cells.add(post.y() - thing.sink());
            cells.add(post.z());
            cells.add(states.computeIfAbsent(id, key -> states.size()));
        }
        return new Stand(box, thing.drape(), List.copyOf(states.keySet()), List.copyOf(cells));
    }
}
