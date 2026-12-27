package io.github.virtuouz.slop.poi.planner;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.virtuouz.slop.poi.planner.data.Poi;
import io.github.virtuouz.slop.poi.planner.data.Weighted;
import io.github.virtuouz.slop.poi.planner.plan.Theme;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import org.junit.jupiter.api.Test;

class StylePreferencesTest {
    private static final ThemeStep STEP = new ThemeStep();

    @Test
    void stylesMultiplyTheFilesWeightsAndLeaveHistoryAlone() {
        Recipe recipe = tower();
        Site plain = Examples.SITE;
        Site favored = plain.withStyles(Map.of("a:dark", 6.0, "other:missing", 100.0));
        Site neither = plain.withStyles(Map.of("a:dark", 0.0, "a:pale", 0.0));
        Site missing = plain.withStyles(Map.of("b:pale", 12.0));
        int dark = 0;
        int n = 10_000;
        for (int seed = 0; seed < n; seed++) {
            Random old = new StepContext(recipe, plain, seed, 0, STEP, Map.of()).steadyRandom();
            Theme expected =
                    new Theme(
                            Weighted.pick(recipe.poi().styles(), old),
                            Weighted.pick(recipe.poi().histories(), old));
            assertEquals(expected, theme(recipe, plain, seed, 0));
            assertEquals(expected, theme(recipe, neither, seed, 0));
            assertEquals(expected, theme(recipe, missing, seed, 0));
            Theme actual = theme(recipe, favored, seed, 0);
            assertEquals(expected.history(), actual.history());
            assertEquals(actual, theme(recipe, favored, seed, 4));
            if (actual.style().equals("a:dark")) {
                dark++;
            }
        }
        System.out.printf("Dark styles: %d of %d%n", dark, n);
        assertEquals(n * 0.75, dark, 5 * Math.sqrt(n * 0.75 * 0.25));
    }

    private static Theme theme(Recipe recipe, Site site, int seed, int attempt) {
        StepContext context = new StepContext(recipe, site, seed, attempt, STEP, Map.of());
        assertEquals(Optional.empty(), STEP.run(context));
        return (Theme) context.values().get(Key.THEME);
    }

    private static Recipe tower() {
        Recipe base = Examples.recipe();
        Poi poi = base.poi();
        return new Recipe(
                base.id(),
                new Poi(
                        poi.purpose(),
                        List.of(new Weighted("a:pale", 2), new Weighted("a:dark", 1)),
                        poi.histories(),
                        poi.site(),
                        poi.size(),
                        poi.rarity(),
                        poi.floors()),
                base.purpose(),
                base.shape(),
                base.rooms(),
                base.roomTags(),
                Map.of(
                        "a:pale", base.styles().get(Examples.id("stone")),
                        "a:dark", base.styles().get(Examples.id("stone"))),
                base.histories());
    }
}
