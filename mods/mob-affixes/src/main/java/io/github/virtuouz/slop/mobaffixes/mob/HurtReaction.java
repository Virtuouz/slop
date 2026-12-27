package io.github.virtuouz.slop.mobaffixes.mob;

/**
 * When a mob shows its reaction to a hit, if that outlasts the red flash. A new hit doesn't break
 * into it: under steady blows only its beginning would ever be seen. One for each mob, asked every
 * frame.
 */
public final class HurtReaction {
    private int lastHurtTime;
    private boolean hit;
    private boolean playing;
    private boolean begins;

    /**
     * Whether to show it now.
     *
     * @param hurtTime the game's, which counts down while the mob flashes
     * @param free false while the mob does something that comes first
     * @param finished whether the animation has come to its end
     */
    public boolean plays(int hurtTime, boolean free, boolean finished) {
        hit = hurtTime > 0 && (hit || hurtTime > lastHurtTime);
        lastHurtTime = hurtTime;
        playing &= free && !finished;
        begins = free && !playing && hit;
        if (begins) {
            hit = false;
            playing = true;
        }
        return playing;
    }

    /** Whether what was just asked for is a new one, which starts from the beginning. */
    public boolean begins() {
        return begins;
    }
}
