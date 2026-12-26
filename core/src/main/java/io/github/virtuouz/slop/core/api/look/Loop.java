package io.github.virtuouz.slop.core.api.look;

import java.util.List;

/**
 * Pictures that follow each other, then begin again.
 *
 * @param millis how long each one shows, in milliseconds of the game
 */
public record Loop(List<Picture> frames, int millis) {
    public Loop {
        if (frames.isEmpty() || millis <= 0) {
            throw new IllegalArgumentException("A loop needs frames and time for each");
        }
        frames = List.copyOf(frames);
    }

    /** Which picture shows at a time in milliseconds. */
    public int at(double now) {
        return (int) Math.floorMod((long) (now / millis), (long) frames.size());
    }
}
