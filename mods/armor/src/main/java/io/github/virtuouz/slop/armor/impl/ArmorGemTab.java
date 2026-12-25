package io.github.virtuouz.slop.armor.impl;

import io.github.virtuouz.slop.core.api.gear.bench.BenchChanges;
import io.github.virtuouz.slop.core.api.gear.bench.BenchView;
import io.github.virtuouz.slop.core.api.gear.bench.GemTab;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** The gems of rolled armor, at a bench. */
final class ArmorGemTab extends GemTab {
    @Override
    public Component gear() {
        return Component.translatable("workbench.slop_armor.gear");
    }

    @Override
    public BenchChanges changes() {
        return BenchChanges.customData(ArmorRoll.KEY);
    }

    @Override
    protected Optional<Gems> gems(BenchView view) {
        ItemStack armor = view.item();
        // Armor without a roll has no gem slots.
        if (!ArmorRoll.present(armor)) {
            return Optional.empty();
        }
        ArmorConfig config =
                view.client() ? ArmorSettings.shown().config() : ArmorConfig.file().get();
        return Armor.slot(armor)
                .map(slot ->
                        new Gems(
                                Armor.gearSlot(slot),
                                Armor.roll(armor).gems(),
                                Armor.gemSlots(armor, view.registries(), config),
                                Optional.empty()));
    }

    @Override
    protected ItemStack with(BenchView view, List<ResourceLocation> gems) {
        ItemStack armor = view.item().copy();
        ArmorRoll roll = Armor.roll(armor);
        new ArmorRoll(roll.tier(), roll.rarity(), roll.effects(), gems).write(armor);
        return armor;
    }
}
