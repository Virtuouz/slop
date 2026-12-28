package io.github.virtuouz.slop.bosses.shatter;

import java.util.List;

/**
 * Several parts that break off in the same tick, or none of them. They are warned of as usual, but
 * then wait for {@link #strike}, so that whoever strikes and what breaks never fall apart, however
 * long the disk takes.
 */
public final class JointBreak {
    private final List<Part> parts;
    private boolean struck;
    private boolean off;

    JointBreak(List<Part> parts) {
        this.parts = List.copyOf(parts);
        parts.forEach(part -> part.join(this));
    }

    /** Whether all that stands there is written down, so that it can go now. */
    public boolean isReady() {
        return !off && parts.stream().allMatch(Part::isReady);
    }

    /**
     * All of it breaks before this tick is over. False if it isn't ready, and then nothing does.
     */
    public boolean strike() {
        struck = isReady();
        return struck;
    }

    /** Whether it has been called off, by somebody or because something can't be written down. */
    public boolean isOff() {
        return off;
    }

    /** Nothing breaks. What has broken already grows back. */
    public void callOff() {
        if (!off) {
            off = true;
            parts.forEach(Part::restore);
        }
    }

    /** Whether one of the waves hasn't come this far, so that the others wait and run beside it. */
    boolean isBehind(int ticks) {
        return !off && parts.stream().anyMatch(part -> part.isBehind(ticks));
    }

    boolean hasStruck() {
        return struck;
    }
}
