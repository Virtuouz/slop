package io.github.virtuouz.slop.bosses.reset;

import net.minecraft.server.level.ServerLevel;

/** A part of an area, to say where something belongs. See {@link ArenaPlaces}. */
@FunctionalInterface
public interface ArenaPlace {
    Test in(ServerLevel level);

    @FunctionalInterface
    interface Test {
        boolean contains(int x, int y, int z);
    }
}
