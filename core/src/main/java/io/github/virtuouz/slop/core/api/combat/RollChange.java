package io.github.virtuouz.slop.core.api.combat;

import io.github.virtuouz.slop.core.impl.Guard;
import java.util.function.Function;
import net.minecraft.server.level.ServerPlayer;

/**
 * What a player's gear changes about their rolls, besides its {@linkplain ArmorWeight weight}. The
 * combat engine asks and does it.
 *
 * @param cost factor on the stamina a roll costs
 * @param second whether a second roll may follow the first one at once. The engine lets it protect
 *     for half as long and makes the player rest for both, so rolling too early stays a mistake.
 *     There is never a third
 */
public record RollChange(double cost, boolean second) {
    /** Changes nothing. */
    public static final RollChange NONE = new RollChange(1, false);

    private static volatile Function<ServerPlayer, RollChange> provider = player -> NONE;

    /** Who says it. It is asked every tick, so it has to be quick. */
    public static void provide(Function<ServerPlayer, RollChange> changeOf) {
        provider = changeOf;
    }

    /** What changes for the player now. */
    public static RollChange of(ServerPlayer player) {
        Function<ServerPlayer, RollChange> asked = provider;
        return Guard.get(asked, () -> asked.apply(player), NONE);
    }
}
