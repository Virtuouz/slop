package io.github.virtuouz.slop.weapons.impl;

import io.github.virtuouz.slop.weapons.SlopWeapons;
import io.github.virtuouz.slop.weapons.impl.data.Named;
import io.github.virtuouz.slop.weapons.impl.data.WeaponRegistries;
import io.github.virtuouz.slop.weapons.impl.data.WeaponSize;
import io.github.virtuouz.slop.weapons.impl.data.WeaponType;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * Which size a weapon is held at: the one on the stack, else the named weapon's, else that of its
 * kind, else normal. Looks only: reach has its own number.
 */
public final class Sizes {
    /** The hold without a size. It has no file. */
    public static final ResourceLocation NORMAL = id("normal");

    private static final Set<String> LOGGED = ConcurrentHashMap.newKeySet();

    private Sizes() {}

    /** A size's name; without a namespace it is one of ours. */
    static String full(String name) {
        return name.contains(":") ? name : SlopWeapons.MOD_ID + ":" + name;
    }

    /** The name of the size that is asked for, which may be of none that exists. */
    public static String wanted(ItemStack stack, HolderLookup.Provider registries) {
        return Optional.ofNullable(stack.get(WeaponComponent.SIZE))
                .or(() -> Weapons.named(registries, stack).flatMap(Named::size))
                .or(() ->
                        WeaponRegistries.typeOf(registries, stack.getItem())
                                .flatMap(WeaponType::size))
                .map(Sizes::full)
                .orElse(NORMAL.toString());
    }

    /**
     * How large the weapon is held in the third person, by its size and its kind, or empty for
     * normal.
     */
    public static OptionalDouble factor(ItemStack stack, HolderLookup.Provider registries) {
        Optional<Double> size =
                size(stack, registries)
                        .map(found -> found.factor(BuiltInRegistries.ITEM.getKey(stack.getItem())));
        double kind =
                WeaponRegistries.typeOf(registries, stack.getItem())
                        .map(WeaponType::heldSize)
                        .orElse(1.0);
        return size.isEmpty() && kind == 1
                ? OptionalDouble.empty()
                : OptionalDouble.of(kind * size.orElse(1.0));
    }

    /** The same in the first person, where there is little room for more. */
    public static float firstPerson(ItemStack stack, HolderLookup.Provider registries) {
        return size(stack, registries).map(WeaponSize::firstPerson).orElse(1.0).floatValue();
    }

    /** Empty for normal, and for a size that isn't there. */
    private static Optional<WeaponSize> size(ItemStack stack, HolderLookup.Provider registries) {
        String wanted = wanted(stack, registries);
        if (wanted.equals(NORMAL.toString())) {
            return Optional.empty();
        }
        Optional<WeaponSize> size =
                Optional.ofNullable(ResourceLocation.tryParse(wanted))
                        .flatMap(
                                id -> WeaponRegistries.get(registries, WeaponRegistries.SIZES, id));
        // Asked every frame.
        if (size.isEmpty() && LOGGED.add(wanted)) {
            SlopWeapons.LOGGER.warn(
                    "There is no weapon size {}; weapons with it are held at normal size", wanted);
        }
        return size;
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(SlopWeapons.MOD_ID, path);
    }
}
