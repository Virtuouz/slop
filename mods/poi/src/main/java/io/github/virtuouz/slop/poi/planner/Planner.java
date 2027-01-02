package io.github.virtuouz.slop.poi.planner;

import io.github.virtuouz.slop.poi.planner.plan.Plan;
import io.github.virtuouz.slop.poi.planner.plan.RoomMap;
import io.github.virtuouz.slop.poi.planner.plan.Theme;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiConsumer;

/**
 * The steps that turn a recipe, a site and a seed into a plan. The same three give the same plan. A
 * planner never changes, so any number of threads can use one.
 */
public final class Planner {
    /**
     * How often a plan is tried before giving up. On a small site most maps can have too many
     * rooms, and only another attempt draws a smaller one.
     */
    static final int ATTEMPTS = 32;

    /** For a place of parts, every one of which is planned with attempts of its own. */
    private static final int ATTEMPTS_AT_PARTS = 12;

    /**
     * For a place of halls or of very many rooms: one try in ten has them all beside what they
     * connect to.
     */
    private static final int ATTEMPTS_AT_MANY = 128;

    /** A plan, or why there is none. */
    public record Result(Optional<Plan> plan, String reason) {}

    private final List<Step> steps;

    public Planner(List<Step> steps) {
        this.steps = List.copyOf(steps);
        Set<String> names = new HashSet<>();
        Set<Key<?>> made = new HashSet<>();
        for (Step step : this.steps) {
            if (!names.add(step.name())) {
                throw new IllegalArgumentException("Two steps are called " + step.name());
            }
            if (!made.containsAll(step.inputs())) {
                throw new IllegalArgumentException(
                        "No step before " + step.name() + " makes all that it reads");
            }
            made.addAll(step.outputs());
        }
        if (!made.contains(Key.THEME)) {
            throw new IllegalArgumentException("No step chooses the theme");
        }
    }

    public static Planner standard() {
        return new Planner(
                List.of(
                        new ThemeStep(),
                        new MapStep(),
                        new RoomStep(),
                        new LayoutStep(),
                        new FurnishStep(),
                        new WalkStep(),
                        new HistoryStep()));
    }

    public List<Step> steps() {
        return steps;
    }

    /** A planner with another step in place of the one with this name. */
    public Planner replace(String name, Step step) {
        List<Step> changed = new ArrayList<>(steps);
        changed.set(indexOf(name), step);
        return new Planner(changed);
    }

    /** A planner with a step added right after the one with this name. */
    public Planner after(String name, Step step) {
        List<Step> changed = new ArrayList<>(steps);
        changed.add(indexOf(name) + 1, step);
        return new Planner(changed);
    }

    private int indexOf(String name) {
        int index = find(name);
        if (index < 0) {
            throw new IllegalArgumentException("There is no step " + name);
        }
        return index;
    }

    private int find(String name) {
        for (int i = 0; i < steps.size(); i++) {
            if (steps.get(i).name().equals(name)) {
                return i;
            }
        }
        return -1;
    }

    public Result plan(Recipe recipe, Site site, long seed) {
        return plan(recipe, site, seed, (why, map) -> {});
    }

    /**
     * @param failed told of every attempt that failed, with the room map as far as it got
     */
    public Result plan(Recipe recipe, Site site, long seed, BiConsumer<String, RoomMap> failed) {
        if (recipe.assembly().isPresent()) {
            return forParts().plan(recipe, site, seed, failed, ATTEMPTS_AT_PARTS);
        }
        boolean many =
                recipe.purpose().roomCount().max() >= MapStep.MANY || recipe.poi().storey() > 0;
        return plan(recipe, site, seed, failed, many ? ATTEMPTS_AT_MANY : ATTEMPTS);
    }

    /** The same steps, but with the parts in place of one building's map, rooms and layout. */
    private Planner forParts() {
        List<Step> changed = new ArrayList<>();
        for (Step step : steps) {
            if (step.name().equals(LayoutStep.NAME)) {
                changed.add(new ComposeStep());
            } else if (!step.name().equals(MapStep.NAME) && !step.name().equals(RoomStep.NAME)) {
                changed.add(step);
            }
        }
        return new Planner(changed);
    }

    private Result plan(
            Recipe recipe, Site site, long seed, BiConsumer<String, RoomMap> failed, int attempts) {
        String reason = "";
        // What there was before each step, to go back to.
        List<Map<Key<?>, Object>> before = new ArrayList<>(Collections.nCopies(steps.size(), null));
        int first = 0;
        for (int attempt = 0; attempt < attempts; attempt++) {
            Map<Key<?>, Object> values = new HashMap<>(first == 0 ? Map.of() : before.get(first));
            Optional<String> failure = Optional.empty();
            Optional<String> redo = Optional.empty();
            for (int i = first; i < steps.size(); i++) {
                Step step = steps.get(i);
                before.set(i, new HashMap<>(values));
                StepContext context = new StepContext(recipe, site, seed, attempt, step, values);
                failure = step.run(context).map(why -> step.name() + ": " + why);
                if (failure.isPresent()) {
                    redo = step.redoFrom();
                    break;
                }
                for (Key<?> key : step.outputs()) {
                    Object value = context.values().get(key);
                    if (value == null) {
                        throw new IllegalStateException(
                                step.name() + " didn't write " + key.name());
                    }
                    values.put(key, value);
                }
            }
            if (failure.isEmpty()) {
                return new Result(Optional.of(assemble(recipe, seed, values)), "");
            }
            reason = failure.get();
            failed.accept(reason, value(values, Key.ROOM_MAP, RoomMap.EMPTY));
            // Back once to where the step says, and if that was done, to the start.
            first = first == 0 ? Math.max(0, redo.map(this::find).orElse(0)) : 0;
        }
        return new Result(Optional.empty(), reason);
    }

    @SuppressWarnings("unchecked") // each key only ever holds its own type
    private static <T> T value(Map<Key<?>, Object> values, Key<T> key, T fallback) {
        return (T) values.getOrDefault(key, fallback);
    }

    private static Plan assemble(Recipe recipe, long seed, Map<Key<?>, Object> values) {
        Theme theme = (Theme) values.get(Key.THEME);
        return new Plan(
                recipe.id(),
                theme,
                seed,
                value(values, Key.ROOM_MAP, RoomMap.EMPTY),
                value(values, Key.VOLUMES, List.of()),
                value(values, Key.ROOMS, List.of()),
                value(values, Key.DOORS, List.of()),
                value(values, Key.STAIRS, List.of()),
                value(values, Key.OPENINGS, List.of()),
                value(values, Key.MARKERS, List.of()),
                value(values, Key.DAMAGE, Optional.empty()),
                value(values, Key.GROUNDS, Optional.empty()));
    }
}
