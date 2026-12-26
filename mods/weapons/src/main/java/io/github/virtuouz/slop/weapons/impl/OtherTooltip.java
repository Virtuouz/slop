package io.github.virtuouz.slop.weapons.impl;

import io.github.virtuouz.slop.core.api.gear.GearSource;
import io.github.virtuouz.slop.core.api.gear.Rarity;
import io.github.virtuouz.slop.core.api.gear.score.Tiers;
import io.github.virtuouz.slop.core.api.gear.tooltip.GearTooltip;
import io.github.virtuouz.slop.weapons.impl.data.WeaponRegistries;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** What the roll of vanilla's or another mod's weapon adds to its tooltip. */
public final class OtherTooltip {
    private OtherTooltip() {}

    /**
     * @param result what lies in the result slot of a crafting grid or a trade, if it is this stack
     */
    public static List<Component> lines(
            ItemStack stack, HolderLookup.Provider registries, Optional<GearSource> result) {
        List<Component> lines = new ArrayList<>();
        if (!Weapons.isRolled(stack)) {
            Network.Settings settings = Network.shown();
            boolean may =
                    result.equals(Optional.of(GearSource.CRAFTED)) && settings.craftedRolls()
                            || result.equals(Optional.of(GearSource.TRADE))
                                    && settings.tradeRolls();
            if (may && OtherKinds.canRoll(stack, settings.excluded())) {
                GearTooltip.mayRoll(lines);
            }
            return lines;
        }
        WeaponData data = Weapons.data(stack);
        Optional<Rarity> rarity =
                data.rarity()
                        .flatMap(id ->
                                WeaponRegistries.get(registries, WeaponRegistries.RARITIES, id));
        boolean preview = stack.has(WeaponComponent.PREVIEW);
        GearTooltip.tier(
                lines, Tiers.of(Weapons.score(stack, registries)), data.rarity(), rarity, preview);
        // Without a base they are vanilla's, which has never said them.
        if (data.base().isPresent()) {
            Numbers.of(stack, registries).describe(lines);
        }
        Weapons.shownEffects(stack, registries)
                .forEach(effect -> GearTooltip.effect(lines, effect));
        if (preview) {
            AnvilReroll.describe(lines, data, registries);
        } else {
            GemTooltip.add(lines, stack, registries, Network.viewer());
        }
        return lines;
    }
}
