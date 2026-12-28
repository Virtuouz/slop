package io.github.virtuouz.slop.bosses.attack;

import java.util.List;

/**
 * How often attacks of one sort come. It only chooses among those that are possible: if none of the
 * sort is, any other may come.
 *
 * @param least how many there are at least among so many in a row
 * @param of how many in a row are looked at, with the next one
 * @param fewest how many players there must be, and {@code most} how many there may be
 * @param fromPhase the phases it holds in, up to {@code toPhase}
 */
record SortRule(
        String name,
        String sort,
        int least,
        int of,
        int fewest,
        int most,
        int fromPhase,
        int toPhase) {
    boolean inPhase(int phase, int last) {
        return phase >= Math.min(fromPhase, last) && phase <= toPhase;
    }

    boolean forPlayers(int players) {
        return players >= fewest && players <= most;
    }

    /**
     * Whether the next one has to be of the sort.
     *
     * @param recent the names of the last ones, the newest last. What was before the first one
     *     counts as of the sort, so a fight doesn't have to begin with it
     */
    boolean presses(FightTable table, List<String> recent) {
        List<String> last = recent.subList(Math.max(0, recent.size() - of + 1), recent.size());
        long others =
                last.stream()
                        .map(table::attack)
                        .filter(attack -> attack == null || !attack.sorts().contains(sort))
                        .count();
        return others >= of - least;
    }
}
