package io.github.virtuouz.slop.combat.impl.clip;

/**
 * What a player shows while the attack key is down and nothing has begun yet. A weapon with moves
 * never winds up for one of today's swings: that has another pose, so the weapon would jump there
 * and back before its move begins.
 */
public enum Readying {
    /** The weapon rests as it did. */
    NOTHING,
    /** Today's swing winds up. */
    SWING,
    /** The first frame of the heavy move. */
    MOVE;

    /** A tap seldom lasts longer, in ticks. */
    static final int TAP = 2;

    /**
     * @param coming whether the key is down for an attack to come
     * @param moves whether the weapon fights with moves
     * @param heavy whether holding the key on leads to a heavy one
     * @param held for how many ticks the key has been down
     */
    public static Readying of(boolean coming, boolean moves, boolean heavy, int held) {
        if (!coming) {
            return NOTHING;
        }
        if (!moves) {
            return SWING;
        }
        return heavy && held > TAP ? MOVE : NOTHING;
    }
}
