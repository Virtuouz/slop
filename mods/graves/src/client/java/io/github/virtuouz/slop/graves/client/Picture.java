package io.github.virtuouz.slop.graves.client;

/**
 * What a grave shows, row by row on the sheets that {@code art/scripts/flame_sheet.mjs} writes. A
 * test compares the numbers with its {@code grave.json}.
 */
enum Picture {
    CALM(0, 16, 8, Soot.CALM),
    UNEASY(1, 16, 10, Soot.CALM),
    RESTLESS(2, 16, 12, Soot.ENDING),
    ENDING(3, 16, 15, Soot.ENDING),
    /** Once, as {@link #SAVED}. */
    POP(4, 16, 12, Soot.ENDING),
    SAVED(5, 44, 12, Soot.SAVED);

    /** The ground under it. */
    enum Soot {
        CALM(0, 8),
        ENDING(1, 12),
        /** Half as fast as it was drawn for, so that it shrinks for as long as the lamp stands. */
        SAVED(2, 6);

        static final int FRAMES = 16;

        final int row;
        final int fps;

        Soot(int row, int fps) {
            this.row = row;
            this.fps = fps;
        }
    }

    static final int COLUMNS = 16;
    static final int ROWS = 8;
    private static final double SECOND = 20;

    final int row;
    final int frames;
    final int fps;
    final Soot soot;

    Picture(int row, int frames, int fps, Soot soot) {
        this.row = row;
        this.frames = frames;
        this.fps = fps;
        this.soot = soot;
    }

    /**
     * @param left the part of its time a standing grave still has, from 1 to 0
     */
    static Picture standing(double left) {
        if (left > 1 / 2.0) {
            return CALM;
        }
        if (left > 1 / 4.0) {
            return UNEASY;
        }
        return left > 1 / 12.0 ? RESTLESS : ENDING;
    }

    boolean loops() {
        return this != POP && this != SAVED;
    }

    /** The picture after so many ticks, or -1 once it is over. */
    int frame(double ticks) {
        return at(ticks, fps, frames);
    }

    int sootFrame(double ticks) {
        // The last ash lies on clean ground.
        if (this == POP && ticks > 0.9 * SECOND) {
            return -1;
        }
        return at(ticks, soot.fps, Soot.FRAMES);
    }

    private int at(double ticks, int fps, int frames) {
        int frame = (int) Math.floor(ticks / SECOND * fps);
        if (loops()) {
            return Math.floorMod(frame, frames);
        }
        return frame < frames ? frame : -1;
    }
}
