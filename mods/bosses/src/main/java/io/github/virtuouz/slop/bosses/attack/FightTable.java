package io.github.virtuouz.slop.bosses.attack;

import java.util.List;
import org.jetbrains.annotations.Nullable;

/**
 * What a boss has in one phase and at one difficulty.
 *
 * @param firstPause ticks before the first attack when a fight begins
 * @param pause ticks from the end of one attack to the next
 * @param atOnce how many may go on, with those of which only something is left
 * @param boss the boss's own numbers, or null if it has none. See {@link BossNumbers}
 */
public record FightTable(
        int firstPause,
        int pause,
        int atOnce,
        List<AttackEntry> attacks,
        List<PairEntry> pairs,
        @Nullable Object boss) {
    @Nullable
    public AttackEntry attack(String name) {
        for (AttackEntry entry : attacks) {
            if (entry.name().equals(name)) {
                return entry;
            }
        }
        return null;
    }
}
