package io.github.virtuouz.slop.core.api.combat;

import java.util.Optional;
import java.util.function.BiFunction;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** How the combat engine takes a weapon to be swung, for mods that work without it. */
public final class WeaponKinds {
    private static volatile BiFunction<RegistryAccess, ItemStack, Optional<ResourceLocation>>
            engine = (registries, stack) -> Optional.empty();

    private WeaponKinds() {}

    /** The combat engine says here how it chooses a moveset. */
    public static void provide(
            BiFunction<RegistryAccess, ItemStack, Optional<ResourceLocation>> choose) {
        engine = choose;
    }

    /** The moveset of the stack, or empty without the engine or if it has none. */
    public static Optional<ResourceLocation> moveset(RegistryAccess registries, ItemStack stack) {
        return engine.apply(registries, stack);
    }
}
