package io.github.virtuouz.slop.combat.impl.move.hit;

import io.github.virtuouz.slop.combat.api.DualWielding;
import io.github.virtuouz.slop.combat.impl.move.Run;
import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;

/** Says what a player's action is beyond its move, which a file doesn't know. */
@FunctionalInterface
public interface Doing {
    /**
     * @param heavy a heavy attack, not a light one
     * @param click which click of the combo, from 0
     * @param pair the weapons, if one in each hand fights
     * @param factor on the damage, for full combos
     */
    record Action(boolean heavy, int click, Optional<DualWielding.Pair> pair, double factor) {}

    Action of(ServerPlayer player, Run run);

    /** Until the engine knows: the first click of a light combo with what the hands hold. */
    static Action plain(ServerPlayer player, Run run) {
        return new Action(false, 0, DualWielding.of(player), 1);
    }
}
