package io.github.virtuouz.slop.core.api.combat;

import io.github.virtuouz.slop.core.impl.Guard;
import java.util.function.Function;
import net.minecraft.server.level.ServerPlayer;

/**
 * What the weight of a player's armor changes about how they fight. A mod about armor says it, the
 * combat engine asks and does it. Without either of them, weight changes nothing.
 *
 * @param rollCost factor on the stamina a roll costs
 * @param staminaDelay factor on how long after a use no stamina comes back. The armor worn at the
 *     use counts until the next one, so changing armor never gives or takes stamina
 * @param blockLeak factor on the damage a weapon's block lets through
 * @param blockCost factor on the stamina a block costs, a weapon's or a shield's
 * @param armor factor on the player's armor points
 * @param knockbackResistance added to the player's knockback resistance, where 1 is all of it
 */
public record ArmorWeight(
        double rollCost,
        double staminaDelay,
        double blockLeak,
        double blockCost,
        double armor,
        double knockbackResistance) {
    /** Changes nothing. */
    public static final ArmorWeight NONE = new ArmorWeight(1, 1, 1, 1, 1, 0);

    private static volatile Function<ServerPlayer, ArmorWeight> provider = player -> NONE;

    /** For the mod about armor. It is asked often, so it has to be quick. */
    public static void provide(Function<ServerPlayer, ArmorWeight> weightOf) {
        provider = weightOf;
    }

    /** What the armor changes that the player wears now. */
    public static ArmorWeight of(ServerPlayer player) {
        Function<ServerPlayer, ArmorWeight> asked = provider;
        return Guard.get(asked, () -> asked.apply(player), NONE);
    }
}
