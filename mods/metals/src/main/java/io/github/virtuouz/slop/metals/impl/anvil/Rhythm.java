package io.github.virtuouz.slop.metals.impl.anvil;

/**
 * When a hammer blow counts. A beat comes every so many ticks after the last blow has landed, and
 * goes on coming for as long as nobody strikes. A blow beside it bounces off and the beat begins
 * anew, so it costs time and nothing else.
 */
public final class Rhythm {
    /** From one blow's landing to the next beat, in ticks. */
    public static final int BEAT = 12;

    /** So many ticks beside a beat still count. */
    static final int WINDOW = 3;

    /** From the click until the hammer lands. */
    public static final int STRIKE = 3;

    /** So long after a landing the hammer can't fall again. Else a double click would miss. */
    static final int REST = 4;

    /** After so many misses in a row the next blow counts, so that everybody gets there. */
    static final int PATIENCE = 3;

    private Rhythm() {}

    /** Whether a blow so many ticks after the last landing is on a beat. */
    public static boolean onBeat(double since) {
        long beat = Math.max(1, Math.round(since / BEAT));
        return Math.abs(since - beat * BEAT) <= WINDOW;
    }

    /** How near the next or last beat is, from 0 in between to 1 right on it. For looks. */
    public static double near(double since) {
        if (since < BEAT / 2.0) {
            return 0;
        }
        return 0.5 + 0.5 * Math.cos(since / BEAT * 2 * Math.PI);
    }

    /**
     * How late a click arrives, seen from the server's own beat. The player's game begins the beat
     * when it hears of it; from the second blow on it has shown its own blow at once.
     *
     * @param ping there and back, in milliseconds
     */
    static double late(int ping, boolean first) {
        // Nobody gets more than a beat by claiming a slow connection.
        double ticks = Math.min(ping / 50.0, BEAT);
        return first ? ticks : Math.max(0, ticks - STRIKE);
    }
}
