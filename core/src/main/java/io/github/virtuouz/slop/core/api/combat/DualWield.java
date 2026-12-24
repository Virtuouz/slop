package io.github.virtuouz.slop.core.api.combat;

import java.util.Optional;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Who fights with a weapon in each hand. A combat engine says so, anything that looks at a player's
 * hands may ask. Without one, nobody does.
 */
public final class DualWield {
    private static Predicate<Player> paired = player -> false;
    private static Function<Player, Optional<ItemStack>> striking = player -> Optional.empty();

    private DualWield() {}

    /** For the combat engine. */
    public static void provide(
            Predicate<Player> isPaired, Function<Player, Optional<ItemStack>> strikingStack) {
        paired = isPaired;
        striking = strikingStack;
    }

    /** Whether the off hand's weapon fights too. */
    public static boolean paired(Player player) {
        return paired.test(player);
    }

    /**
     * While one weapon of a pair lands its hit, that weapon: what a hit sets off is its own. During
     * the hit it also reads as the main hand's item, and the other one as the off hand's.
     */
    public static Optional<ItemStack> striking(Player player) {
        return striking.apply(player);
    }
}
