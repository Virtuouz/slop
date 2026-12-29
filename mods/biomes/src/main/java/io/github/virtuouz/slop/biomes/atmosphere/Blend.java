package io.github.virtuouz.slop.biomes.atmosphere;

import io.github.virtuouz.slop.biomes.data.Atmosphere;

/** One continuous transition even when the player crosses the same edge back and forth. */
public final class Blend {
    private float lastFog;
    private float fog;
    private float lastDark;
    private float dark;
    private float pulse;
    private double seconds;

    public void clear() {
        lastFog = fog = lastDark = dark = pulse = 0;
        seconds = 0;
    }

    public void tick(Atmosphere target, double y, boolean hideFlashes, double elapsed) {
        // Neither a fast tick rate nor catching up after a pause can hurry the pulse.
        double step = Math.clamp(elapsed, 0, 0.1);
        seconds = (seconds + step) % 8;
        float mix = (float) (1 - Math.exp(-step * 2));
        lastFog = fog;
        lastDark = dark;
        fog = approach(fog, target.fogAt(y), mix);
        dark = approach(dark, target.darken(), mix);
        pulse = hideFlashes ? 0 : approach(pulse, target.pulse(), mix);
    }

    private static float approach(float from, float to, float mix) {
        return Math.abs(to - from) < 0.0001F ? to : from + (to - from) * mix;
    }

    public float fog(float partial) {
        return lastFog + (fog - lastFog) * partial;
    }

    /** In thin fog, leave a clear foreground and keep the far edge inside view distance. */
    public static float fogStart(float strength, float start, float end) {
        return strength < 0
                ? start - strength * (end - start) * 0.4F
                : start * (1 - strength * 0.9F);
    }

    public static float fogEnd(float strength, float end, float distance) {
        return strength < 0
                ? end - strength * Math.max(0, distance * 0.9F - end)
                : end * (1 - strength * 0.55F);
    }

    public float sky(float partial) {
        return 1 - (lastDark + (dark - lastDark) * partial);
    }

    /** Only dims daylight, by at most twelve percent. One wave every eight seconds. */
    public float daylight() {
        return pulse == 0 ? 1 : 1 - pulse * 0.06F * (float) (1 - Math.cos(seconds * Math.PI / 4));
    }
}
