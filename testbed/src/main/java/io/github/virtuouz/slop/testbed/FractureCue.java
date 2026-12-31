package io.github.virtuouz.slop.testbed;

/** Absolute 30 Hz exposure in the scythe reference. No history crosses a cut. */
record FractureCue(int frame, float spread, float flare) {
    static FractureCue at(int frame) {
        float spread = Math.max(0, 1 - Math.abs(frame - 2845f) / 3);
        float flare = Math.max(0, 1 - Math.abs(frame - 2841f) / 7);
        return new FractureCue(frame, spread, frame < 2841 ? 0 : flare);
    }

    boolean enabled() {
        return frame >= 2749 && frame < 2863;
    }

    boolean solid() {
        return frame == 2758;
    }
}
