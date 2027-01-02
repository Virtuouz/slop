package io.github.virtuouz.slop.poi.planner;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;

/** The families in {@code src/test/resources/families}, read as {@code poiCheck} reads them. */
public final class FamilyPacks {
    private FamilyPacks() {}

    static Path folder(String family) {
        return Path.of(System.getProperty("slop.poi.families"), family);
    }

    public static Recipe recipe(String family) throws IOException {
        Path merged = Files.createTempDirectory("family");
        try {
            return PoiCheck.catalog(folder(family).resolve("pack"), merged, new ArrayList<>())
                    .recipe("slop_trial:" + family)
                    .orElseThrow();
        } finally {
            PoiCheck.delete(merged);
        }
    }

    public static Site site(Recipe recipe, long seed) {
        return Review.site(recipe, seed, Integer.MAX_VALUE);
    }
}
