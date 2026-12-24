package io.github.virtuouz.slop.combat.api;

import io.github.virtuouz.slop.combat.impl.data.CombatData;
import io.github.virtuouz.slop.combat.impl.dual.Dual;
import io.github.virtuouz.slop.combat.impl.dual.Overrides;
import io.github.virtuouz.slop.core.api.combat.DualWield;
import java.util.Optional;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * Which moveset an item has. Works on the server and, with the values the server sent, in the
 * player's game: pass the level's {@code registryAccess()}.
 */
public final class Movesets {
    /** In a weapon entry: the item keeps vanilla behavior. */
    public static final ResourceLocation NONE =
            ResourceLocation.fromNamespaceAndPath("slop_combat", "none");

    public record Found(ResourceLocation id, Moveset moveset) {}

    private Movesets() {}

    /** Empty for items that behave as in vanilla. */
    public static Optional<Found> of(RegistryAccess registries, ItemStack stack) {
        if (stack.isEmpty()) {
            return Optional.empty();
        }
        Overrides.Item override = Overrides.current().item(stack);
        return override.moveset()
                .or(() -> CombatData.choose(registries, stack))
                .flatMap(id ->
                        get(registries, id)
                                .map(moveset ->
                                        new Found(id, held(registries, moveset, stack, override))));
    }

    // What the server's owner or the stack itself says about the hands it takes.
    private static Moveset held(
            RegistryAccess registries, Moveset moveset, ItemStack stack, Overrides.Item override) {
        boolean both = override.twoHanded().orElse(moveset.twoHanded());
        return moveset.withTwoHanded(
                both
                        && !stack.getOrDefault(Dual.oneHanded(), Boolean.FALSE)
                        && !DualWield.madeOneHanded(registries, stack));
    }

    public static Optional<Moveset> get(RegistryAccess registries, ResourceLocation id) {
        return CombatData.moveset(registries, id);
    }
}
