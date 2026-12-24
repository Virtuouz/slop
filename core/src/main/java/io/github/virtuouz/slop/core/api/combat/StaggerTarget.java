package io.github.virtuouz.slop.core.api.combat;

import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.world.entity.Mob;
import org.jetbrains.annotations.Nullable;

/**
 * A kind of mob with a stagger bar.
 *
 * <p>A full bar stays full, and takes nothing more, until a weak state of the mob starts ({@link
 * WeakStates#STARTED}), which empties it. A full bar whose weak state never starts is emptied after
 * a while. Nothing fills it either while the mob is {@linkplain WeakStates#isExposed exposed}.
 */
public interface StaggerTarget {
    /**
     * Points needed to fill the bar, or 0 while it can't be filled. This is for one player: the
     * combat engine makes the bar larger for a group.
     */
    double capacity(Mob mob);

    /** The bar is full. Called once for each filling, on the server. */
    void onFull(Mob mob);

    /**
     * The mob's boss bar, or null if it has none. The stagger bar is drawn under it, for the
     * players who see it.
     */
    @Nullable
    default ServerBossEvent bossBar(Mob mob) {
        return null;
    }
}
