package io.github.virtuouz.slop.poi.world;

import io.github.virtuouz.slop.poi.planner.Key;
import io.github.virtuouz.slop.poi.planner.Site;
import io.github.virtuouz.slop.poi.planner.Step;
import io.github.virtuouz.slop.poi.planner.StepContext;
import io.github.virtuouz.slop.poi.planner.data.History;
import io.github.virtuouz.slop.poi.planner.data.Weighted;
import io.github.virtuouz.slop.poi.planner.plan.Box;
import io.github.virtuouz.slop.poi.planner.plan.Door;
import io.github.virtuouz.slop.poi.planner.plan.Facing;
import io.github.virtuouz.slop.poi.planner.plan.Marker;
import io.github.virtuouz.slop.poi.planner.plan.Opening;
import io.github.virtuouz.slop.poi.planner.plan.Pos;
import io.github.virtuouz.slop.poi.planner.plan.Room;
import io.github.virtuouz.slop.poi.planner.plan.Stairs;
import io.github.virtuouz.slop.poi.planner.plan.Volume;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.Set;

/**
 * A plan written by hand, to build with until the planner has steps for walls and rooms: a hall of
 * two rooms with a tower in one corner, stretched to the site. It ignores the room map.
 *
 * <p>As in a site, y 0 is the first free block above the entrance's floor, so the floor is at -1.
 * Under ground it has no openings and no stairs: nothing may be left open to a cave.
 */
final class TestBuildingStep implements Step {
    static final String FENCE = "slop_poi:fence";
    static final String LIGHT = "slop_poi:light";
    static final String WATER = "slop_poi:water";

    @Override
    public String name() {
        return "test_building";
    }

    @Override
    public Set<Key<?>> inputs() {
        return Set.of(Key.THEME);
    }

    @Override
    public Set<Key<?>> outputs() {
        return Set.of(Key.VOLUMES, Key.ROOMS, Key.DOORS, Key.STAIRS, Key.OPENINGS, Key.MARKERS);
    }

    @Override
    public Optional<String> run(StepContext context) {
        Site site = context.site();
        int width = Math.min(site.width(), 40);
        int length = Math.min(site.length(), 24);
        int height = Math.min(site.height(), 6);
        if (width < 7 || length < 7 || height < 5) {
            return Optional.of("the test building needs 7 by 7 by 5");
        }
        int middle = width / 2;
        Box hall = new Box(new Pos(0, -1, 0), width, height, length);
        Box tower = new Box(new Pos(0, -1, 0), 7, Math.min(site.height(), 12), 7);
        context.put(Key.VOLUMES, List.of(new Volume("hall", hall), new Volume("tower", tower)));
        context.put(
                Key.ROOMS,
                List.of(
                        new Room(0, new Box(new Pos(1, 0, 1), middle - 1, height - 2, length - 2)),
                        new Room(
                                1,
                                new Box(
                                        new Pos(middle + 1, 0, 1),
                                        width - middle - 2,
                                        height - 2,
                                        length - 2))));
        context.put(
                Key.DOORS,
                List.of(
                        new Door(
                                0,
                                1,
                                new Box(new Pos(middle, 0, length / 2), 1, 2, 1),
                                Facing.EAST)));
        // Up along the north wall of the second room.
        boolean buried = site.kind().equals("slop_poi:underground");
        context.put(
                Key.STAIRS,
                !buried && middle >= height
                        ? List.of(
                                new Stairs(
                                        "straight",
                                        new Box(
                                                new Pos(width - height, 0, 1),
                                                height - 1,
                                                height - 1,
                                                1),
                                        Facing.WEST))
                        : List.of());
        List<Opening> openings = new ArrayList<>();
        if (!buried) {
            openings.add(entrance(site.entrance(), width, length));
            for (int x = 8; x + 3 <= width; x += 4) {
                openings.add(window(new Pos(x, 1, 0), Facing.NORTH));
                openings.add(window(new Pos(x, 1, length - 1), Facing.SOUTH));
            }
        }
        context.put(Key.OPENINGS, List.copyOf(openings));
        context.put(Key.MARKERS, markers(context, width, length));
        return Optional.empty();
    }

    private static Opening window(Pos from, Facing facing) {
        return new Opening("window", new Box(from, 2, 1, 1), facing);
    }

    private static Opening entrance(Facing side, int width, int length) {
        // Beside the dividing wall and clear of the tower.
        Box box =
                switch (side) {
                    case NORTH -> new Box(new Pos(width - 3, 0, 0), 1, 2, 1);
                    case SOUTH -> new Box(new Pos(width / 2 - 2, 0, length - 1), 1, 2, 1);
                    case WEST -> new Box(new Pos(0, 0, length - 3), 1, 2, 1);
                    case EAST -> new Box(new Pos(width - 1, 0, length / 2), 1, 2, 1);
                };
        return new Opening("doorway", box, side);
    }

    private static List<Marker> markers(StepContext context, int width, int length) {
        History history = context.recipe().histories().get(context.get(Key.THEME).history());
        Random random = context.random();
        List<Marker> markers = new ArrayList<>();
        // A rail and a channel long enough to cross chunk borders.
        for (int x = 2; x < width - 2; x++) {
            markers.add(furniture(FENCE, x, 0, length - 4));
            markers.add(furniture(WATER, x, -1, length - 3));
        }
        for (int x = 3; x < width - 1; x += 6) {
            markers.add(furniture(LIGHT, x, 0, length - 2));
        }
        for (int x : new int[] {2, width - 3}) {
            if (!history.loot().isEmpty()) {
                markers.add(
                        new Marker(
                                Marker.Kind.LOOT,
                                Weighted.pick(history.loot(), random),
                                new Pos(x, 0, 2),
                                Facing.SOUTH,
                                x == 2 ? 0 : 1));
            }
            if (!history.mobs().isEmpty()) {
                markers.add(
                        new Marker(
                                Marker.Kind.MOB,
                                Weighted.pick(history.mobs(), random),
                                new Pos(x, 0, length / 2 - 1),
                                Facing.SOUTH,
                                x == 2 ? 0 : 1));
            }
        }
        return List.copyOf(markers);
    }

    private static Marker furniture(String id, int x, int y, int z) {
        return new Marker(Marker.Kind.FURNITURE, id, new Pos(x, y, z), Facing.SOUTH, 0);
    }
}
