package io.github.virtuouz.slop.bosses.giant;

import java.util.List;
import java.util.Locale;

/**
 * What the giant can do. Each move goes through a few stances at times that are data: see {@link
 * GiantNumbers}.
 */
public enum GiantMove {
    /** Nothing but breathing. */
    IDLE(List.of()),
    /** She comes up beside the island. */
    RISE(List.of("rise", "wake", "settle")),
    /** She raises an arm and holds it there. */
    RAISE(List.of("raise", "hold", "back")),
    /** Her fist comes down across one side. */
    SLAM(List.of("raise", "hold", "fall", "lie", "lift")),
    /** Both fists come down at once, and both sides of the island break away under them. */
    SHATTER(List.of("raise", "hold", "fall", "lie", "lift")),
    /** Her fingers rake over the rim of one side. */
    SWEEP(List.of("reach", "hold", "sweep", "back")),
    /** She sinks down on the rim. */
    WEAK(List.of("sink", "lie", "back")),
    /** Her last death. */
    DEATH(List.of("break", "bless", "fade"));

    private final List<String> parts;

    GiantMove(List<String> parts) {
        this.parts = parts;
    }

    /** Its name in data and commands. */
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** The names of its parts, one after the other. */
    public List<String> parts() {
        return parts;
    }

    public int part(String name) {
        return parts.indexOf(name);
    }

    /** Whether a fist or two come down in it. */
    public boolean slams() {
        return this == SLAM || this == SHATTER;
    }
}
