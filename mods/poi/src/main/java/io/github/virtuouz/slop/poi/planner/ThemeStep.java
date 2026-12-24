package io.github.virtuouz.slop.poi.planner;

import io.github.virtuouz.slop.poi.planner.data.Size;
import io.github.virtuouz.slop.poi.planner.data.Weighted;
import io.github.virtuouz.slop.poi.planner.plan.Theme;
import java.util.Optional;
import java.util.Random;
import java.util.Set;

/** Chooses the style and history of a place, after checking that the site can take it. */
public final class ThemeStep implements Step {
    public static final String NAME = "theme";

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public Set<Key<?>> inputs() {
        return Set.of();
    }

    @Override
    public Set<Key<?>> outputs() {
        return Set.of(Key.THEME);
    }

    @Override
    public Optional<String> run(StepContext context) {
        Recipe recipe = context.recipe();
        Site site = context.site();
        String needed = recipe.poi().site().kind();
        if (!site.kind().equals(needed)) {
            return Optional.of("the site is " + site.kind() + ", not " + needed + " as needed");
        }
        Size size = recipe.poi().size();
        if (site.width() < size.width().min()
                || site.length() < size.length().min()
                || site.height() < size.height().min()) {
            return Optional.of("the site is too small");
        }
        // A retry should fix the plan, not turn it into another place.
        Random random = context.steadyRandom();
        context.put(
                Key.THEME,
                new Theme(
                        Weighted.pick(recipe.poi().styles(), random),
                        Weighted.pick(recipe.poi().histories(), random)));
        return Optional.empty();
    }
}
