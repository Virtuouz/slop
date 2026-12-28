package io.github.virtuouz.slop.core.api.look;

import java.util.Arrays;
import java.util.List;

/**
 * A picture of which a part moves, such as a fire in its basket. What stands still and what moves
 * are drawn apart. Two loops of different length repeat only after a long while.
 *
 * <p>They are laid into one picture before a model is made of it: as models of their own, the sides
 * of their pixels would lie in one plane and flicker.
 */
public record MovingPicture(Picture still, List<Loop> loops) {
    public MovingPicture {
        loops = List.copyOf(loops);
        for (Loop loop : loops) {
            for (Picture frame : loop.frames()) {
                if (frame.size() != still.size()) {
                    throw new IllegalArgumentException(
                            "Frames are " + frame.size() + " wide, not " + still.size());
                }
            }
        }
    }

    /**
     * All of it at one moment.
     *
     * @param from for each pixel 0 if it stands still, else the number of its loop, from 1
     */
    public record Moment(Picture picture, int[] from) {}

    /** One number for the frames of all loops at a time, to keep what was made of them. */
    public int number(double now) {
        int number = 0;
        for (Loop loop : loops) {
            number = number * loop.frames().size() + loop.at(now);
        }
        return number;
    }

    /** The frame of each loop that a {@link #number} stands for. */
    public int[] frames(int number) {
        int[] frames = new int[loops.size()];
        int left = number;
        for (int i = frames.length - 1; i >= 0; i--) {
            int count = loops.get(i).frames().size();
            frames[i] = left % count;
            left /= count;
        }
        return frames;
    }

    /** For each pixel the thickest counts, and of the same the last loop. */
    public Moment moment(int number) {
        int[] frames = frames(number);
        int[] colors = still.colors().clone();
        int[] depths = still.depths().clone();
        boolean[] glow = still.glow().clone();
        int[] from = new int[colors.length];
        for (int i = 0; i < frames.length; i++) {
            Picture frame = loops.get(i).frames().get(frames[i]);
            for (int at = 0; at < colors.length; at++) {
                if (frame.depths()[at] > 0 && frame.depths()[at] >= depths[at]) {
                    colors[at] = frame.colors()[at];
                    depths[at] = frame.depths()[at];
                    glow[at] = frame.glow()[at];
                    from[at] = i + 1;
                }
            }
        }
        return new Moment(new Picture(still.size(), colors, depths, glow), from);
    }

    /** The pixels that no loop ever covers. The model of these is made once. */
    public boolean[] alwaysStill() {
        boolean[] still = new boolean[this.still.colors().length];
        Arrays.fill(still, true);
        for (Loop loop : loops) {
            for (Picture frame : loop.frames()) {
                for (int at = 0; at < still.length; at++) {
                    still[at] &=
                            frame.depths()[at] == 0 || frame.depths()[at] < this.still.depths()[at];
                }
            }
        }
        return still;
    }
}
