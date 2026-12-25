package io.github.virtuouz.slop.bosses.bula;

import io.github.virtuouz.slop.bosses.entity.Boss;
import java.util.List;
import java.util.function.BiFunction;
import org.jetbrains.annotations.Nullable;

/** All of his attacks. Phases and pairs will come from the shared engine of #319. */
final class Pages {
    record Page(String name, BiFunction<BulaFight, Boss, Attack> attack) {}

    static final List<Page> ALL =
            List.of(new Page("gaze", GazeAttack::new), new Page("vortex", VortexAttack::new));

    private Pages() {}

    @Nullable
    static Page of(String name) {
        return ALL.stream().filter(page -> page.name.equals(name)).findFirst().orElse(null);
    }
}
