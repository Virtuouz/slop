package io.github.virtuouz.slop.core.api.combat;

import java.util.function.Predicate;
import net.minecraft.world.entity.player.Player;

/**
 * Who is in a roll just now. The combat engine knows, and mods that also work without it may ask,
 * on the server and in the player's own game. Without an engine nobody rolls.
 */
public final class Rolling {
    private static volatile Predicate<Player> server = player -> false;
    private static volatile Predicate<Player> own = player -> false;

    private Rolling() {}

    /** For the combat engine: how the server knows. */
    public static void provide(Predicate<Player> rolling) {
        server = rolling;
    }

    /** For the combat engine: how a player's game knows about its own player. */
    public static void provideOwn(Predicate<Player> rolling) {
        own = rolling;
    }

    /** In a player's game this is only ever true for the player who plays there. */
    public static boolean is(Player player) {
        return (player.level().isClientSide ? own : server).test(player);
    }
}
