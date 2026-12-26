package io.github.virtuouz.slop.titles.impl;

import io.github.virtuouz.slop.titles.api.Importance;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.jetbrains.annotations.Nullable;

/**
 * Decides which card shows. There is only ever one: a more important one takes its place, a less
 * important one waits a while. Knows nothing of drawing; time is counted in ticks.
 *
 * @param <T> what is shown
 */
public final class CardQueue<T> {
    /** How long a card may wait before what it says is old. */
    static final long WAITS = 200;

    // One that has to make room goes faster than usual.
    private static final int HURRY = 6;

    /**
     * @param key the same for cards that say the same
     * @param group of those only the newest waits, as with biomes
     * @param ticks how long it shows in all, its leaving included
     * @param leave how much of that it takes to leave
     * @param again for how long the same key stays silent afterwards
     */
    public record Entry<T>(
            T shown, String key, String group, int importance, int ticks, int leave, long again) {}

    /**
     * @param end when it is gone
     */
    public record Showing<T>(Entry<T> entry, long start, long end, int leave) {
        /** How far it is on its way out, from 0 to 1. */
        public double leaving(double now) {
            return Math.clamp(1 - (end - now) / leave, 0, 1);
        }
    }

    private record Waiting<T>(Entry<T> entry, long since) {}

    private record Silence(long until, long again) {}

    private final List<Waiting<T>> waiting = new ArrayList<>();
    private final Map<String, Silence> silent = new HashMap<>();
    @Nullable private Showing<T> showing;

    /**
     * @return whether it shows or waits
     */
    public boolean offer(Entry<T> entry, long now, boolean fight) {
        if (fight && entry.importance < Importance.IN_FIGHTS
                || isSilent(entry.key, now)
                || showing != null && showing.entry.key.equals(entry.key)
                || waiting.stream().anyMatch(other -> other.entry.key.equals(entry.key))) {
            return false;
        }
        waiting.removeIf(other -> other.entry.group.equals(entry.group));
        waiting.add(new Waiting<>(entry, now));
        waiting.sort(Comparator.comparingInt(other -> -other.entry.importance));
        if (showing != null && entry.importance > showing.entry.importance) {
            hurry(now);
        }
        tick(now, fight);
        return true;
    }

    /** Takes back what waits, since it is no longer true. What shows may finish. */
    public void withdraw(String group) {
        waiting.removeIf(other -> other.entry.group.equals(group));
    }

    public void tick(long now, boolean fight) {
        waiting.removeIf(other ->
                now - other.since > WAITS
                        || fight && other.entry.importance < Importance.IN_FIGHTS);
        if (showing != null && fight && showing.entry.importance < Importance.IN_FIGHTS) {
            hurry(now);
        }
        if (showing != null && now >= showing.end) {
            showing = null;
        }
        if (showing == null && !waiting.isEmpty()) {
            Entry<T> next = waiting.removeFirst().entry;
            showing = new Showing<>(next, now, now + next.ticks, next.leave);
            silent.values().removeIf(silence -> silence.until <= now);
            silent.put(next.key, new Silence(now + next.ticks + next.again, next.again));
        }
    }

    private boolean isSilent(String key, long now) {
        Silence silence = silent.get(key);
        return silence != null && silence.until > now;
    }

    /**
     * What this card told of is still there, so its silence only counts from now on. Else a boss
     * whose bar goes and comes back after a long life would be announced once more.
     */
    public void stillThere(String key, long now) {
        silent.computeIfPresent(
                key,
                (same, silence) ->
                        new Silence(Math.max(silence.until, now + silence.again), silence.again));
    }

    /** Lets the card with this key go, since something else needs its place now. */
    public void hurry(String key, long now) {
        if (showing != null && showing.entry.key.equals(key)) {
            hurry(now);
        }
    }

    private void hurry(long now) {
        if (showing.end - now > HURRY) {
            showing = new Showing<>(showing.entry, showing.start, now + HURRY, HURRY);
        }
    }

    @Nullable
    public Showing<T> showing() {
        return showing;
    }

    /** Whether a card with this key shows or is about to. */
    public boolean has(String key) {
        return showing != null && showing.entry.key.equals(key)
                || waiting.stream().anyMatch(other -> other.entry.key.equals(key));
    }

    /** Ends everything, as on leaving a world. What was shown lately stays silent. */
    public void clear() {
        waiting.clear();
        showing = null;
    }
}
