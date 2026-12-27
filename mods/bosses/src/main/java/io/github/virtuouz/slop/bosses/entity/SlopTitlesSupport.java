package io.github.virtuouz.slop.bosses.entity;

import io.github.virtuouz.slop.titles.api.BarInfo;
import io.github.virtuouz.slop.titles.api.Titles;
import java.util.List;
import java.util.Optional;
import net.minecraft.server.level.ServerBossEvent;

/**
 * What Slop Bosses tells Slop Titles about a boss bar: where phases begin, which the settings may
 * change, and the weak state. The look follows from the bar's name, so a boss that is renamed in
 * the middle of a fight changes it too. Only load this class if that mod is there.
 */
final class SlopTitlesSupport {
    private SlopTitlesSupport() {}

    static void describe(Boss boss, ServerBossEvent bar) {
        List<Float> phases =
                boss.phaseHealth().stream()
                        .map(Double::floatValue)
                        .filter(share -> share > 0 && share < 1)
                        .limit(20)
                        .toList();
        Titles.describe(bar, new BarInfo(Optional.empty(), phases, Optional.of(boss.isWeak())));
    }
}
