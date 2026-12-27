package io.github.virtuouz.slop.poi.planner;

import io.github.virtuouz.slop.poi.planner.data.Size;
import io.github.virtuouz.slop.poi.planner.data.Weighted;
import io.github.virtuouz.slop.poi.planner.plan.Facing;
import io.github.virtuouz.slop.poi.planner.plan.Theme;
import java.util.List;
import java.util.Map;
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
        // A place of parts is turned to its front as a whole.
        boolean turned =
                recipe.assembly().isPresent()
                        && (site.entrance() == Facing.EAST || site.entrance() == Facing.WEST);
        if ((turned ? site.length() : site.width()) < size.width().min()
                || (turned ? site.width() : site.length()) < size.length().min()
                || site.height() < size.height().min()) {
            return Optional.of("the site is too small");
        }
        // A retry should fix the plan, not turn it into another place.
        Random random = context.steadyRandom();
        List<Weighted> choices = recipe.poi().styles();
        String style = Weighted.pick(choices, random);
        String history = Weighted.pick(recipe.poi().histories(), random);
        // Keep the history even when the biome changes the style.
        if (!site.styles().isEmpty()) {
            style = preferred(choices, site.styles(), random, style);
        }
        context.put(Key.THEME, new Theme(style, history));
        return Optional.empty();
    }

    private static String preferred(
            List<Weighted> choices, Map<String, Double> factors, Random random, String fallback) {
        double total = 0;
        boolean changed = false;
        for (Weighted choice : choices) {
            double factor = factors.getOrDefault(choice.id(), 1.0);
            changed |= factor != 1;
            total += factor * choice.weight();
        }
        if (!changed || total == 0) {
            return fallback;
        }
        double roll = random.nextDouble() * total;
        String last = fallback;
        for (Weighted choice : choices) {
            double weight = factors.getOrDefault(choice.id(), 1.0) * choice.weight();
            if (weight > 0) {
                last = choice.id();
                roll -= weight;
                if (roll < 0) {
                    break;
                }
            }
        }
        return last;
    }
}
