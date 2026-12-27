package io.github.virtuouz.slop.poi.world;

import io.github.virtuouz.slop.poi.planner.Key;
import io.github.virtuouz.slop.poi.planner.Step;
import io.github.virtuouz.slop.poi.planner.StepContext;
import io.github.virtuouz.slop.poi.planner.plan.Box;
import io.github.virtuouz.slop.poi.planner.plan.Door;
import io.github.virtuouz.slop.poi.planner.plan.Facing;
import io.github.virtuouz.slop.poi.planner.plan.Marker;
import io.github.virtuouz.slop.poi.planner.plan.Pos;
import io.github.virtuouz.slop.poi.planner.plan.Room;
import io.github.virtuouz.slop.poi.planner.plan.Stairs;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.fabricmc.api.ModInitializer;

/**
 * A fixed set of things for the placement tests, in place of the furnishing: two chests, two
 * spiders, and lanterns and fences on what floor is left, away from doors and stairs. The walk step
 * may take a few of the lanterns and fences out again. Places of parts keep their real furnishing:
 * their test walks them, and counts no chests.
 */
public final class TestMarkers implements ModInitializer, Step {
    @Override
    public void onInitialize() {
        // After the furnishing, which this takes the place of: these tests count their own chests.
        PoiWorld.use(PoiWorld.planner().after("furnish", this));
    }

    @Override
    public String name() {
        return "test_markers";
    }

    @Override
    public Set<Key<?>> inputs() {
        return Set.of(Key.ROOMS, Key.DOORS, Key.STAIRS, Key.MARKERS);
    }

    @Override
    public Set<Key<?>> outputs() {
        return Set.of(Key.MARKERS);
    }

    @Override
    public Optional<String> run(StepContext context) {
        if (context.grounds().isPresent()) {
            return Optional.empty();
        }
        List<Room> rooms = new ArrayList<>(context.get(Key.ROOMS));
        rooms.sort(Comparator.comparingInt(r -> -r.box().width() * r.box().length()));
        // The middles of the rooms first, then their other cells.
        List<Marker> free = new ArrayList<>();
        for (int edge = 1; edge >= 0; edge--) {
            for (Room room : rooms) {
                Box box = room.box();
                for (int x = edge; x < box.width() - edge; x++) {
                    for (int z = edge; z < box.length() - edge; z++) {
                        Pos pos = new Pos(box.from().x() + x, box.from().y(), box.from().z() + z);
                        Marker marker =
                                new Marker(
                                        Marker.Kind.FURNITURE,
                                        PlainBuilder.LIGHT,
                                        pos,
                                        Facing.SOUTH,
                                        room.spot());
                        if (free(context, pos) && !free.contains(marker)) {
                            free.add(marker);
                        }
                    }
                }
            }
        }
        if (free.size() < 20) {
            return Optional.of("too little floor for the test's markers");
        }
        List<Marker> markers = new ArrayList<>();
        for (int i = 0; i < free.size(); i += 2) {
            Marker at = free.get(i);
            int n = i / 2;
            Marker.Kind kind =
                    n < 2 ? Marker.Kind.MOB : n < 4 ? Marker.Kind.LOOT : Marker.Kind.FURNITURE;
            String id =
                    n < 2
                            ? "minecraft:spider"
                            : n < 4
                                    ? "minecraft:chests/simple_dungeon"
                                    : n % 4 == 1 ? PlainBuilder.FENCE : PlainBuilder.LIGHT;
            markers.add(new Marker(kind, id, at.pos(), at.facing(), at.spot()));
        }
        context.put(Key.MARKERS, List.copyOf(markers));
        return Optional.empty();
    }

    private static boolean free(StepContext context, Pos pos) {
        for (Stairs stairs : context.get(Key.STAIRS)) {
            if (near(stairs.box(), pos, 1)) {
                return false;
            }
        }
        for (Door door : context.get(Key.DOORS)) {
            if (near(door.box(), pos, 1)
                    || door.passage().stream().anyMatch(box -> near(box, pos, 1))) {
                return false;
            }
        }
        return true;
    }

    private static boolean near(Box box, Pos pos, int around) {
        return pos.x() >= box.from().x() - around
                && pos.x() < box.from().x() + box.width() + around
                && pos.z() >= box.from().z() - around
                && pos.z() < box.from().z() + box.length() + around;
    }
}
