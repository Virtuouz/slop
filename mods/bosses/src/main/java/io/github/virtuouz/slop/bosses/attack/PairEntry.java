package io.github.virtuouz.slop.bosses.attack;

/**
 * Two attacks that belong together, drawn as one.
 *
 * @param gap ticks from the moment the first has let go of what the second needs
 */
public record PairEntry(
        String name, String first, String then, int gap, int weight, int fromPhase, int toPhase) {
    boolean inPhase(int phase, int last) {
        return phase >= Math.min(fromPhase, last) && phase <= toPhase;
    }
}
