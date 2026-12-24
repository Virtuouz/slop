package io.github.virtuouz.slop.core.api.combat;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiPredicate;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Who fights with a weapon in each hand. A combat engine says so, anything that looks at a player's
 * hands may ask. Without one, nobody does.
 */
public final class DualWield {
    private static Predicate<Player> paired = player -> false;
    private static Function<Player, Optional<ItemStack>> striking = player -> Optional.empty();

    private static final List<BiPredicate<RegistryAccess, ItemStack>> ONE_HANDED =
            new CopyOnWriteArrayList<>();
    private static volatile BiPredicate<RegistryAccess, ItemStack> twoHanded =
            (registries, stack) -> false;

    private DualWield() {}

    /** For the combat engine. */
    public static void provide(
            Predicate<Player> isPaired, Function<Player, Optional<ItemStack>> strikingStack) {
        paired = isPaired;
        striking = strikingStack;
    }

    /**
     * Adds a rule by which a weapon is one-handed, as with the {@code slop_combat:one_handed}
     * component. It is asked whenever the weapon is looked at, so whatever it goes by may change at
     * any time. It has to answer on the server and in the player's game.
     */
    public static void oneHandedWhen(BiPredicate<RegistryAccess, ItemStack> rule) {
        ONE_HANDED.add(rule);
    }

    /** Whether one of those rules makes this weapon one-handed. For the combat engine. */
    public static boolean madeOneHanded(RegistryAccess registries, ItemStack stack) {
        return ONE_HANDED.stream().anyMatch(rule -> rule.test(registries, stack));
    }

    /** For the combat engine: which weapons it takes both hands for, before those rules. */
    public static void provideTwoHanded(BiPredicate<RegistryAccess, ItemStack> isTwoHanded) {
        twoHanded = isTwoHanded;
    }

    /** Whether this weapon takes both hands before those rules; never without a combat engine. */
    public static boolean twoHanded(RegistryAccess registries, ItemStack stack) {
        return twoHanded.test(registries, stack);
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
