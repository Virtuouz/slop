package io.github.virtuouz.slop.metals.impl.anvil;

import java.util.Optional;
import net.minecraft.core.BlockPos;

/** What every anvil's menu knows of the anvil it is for. On both sides, through a mixin. */
public interface ShapingMenu {
    /** As {@link Place#packed}. */
    int slop_metals$anvil();

    /** Where the anvil stands. Only on the server. */
    Optional<BlockPos> slop_metals$at();

    /**
     * @param level the best metal it shapes
     * @param cold whether it lacks a fire that the settings ask for
     * @param busy whether somebody works metal on it
     */
    record Place(int level, boolean cold, boolean busy) {
        private static final int COLD = 1 << 8;
        private static final int BUSY = 1 << 9;

        // The game sends a menu's numbers as 16 bits.
        int packed() {
            return level | (cold ? COLD : 0) | (busy ? BUSY : 0);
        }

        static Place of(int packed) {
            return new Place(packed & 255, (packed & COLD) != 0, (packed & BUSY) != 0);
        }
    }
}
