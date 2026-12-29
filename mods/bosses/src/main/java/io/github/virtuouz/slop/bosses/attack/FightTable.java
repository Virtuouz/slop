package io.github.virtuouz.slop.bosses.attack;

import java.util.List;
import org.jetbrains.annotations.Nullable;

/**
 * What a boss has in one phase and at one difficulty.
 *
 * @param firstPause ticks before the first attack when a fight begins
 * @param steady pauses and cooldowns run on whatever happens to the boss, and the first pause
 *     begins with its arrival and doesn't hold back what goes before all others
 * @param fromReady the first pause begins once the boss has arrived, and again after each weak
 *     state, and doesn't hold back what goes before all others
 * @param pause ticks from the end of one attack to the next
 * @param atOnce how many may go on, with those of which only something is left
 * @param bestShare how likely the best attack may be at most, from 0 to 1, where the situation has
 *     a say
 * @param landmarks what comes at a share of its health
 * @param phaseStarts the shares of health at which its phases from the second on begin, or empty if
 *     its config says that
 * @param rules how often attacks of one sort come
 * @param nobodyAlone ticks after which the next attack is for a player whom none has threatened for
 *     so long, or 0 for never
 * @param kneelsAfterMove a full stagger bar brings it down only once its attack has let go
 * @param boss the boss's own numbers, or null if it has none. See {@link BossNumbers}
 */
public record FightTable(
        int firstPause,
        boolean steady,
        boolean fromReady,
        int pause,
        int atOnce,
        List<AttackEntry> attacks,
        List<PairEntry> pairs,
        double bestShare,
        List<Landmark> landmarks,
        List<Double> phaseStarts,
        List<SortRule> rules,
        int nobodyAlone,
        boolean kneelsAfterMove,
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

    /** Whether some attack asks what players did lately. */
    boolean watches() {
        for (AttackEntry entry : attacks) {
            for (Consideration one : entry.considers()) {
                if (one.measure().isWatching()) {
                    return true;
                }
            }
        }
        return false;
    }
}
