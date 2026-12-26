package io.github.virtuouz.slop.weapons.impl;

import io.github.virtuouz.slop.core.api.gear.score.Tiers;
import io.github.virtuouz.slop.weapons.SlopWeapons;
import io.github.virtuouz.slop.weapons.impl.data.WeaponRegistries;
import io.github.virtuouz.slop.weapons.impl.data.WeaponType;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * Which size a weapon is held at: the one on the stack, else its weapon type's for its tier, else
 * normal.
 */
public final class Sizes {
    /** The hold without a size. It has no file. */
    public static final ResourceLocation NORMAL = id("normal");

    // Tiers I to V: the top two are held a little larger. Hit ranges don't change.
    private static final float[] TIERS = {1, 1, 1, 1.1F, 1.15F};

    private static final Set<String> LOGGED = ConcurrentHashMap.newKeySet();

    private Sizes() {}

    /** How large a tier is held when nothing else gives a size. */
    public static float ofTier(int tier) {
        return TIERS[tier - 1];
    }

    /** A size's name; without a namespace it is one of ours. */
    static String full(String name) {
        return name.contains(":") ? name : SlopWeapons.MOD_ID + ":" + name;
    }

    /** The name of the size that is asked for, which may be of none that exists. */
    public static String wanted(ItemStack stack, HolderLookup.Provider registries) {
        String own = stack.get(WeaponComponent.SIZE);
        if (own != null) {
            return full(own);
        }
        int tier = tier(stack, registries);
        return WeaponRegistries.typeOf(registries, stack.getItem())
                .map(type -> type.sizes().get(Integer.toString(tier)))
                .map(Sizes::full)
                .orElse(NORMAL.toString());
    }

    /**
     * How large the weapon is held, by its size and its kind, or empty for a kind and size that
     * leave that to the tier.
     */
    public static OptionalDouble factor(ItemStack stack, HolderLookup.Provider registries) {
        OptionalDouble size = ofSize(stack, registries);
        double kind =
                WeaponRegistries.typeOf(registries, stack.getItem())
                        .map(WeaponType::heldSize)
                        .orElse(1.0);
        return kind == 1
                ? size
                : OptionalDouble.of(kind * size.orElseGet(() -> ofTier(tier(stack, registries))));
    }

    /** Empty for normal, and for a size that isn't there. */
    private static OptionalDouble ofSize(ItemStack stack, HolderLookup.Provider registries) {
        String wanted = wanted(stack, registries);
        if (wanted.equals(NORMAL.toString())) {
            return OptionalDouble.empty();
        }
        ResourceLocation id = ResourceLocation.tryParse(wanted);
        var size =
                id == null
                        ? null
                        : WeaponRegistries.get(registries, WeaponRegistries.SIZES, id).orElse(null);
        if (size == null) {
            // Asked every frame.
            if (LOGGED.add(wanted)) {
                SlopWeapons.LOGGER.warn(
                        "There is no weapon size {}; weapons with it are held at normal size",
                        wanted);
            }
            return OptionalDouble.empty();
        }
        return OptionalDouble.of(
                size.factor(
                        BuiltInRegistries.ITEM.getKey(stack.getItem()), tier(stack, registries)));
    }

    private static int tier(ItemStack stack, HolderLookup.Provider registries) {
        return Tiers.of(Weapons.score(stack, registries));
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(SlopWeapons.MOD_ID, path);
    }
}
