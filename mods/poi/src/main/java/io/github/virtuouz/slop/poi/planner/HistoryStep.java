package io.github.virtuouz.slop.poi.planner;

import io.github.virtuouz.slop.poi.planner.data.History;
import io.github.virtuouz.slop.poi.planner.plan.Box;
import io.github.virtuouz.slop.poi.planner.plan.Damage;
import io.github.virtuouz.slop.poi.planner.plan.Facing;
import io.github.virtuouz.slop.poi.planner.plan.Marker;
import io.github.virtuouz.slop.poi.planner.plan.Opening;
import io.github.virtuouz.slop.poi.planner.plan.Pos;
import io.github.virtuouz.slop.poi.planner.plan.Room;
import io.github.virtuouz.slop.poi.planner.plan.Volume;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.Set;

/** Works on the furnished, walked house. The second walk can veto a fall of rubble. */
final class HistoryStep implements Step {
    @Override
    public String name() {
        return "history";
    }

    @Override
    public Set<Key<?>> inputs() {
        return Set.of(
                Key.THEME,
                Key.ROOM_MAP,
                Key.ROOMS,
                Key.VOLUMES,
                Key.DOORS,
                Key.STAIRS,
                Key.OPENINGS,
                Key.MARKERS,
                FurnishStep.GROUPS);
    }

    @Override
    public Set<Key<?>> outputs() {
        return Set.of(Key.OPENINGS, Key.MARKERS, Key.DAMAGE);
    }

    @Override
    public Optional<String> run(StepContext context) {
        History history = context.recipe().histories().get(context.get(Key.THEME).history());
        List<Marker> whole = context.get(Key.MARKERS);
        List<Opening> ways = context.get(Key.OPENINGS);
        context.put(Key.DAMAGE, Optional.empty());
        context.put(Key.MARKERS, whole);
        context.put(Key.OPENINGS, ways);
        if (history == null || !history.damaged() || context.get(Key.ROOMS).isEmpty()) {
            return Optional.empty();
        }

        Random random = context.random();
        Damage damage = source(context, history, random);
        List<Marker> kept = furniture(context, damage, history, whole);
        List<Opening> openings = new ArrayList<>(ways);
        List<Marker> fallen = new ArrayList<>();
        for (Room room : context.get(Key.ROOMS)) {
            weather(context, room, damage, kept, openings, fallen, random);
        }
        List<Marker> finished = new ArrayList<>(kept);
        finished.addAll(fallen);
        if (!walk(context, openings, finished)) {
            // Try again with the floor clear. Webs above head height can stay.
            finished.removeIf(
                    marker -> marker.kind() == Marker.Kind.FURNITURE && fallen.contains(marker));
            if (!walk(context, openings, finished)) {
                return Optional.of("the damaged plan failed the walk");
            }
        }
        context.put(Key.DAMAGE, Optional.of(damage));
        context.put(Key.OPENINGS, List.copyOf(openings));
        context.put(Key.MARKERS, List.copyOf(finished));
        return Optional.empty();
    }

    private static boolean walk(StepContext context, List<Opening> openings, List<Marker> markers) {
        return Walkthrough.walk(
                        context.get(Key.ROOM_MAP),
                        context.get(Key.ROOMS),
                        context.get(Key.DOORS),
                        context.get(Key.STAIRS),
                        openings,
                        markers,
                        context.grounds())
                .problems()
                .isEmpty();
    }

    /** Prefer a real hearth, otherwise a low outside corner. Rain starts on a high eave. */
    private static Damage source(StepContext context, History history, Random random) {
        boolean fire = history.kind() == History.Kind.BURNED;
        List<Room> rooms = context.get(Key.ROOMS);
        Facing front = context.site().entrance();
        List<Volume> volumes = context.get(Key.VOLUMES);
        Pos source = null;
        double best = Double.NEGATIVE_INFINITY;
        for (Room room : rooms) {
            Box box = room.box();
            Pos from = box.from();
            int ceiling = from.y() + box.height();
            double score =
                    (fire ? -Math.abs(room.floor()) : room.floor()) * 5
                            + (room.outer().contains(front) ? 3 : room.outer().isEmpty() ? 0 : 1)
                            + random.nextDouble();
            if (!fire && ceiling == roof(volumes, from.x(), from.z())) {
                score += 200;
            }
            if (score > best) {
                best = score;
                Facing side =
                        room.outer().contains(front) || room.outer().isEmpty()
                                ? front
                                : room.outer().getFirst();
                int x = edge(box.width(), RoomSpace.dx(side), random);
                int z = edge(box.length(), RoomSpace.dz(side), random);
                source = new Pos(from.x() + x, fire ? from.y() : ceiling, from.z() + z);
            }
        }
        if (fire) {
            source =
                    context.get(Key.MARKERS).stream()
                            .filter(marker -> marker.id().equals(Marker.FIREPLACE))
                            .map(Marker::pos)
                            .min(Comparator.comparingInt(Pos::y))
                            .orElse(source);
        }
        double radius = fire ? 2 + 13 * history.damage() : 1 + 4 * history.damage();
        // A table rotting away mustn't give the house a new window or balcony.
        List<Marker> againstWalls =
                context.get(Key.MARKERS).stream()
                        .filter(marker -> againstWall(volumes, marker.pos()))
                        .toList();
        return new Damage(source, context.site().climate(), fire, radius, againstWalls);
    }

    private static boolean againstWall(List<Volume> volumes, Pos pos) {
        for (Volume volume : volumes) {
            Box box = volume.box();
            int x = pos.x() - box.from().x();
            int z = pos.z() - box.from().z();
            if (x == 1 || z == 1 || x == box.width() - 2 || z == box.length() - 2) {
                return true;
            }
        }
        return false;
    }

    private static int edge(int width, int direction, Random random) {
        return direction < 0 ? 0 : direction > 0 ? width - 1 : random.nextInt(width);
    }

    /** Take a whole piece, including everything hanging from it. Keep the hearth and chests. */
    private static List<Marker> furniture(
            StepContext context, Damage damage, History history, List<Marker> whole) {
        Set<Marker> removed = new HashSet<>();
        for (FurnishStep.Group group : context.get(FurnishStep.GROUPS)) {
            boolean lost = group.dark();
            boolean keep = false;
            for (Marker marker : group.blocks()) {
                Pos pos = marker.pos();
                lost |= damage.reach(pos.x(), pos.y(), pos.z()) >= 0;
                keep |= marker.kind() == Marker.Kind.LOOT || marker.id().equals(Marker.FIREPLACE);
            }
            if (lost && !keep) {
                removed.addAll(group.blocks());
            }
        }
        return whole.stream()
                .filter(marker -> !removed.contains(marker))
                .filter(marker ->
                        history.light() > 0
                                || !marker.id().startsWith("minecraft:lantern[")
                                        && !marker.id().startsWith("minecraft:soul_lantern["))
                .toList();
    }

    /** Open only a room ceiling directly under the sky. Never cut a floor or a stairwell. */
    private static void weather(
            StepContext context,
            Room room,
            Damage damage,
            List<Marker> kept,
            List<Opening> openings,
            List<Marker> fallen,
            Random random) {
        Box box = room.box();
        Pos from = box.from();
        int ceiling = from.y() + box.height();
        RoomSpace space =
                new RoomSpace(
                        room,
                        context.get(Key.DOORS),
                        context.get(Key.STAIRS),
                        context.get(Key.OPENINGS),
                        1);
        for (Marker marker : kept) {
            if (marker.spot() != room.spot()) {
                continue;
            }
            if (marker.kind() == Marker.Kind.BOSS) {
                return;
            }
            int x = marker.pos().x() - from.x();
            int z = marker.pos().z() - from.z();
            if (space.inside(x, z)) {
                space.stand(x, z);
                if (marker.kind() == Marker.Kind.LOOT) {
                    space.keep(
                            x + RoomSpace.dx(marker.facing()), z + RoomSpace.dz(marker.facing()));
                }
            }
        }
        List<Volume> volumes = context.get(Key.VOLUMES);
        boolean web = false;
        boolean rubble = false;
        for (int i = 0; i < box.width(); i++) {
            for (int j = 0; j < box.length(); j++) {
                if (!space.free(i, j) || space.kept(i, j)) {
                    continue;
                }
                int x = from.x() + i;
                int z = from.z() + j;
                double reach = damage.roofReach(x, ceiling, z);
                boolean edge = i == 0 || j == 0 || i == box.width() - 1 || j == box.length() - 1;
                if (reach >= random.nextDouble() - 0.5 && ceiling == roof(volumes, x, z)) {
                    Pos hole = new Pos(x, ceiling, z);
                    openings.add(new Opening("breach", new Box(hole, 1, 1, 1), Facing.NORTH));
                    if ((!rubble || random.nextInt(5) == 0)
                            && !space.cuts(List.of(new int[] {i, j}))) {
                        fallen.add(
                                new Marker(
                                        Marker.Kind.FURNITURE,
                                        debris(damage, random),
                                        new Pos(x, from.y(), z),
                                        Facing.NORTH,
                                        room.spot()));
                        space.stand(i, j);
                        rubble = true;
                    }
                } else if (!damage.fire() && !web && edge && ceiling - from.y() >= 3) {
                    // Tucked against the intact ceiling, above head height.
                    fallen.add(
                            new Marker(
                                    Marker.Kind.DECOR,
                                    "minecraft:cobweb",
                                    new Pos(x, ceiling - 1, z),
                                    Facing.NORTH,
                                    room.spot()));
                    web = true;
                }
            }
        }
    }

    private static int roof(List<Volume> volumes, int x, int z) {
        int roof = Integer.MIN_VALUE;
        for (Volume volume : volumes) {
            Box box = volume.box();
            Pos from = box.from();
            if (x >= from.x()
                    && x < from.x() + box.width()
                    && z >= from.z()
                    && z < from.z() + box.length()) {
                roof = Math.max(roof, from.y() + box.height() - 1);
            }
        }
        return roof;
    }

    private static String debris(Damage damage, Random random) {
        if (damage.fire() && random.nextBoolean()) {
            return "minecraft:blackstone";
        }
        return switch (damage.climate()) {
            case COLD -> "minecraft:snow_block";
            case DESERT -> "minecraft:sand";
            case NETHER -> "minecraft:basalt";
            case MILD -> damage.fire() ? "minecraft:cobbled_deepslate" : "minecraft:moss_block";
        };
    }
}
