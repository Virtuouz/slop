package io.github.virtuouz.slop.weapons.impl;

import io.github.virtuouz.slop.core.api.gear.Rarity;
import io.github.virtuouz.slop.core.api.gear.score.Tiers;
import io.github.virtuouz.slop.core.api.gear.tooltip.GearTooltip;
import io.github.virtuouz.slop.weapons.impl.data.WeaponRegistries;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;

/** What the roll of vanilla's or another mod's weapon adds to its tooltip. */
public final class OtherTooltip {
    private OtherTooltip() {}

    /**
     * @param result what lies in the result slot of a crafting grid or a trade, if it is this stack
     */
    public static List<Component> lines(
            ItemStack stack, HolderLookup.Provider registries, Result result) {
        List<Component> lines = new ArrayList<>();
        if (!Weapons.isRolled(stack)) {
            Network.Settings settings = Network.shown();
            boolean may =
                    result == Result.CRAFTED && settings.craftedRolls()
                            || result == Result.TRADED && settings.tradeRolls();
            if (may && OtherKinds.canRoll(stack, settings.excluded())) {
                lines.add(
                        Component.translatable("tooltip.slop_weapons.may_roll")
                                .withStyle(ChatFormatting.GOLD));
            }
            return lines;
        }
        WeaponData data = Weapons.data(stack);
        Optional<Rarity> rarity =
                data.rarity()
                        .flatMap(id ->
                                WeaponRegistries.get(registries, WeaponRegistries.RARITIES, id));
        MutableComponent tier =
                Component.translatable(
                        "tooltip.slop_weapons.tier",
                        WeaponItem.roman(Tiers.of(Weapons.score(stack, registries))));
        data.rarity()
                .ifPresent(id ->
                        tier.append(" - ")
                                .append(WeaponItem.name("rarity", id, rarity.isPresent())));
        boolean preview = stack.has(WeaponComponent.PREVIEW);
        if (preview) {
            tier.append(" - ???");
        }
        lines.add(
                rarity.map(found -> tier.withStyle(style -> style.withColor(found.color())))
                        .orElseGet(() -> tier.withStyle(ChatFormatting.GRAY)));
        Weapons.shownEffects(stack, registries)
                .forEach(effect -> GearTooltip.effect(lines, effect));
        if (preview) {
            AnvilReroll.describe(lines, data, registries);
        } else {
            GemTooltip.add(lines, stack, registries, Network.viewer());
        }
        return lines;
    }

    /** Where a stack lies, as far as the tooltip cares. */
    public enum Result {
        CRAFTED,
        TRADED,
        NONE
    }
}
