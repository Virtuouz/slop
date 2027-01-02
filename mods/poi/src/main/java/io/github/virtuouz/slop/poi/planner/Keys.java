package io.github.virtuouz.slop.poi.planner;

import io.github.virtuouz.slop.poi.planner.data.History;
import io.github.virtuouz.slop.poi.planner.data.Lock;
import io.github.virtuouz.slop.poi.planner.data.Piece;
import io.github.virtuouz.slop.poi.planner.data.Weighted;
import io.github.virtuouz.slop.poi.planner.plan.Facing;
import io.github.virtuouz.slop.poi.planner.plan.Marker;
import io.github.virtuouz.slop.poi.planner.plan.Pos;
import io.github.virtuouz.slop.poi.planner.plan.RoomMap;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;

/** Puts the key of a place where its map wants it: in a chest, on a hook, or with somebody. */
final class Keys {
    /** The block that takes a key and gives each player something once. */
    static final String VAULT = "minecraft:vault";

    private final Recipe recipe;
    private final RoomMap map;
    private final History history;
    private final List<Marker> markers;
    private final Random random;
    private final boolean doors;

    /**
     * @param doors whether the style builds locked doors; else they are open
     */
    Keys(
            Recipe recipe,
            RoomMap map,
            History history,
            List<Marker> markers,
            Random random,
            boolean doors) {
        this.recipe = recipe;
        this.map = map;
        this.history = history;
        this.markers = markers;
        this.random = random;
        this.doors = doors;
    }

    static boolean vault(Marker marker) {
        return marker.container().filter(block -> block.startsWith(VAULT)).isPresent();
    }

    /**
     * @return what is wrong, if there is a lock and no place for its key
     */
    Optional<String> put(Map<Integer, List<Piece.Post>> hooks) {
        if (recipe.poi().key().isEmpty()) {
            if (markers.stream().anyMatch(Keys::vault)) {
                return Optional.of("there is a vault, but the place has no key");
            }
            boolean locked =
                    map.connections().stream().anyMatch(way -> way.mark() == RoomMap.Mark.LOCKED);
            return locked && doors
                    ? Optional.of("there is a locked door, but the place has no key")
                    : Optional.empty();
        }
        Lock lock = recipe.poi().key().get();
        Set<Integer> spots = new LinkedHashSet<>();
        map.connections().forEach(way -> way.key().ifPresent(spots::add));
        for (int spot : spots) {
            if (!put(lock, spot, hooks)) {
                return Optional.of("the key has no place in the room of spot " + spot);
            }
        }
        List<Integer> vaults = markers.stream().filter(Keys::vault).map(Marker::spot).toList();
        if (vaults.isEmpty() || !spots.isEmpty()) {
            return Optional.empty();
        }
        // No door asks for it, only the vault: as far from that as there is a place.
        List<Integer> others = new ArrayList<>();
        for (RoomMap.Spot spot : map.spots()) {
            if (!vaults.contains(spot.id())) {
                others.add(spot.id());
            }
        }
        Collections.shuffle(others, random);
        others.sort(Comparator.comparing(spot -> spot == map.entrance()));
        for (int spot : others) {
            if (put(lock, spot, hooks)) {
                return Optional.empty();
            }
        }
        return Optional.of("no room has a place for the key of the vault");
    }

    private boolean put(Lock lock, int spot, Map<Integer, List<Piece.Post>> hooks) {
        List<Weighted> ways = new ArrayList<>(lock.held());
        while (!ways.isEmpty()) {
            String way = Weighted.pick(ways, random);
            ways.removeIf(one -> one.id().equals(way));
            List<Marker> there = new ArrayList<>();
            switch (way) {
                case Lock.CHEST ->
                        there.addAll(
                                of(spot, Marker.Kind.LOOT).stream()
                                        .filter(m -> !vault(m))
                                        .toList());
                case Lock.GUARD -> {
                    there.addAll(of(spot, Marker.Kind.POST));
                    there.addAll(of(spot, Marker.Kind.MOB));
                }
                case Lock.CAPTIVE ->
                        there.addAll(
                                of(spot, Marker.Kind.CAPTIVE).stream()
                                        .filter(m -> m.id().equals("minecraft:villager"))
                                        .toList());
                default -> {
                    // What it hung on may be gone.
                    if (!history.damaged()) {
                        for (Piece.Post hook : hooks.getOrDefault(spot, List.of())) {
                            Pos pos = new Pos(hook.x(), hook.y(), hook.z());
                            there.add(key(way, pos, hook.facing(), spot));
                        }
                    }
                }
            }
            if (!there.isEmpty()) {
                Marker holder = there.get(random.nextInt(there.size()));
                markers.add(key(way, holder.pos(), holder.facing(), spot));
                return true;
            }
        }
        return false;
    }

    private List<Marker> of(int spot, Marker.Kind kind) {
        return markers.stream().filter(m -> m.spot() == spot && m.kind() == kind).toList();
    }

    private static Marker key(String way, Pos pos, Facing facing, int spot) {
        return new Marker(Marker.Kind.KEY, way, pos, facing, spot);
    }
}
