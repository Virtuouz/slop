package io.github.virtuouz.slop.poi.planner;

import io.github.virtuouz.slop.poi.planner.plan.Plan;
import io.github.virtuouz.slop.poi.planner.plan.RoomMap;
import io.github.virtuouz.slop.poi.planner.plan.Theme;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * The steps that turn a recipe, a site and a seed into a plan. The same three give the same plan. A
 * planner never changes, so any number of threads can use one.
 */
public final class Planner {
    /** How often a plan is tried before giving up. */
    private static final int ATTEMPTS = 8;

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
                List.of(new ThemeStep(), new MapStep(), new RoomStep(), new LayoutStep()));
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
        for (int i = 0; i < steps.size(); i++) {
            if (steps.get(i).name().equals(name)) {
                return i;
            }
        }
        throw new IllegalArgumentException("There is no step " + name);
    }

    public Result plan(Recipe recipe, Site site, long seed) {
        String reason = "";
        for (int attempt = 0; attempt < ATTEMPTS; attempt++) {
            Map<Key<?>, Object> values = new HashMap<>();
            Optional<String> failure = Optional.empty();
            for (Step step : steps) {
                StepContext context = new StepContext(recipe, site, seed, attempt, step, values);
                failure = step.run(context).map(why -> step.name() + ": " + why);
                if (failure.isPresent()) {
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
                value(values, Key.MARKERS, List.of()));
    }
}
