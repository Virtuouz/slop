package io.github.virtuouz.slop.titles.impl;

import java.util.Objects;
import org.jetbrains.annotations.Nullable;

/** Notices when something has lasted: a player on a biome's edge isn't told at every step. */
public final class Stay<T> {
    @Nullable private T settled;
    @Nullable private T candidate;
    private long since;

    /**
     * @param here what is there now, or null for nothing
     * @param needed how many ticks it has to last
     * @return whether it has just lasted that long
     */
    public boolean update(@Nullable T here, long now, long needed) {
        if (!Objects.equals(here, candidate)) {
            candidate = here;
            since = now;
        }
        if (Objects.equals(here, settled) || now - since < needed) {
            return false;
        }
        settled = here;
        return here != null;
    }

    /** Takes this as known already, so that nothing is said about it. */
    public void settle(@Nullable T here) {
        settled = here;
        candidate = here;
    }
}
