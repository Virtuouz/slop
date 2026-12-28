package io.github.virtuouz.slop.poi.planner;

import java.util.Optional;
import java.util.Set;

/**
 * Stands where a single building has its map, rooms and layout: plans every part of a large place
 * with those steps, puts the parts beside each other and joins them to one map.
 */
final class ComposeStep implements Step {
    /** The most a place of parts is wide and long. The game builds 128 blocks to each side. */
    static final int MOST_WIDE = 160;

    @Override
    public String name() {
        return LayoutStep.NAME;
    }

    @Override
    public Set<Key<?>> inputs() {
        return Set.of(Key.THEME);
    }

    @Override
    public Set<Key<?>> outputs() {
        return Set.of(
                Key.ROOM_MAP,
                Key.SPOT_FACTS,
                Key.VOLUMES,
                Key.ROOMS,
                Key.DOORS,
                Key.STAIRS,
                Key.OPENINGS,
                Key.MARKERS,
                Key.GROUNDS);
    }

    @Override
    public Optional<String> run(StepContext context) {
        Composition composition = new Composition(context);
        String failure = composition.compose();
        if (failure == null) {
            failure = composition.write();
        }
        return Optional.ofNullable(failure);
    }
}
