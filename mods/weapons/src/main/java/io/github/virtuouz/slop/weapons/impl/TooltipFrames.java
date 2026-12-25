package io.github.virtuouz.slop.weapons.impl;

import io.github.virtuouz.slop.core.api.gear.score.Tiers;
import io.github.virtuouz.slop.weapons.SlopWeapons;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.HolderLookup;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * Which frame a rolled weapon's tooltip wears. These are IDs of tooltip styles, the most special
 * first, and the first one a file describes counts. So a pack gives its named weapon or rarity a
 * frame by adding the file.
 */
public final class TooltipFrames {
    private static final int TOP_TIER = 5;

    private TooltipFrames() {}

    /** None for an item without a roll, which stays as ordinary as it is. */
    public static List<ResourceLocation> of(ItemStack stack, HolderLookup.Provider registries) {
        WeaponData data = Weapons.data(stack);
        if (data.rarity().isEmpty()) {
            return List.of();
        }
        return of(data.named(), data.rarity(), Tiers.of(Weapons.score(stack, registries)));
    }

    static List<ResourceLocation> of(
            Optional<ResourceLocation> named, Optional<ResourceLocation> rarity, int tier) {
        List<ResourceLocation> frames = new ArrayList<>(3);
        if (rarity.isPresent()) {
            named.ifPresent(id -> frames.add(id.withPrefix("named/")));
            if (tier >= TOP_TIER) {
                frames.add(
                        ResourceLocation.fromNamespaceAndPath(
                                SlopWeapons.MOD_ID, "tier/" + TOP_TIER));
            }
            frames.add(rarity.get().withPrefix("rarity/"));
        }
        return frames;
    }
}
