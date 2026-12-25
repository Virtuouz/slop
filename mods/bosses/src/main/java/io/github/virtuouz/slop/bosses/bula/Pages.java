package io.github.virtuouz.slop.bosses.bula;

import io.github.virtuouz.slop.bosses.entity.Boss;
import java.util.List;
import java.util.function.BiFunction;
import org.jetbrains.annotations.Nullable;

/** All of his attacks. Phases and pairs will come from the shared engine of #319. */
final class Pages {
    /**
     * @param drawn players can see it coming. Without that he never chooses it himself
     */
    record Page(String name, boolean drawn, BiFunction<BulaFight, Boss, Attack> attack) {}

    static final List<Page> ALL =
            List.of(
                    new Page("gaze", true, GazeAttack::new),
                    new Page("vortex", true, VortexAttack::new),
                    new Page("severance", false, SeveranceAttack::new),
                    new Page("judgment", false, JudgmentAttack::new),
                    new Page("cavalcade", false, CavalcadeAttack::new));

    private Pages() {}

    @Nullable
    static Page of(String name) {
        return ALL.stream().filter(page -> page.name.equals(name)).findFirst().orElse(null);
    }
}
