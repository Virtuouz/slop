package io.github.virtuouz.slop.weapons.impl;

import io.github.virtuouz.slop.weapons.SlopWeapons;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * Which frame a rolled weapon's tooltip wears. These are IDs of tooltip styles, the most special
 * first, and the first one a file describes counts. So a pack gives its named weapon or rarity a
 * frame by adding the file.
 */
public final class TooltipFrames {
    /** The grandest frame of all rarities, for named weapons without one of their own. */
    private static final ResourceLocation GRAND =
            ResourceLocation.fromNamespaceAndPath(SlopWeapons.MOD_ID, "rarity/legendary");

    private TooltipFrames() {}

    /** None for an item without a roll, which stays as ordinary as it is. */
    public static List<ResourceLocation> of(ItemStack stack) {
        WeaponData data = Weapons.data(stack);
        return of(data.named(), data.rarity());
    }

    static List<ResourceLocation> of(
            Optional<ResourceLocation> named, Optional<ResourceLocation> rarity) {
        if (rarity.isEmpty()) {
            return List.of();
        }
        ResourceLocation frame = rarity.get().withPrefix("rarity/");
        return named.map(id -> Stream.of(id.withPrefix("named/"), GRAND, frame).distinct().toList())
                .orElse(List.of(frame));
    }
}
