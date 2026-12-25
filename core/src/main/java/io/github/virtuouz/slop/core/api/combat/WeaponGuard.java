package io.github.virtuouz.slop.core.api.combat;

import io.github.virtuouz.slop.core.impl.Guard;
import java.util.function.BiFunction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * What a weapon itself changes about blocking with it, such as one of bone. A mod about weapons
 * says it, the combat engine asks and does it. Without either of them it changes nothing.
 *
 * @param blockLeak factor on the damage the block lets through
 * @param blockCost factor on the stamina the block costs
 */
public record WeaponGuard(double blockLeak, double blockCost) {
    /** Changes nothing. */
    public static final WeaponGuard NONE = new WeaponGuard(1, 1);

    private static volatile BiFunction<ServerPlayer, ItemStack, WeaponGuard> provider =
            (player, stack) -> NONE;

    /** For the mod about weapons. It is asked for each hit on a raised weapon. */
    public static void provide(BiFunction<ServerPlayer, ItemStack, WeaponGuard> guardOf) {
        provider = guardOf;
    }

    /** What this weapon changes in the player's hand. */
    public static WeaponGuard of(ServerPlayer player, ItemStack stack) {
        BiFunction<ServerPlayer, ItemStack, WeaponGuard> asked = provider;
        return Guard.get(asked, () -> asked.apply(player, stack), NONE);
    }

    /** Two weapons that block together: halfway between them, so two of a kind are like one. */
    public WeaponGuard with(WeaponGuard other) {
        return new WeaponGuard(
                (blockLeak + other.blockLeak) / 2, (blockCost + other.blockCost) / 2);
    }
}
