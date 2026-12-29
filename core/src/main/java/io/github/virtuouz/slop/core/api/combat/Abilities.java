package io.github.virtuouz.slop.core.api.combat;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiFunction;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * The abilities that an item brings of its own, beside the one of its kind of weapon. Mods say here
 * what theirs are, and the combat engine puts them on the numbers from 2 on. Each is the ID of a
 * file in {@code slop_combat/ability}. Asked on the server and in a player's game alike, so a
 * source may only go by what both know of a stack.
 */
public final class Abilities {
    /** The ranks our own mods use. Lower ones come first. */
    public static final int NAMED = 100;

    public static final int SPELL = 200;
    public static final int GEM = 300;

    private record Source(
            int rank, BiFunction<RegistryAccess, ItemStack, List<ResourceLocation>> ids) {}

    private static final List<Source> OWN = new CopyOnWriteArrayList<>();
    private static final List<BiFunction<RegistryAccess, ItemStack, Optional<ResourceLocation>>>
            BASE = new CopyOnWriteArrayList<>();

    private Abilities() {}

    /** Adds abilities of an item itself. Those of a lower rank get the lower numbers. */
    public static void own(
            int rank, BiFunction<RegistryAccess, ItemStack, List<ResourceLocation>> source) {
        OWN.add(new Source(rank, source));
        OWN.sort(Comparator.comparingInt(Source::rank));
    }

    /**
     * For an item that has another base ability than its kind of weapon. The first answer counts.
     */
    public static void base(
            BiFunction<RegistryAccess, ItemStack, Optional<ResourceLocation>> source) {
        BASE.add(source);
    }

    /** What the stack brings of its own, in the order of the numbers. */
    public static List<ResourceLocation> own(RegistryAccess registries, ItemStack stack) {
        if (OWN.isEmpty() || stack.isEmpty()) {
            return List.of();
        }
        List<ResourceLocation> all = new ArrayList<>();
        for (Source source : OWN) {
            all.addAll(source.ids.apply(registries, stack));
        }
        return all;
    }

    /** The base ability that the stack names itself, if it does. */
    public static Optional<ResourceLocation> base(RegistryAccess registries, ItemStack stack) {
        if (stack.isEmpty()) {
            return Optional.empty();
        }
        for (var source : BASE) {
            Optional<ResourceLocation> named = source.apply(registries, stack);
            if (named.isPresent()) {
                return named;
            }
        }
        return Optional.empty();
    }
}
