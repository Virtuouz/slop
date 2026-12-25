package io.github.virtuouz.slop.weapons.impl;

import io.github.virtuouz.slop.core.api.gear.GearReroll;
import io.github.virtuouz.slop.core.api.gear.tooltip.GearTooltip;
import io.github.virtuouz.slop.weapons.SlopWeapons;
import io.github.virtuouz.slop.weapons.impl.data.WeaponRegistries;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;

/**
 * A new rarity and new effects at the anvil, for a price that never changes. Nothing is rolled
 * until the result is taken: what the anvil shows before is a stand-in without rarity, effects or
 * numbers, so there is nothing to look up and nothing to try again for free.
 */
public final class AnvilReroll {
    /** What a re-roll is paid with, next to levels. */
    public static final TagKey<Item> MATERIAL =
            TagKey.create(
                    Registries.ITEM,
                    ResourceLocation.fromNamespaceAndPath(SlopWeapons.MOD_ID, "reroll_material"));

    /** The one the core asks. */
    static final GearReroll REROLL = new Reroll();

    private AnvilReroll() {}

    private static Network.Settings settings(Player player) {
        return player.level().isClientSide() ? Network.shown() : Network.Settings.own();
    }

    /** Named weapons are fixed, and a damaged one with its own repair material is repaired. */
    private static final class Reroll implements GearReroll {
        @Override
        public DataComponentType<Unit> preview() {
            return WeaponComponent.PREVIEW;
        }

        @Override
        public boolean accepts(Player player, ItemStack weapon, ItemStack material) {
            Network.Settings settings = settings(player);
            HolderLookup.Provider registries = player.registryAccess();
            WeaponComponent component = weapon.get(WeaponComponent.TYPE);
            boolean own = weapon.getItem() instanceof WeaponItem;
            // Another weapon's first roll is this one, or a roll it already has.
            return (own
                            ? WeaponRegistries.typeOf(registries, weapon.getItem()).isPresent()
                            : settings.rollsAtAnvil(weapon))
                    && paid(material, settings.rerollMaterials())
                    // Damaged data would be lost.
                    && (component == null || component.data().isPresent())
                    && Weapons.data(weapon).named().isEmpty()
                    && WeaponRoller.fewestGemSlots(registries).isPresent()
                    && !(weapon.isDamaged()
                            && (own
                                    ? Weapons.material(registries, weapon)
                                            .map(found -> found.repairs(material))
                                            .orElse(false)
                                    : weapon.getItem().isValidRepairItem(weapon, material)));
        }

        @Override
        public boolean paid(ItemStack material, int count) {
            return material.is(MATERIAL) && material.getCount() >= count;
        }

        @Override
        public int materials(Player player) {
            return settings(player).rerollMaterials();
        }

        @Override
        public int levels(Player player) {
            return settings(player).rerollLevels();
        }

        @Override
        public void hide(Player player, ItemStack preview) {
            WeaponData data = Weapons.data(preview);
            Weapons.write(
                    preview,
                    new WeaponData(
                            data.score(),
                            Optional.empty(),
                            data.material(),
                            data.blade(),
                            data.handle(),
                            List.of(),
                            data.gems(),
                            data.named(),
                            data.version()));
            // Our own shows no numbers until it is rolled. Another weapon's stay as they are.
            if (preview.getItem() instanceof WeaponItem) {
                preview.set(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
                preview.set(DataComponents.REPAIR_COST, 0);
            }
        }

        @Override
        public void roll(Player player, ItemStack stack) {
            WeaponData rolled =
                    WeaponRoller.reroll(stack, player.registryAccess(), player.getRandom())
                            // The offer made sure, and data only changes with a restart.
                            .orElseThrow();
            Weapons.write(stack, rolled);
            Weapons.refresh(stack, player.registryAccess());
        }
    }

    /** The unknown part of a preview's tooltip, with a warning for gems that may not fit. */
    static void describe(List<Component> lines, WeaponData data, HolderLookup.Provider registries) {
        lines.add(
                Component.translatable("tooltip.slop_weapons.reroll")
                        .withStyle(ChatFormatting.GOLD));
        OptionalInt slots = WeaponRoller.fewestGemSlots(registries);
        if (slots.isPresent() && data.gems().size() > slots.getAsInt()) {
            lines.add(
                    Component.translatable("tooltip.slop_weapons.reroll.gems")
                            .withStyle(ChatFormatting.RED));
            data.gems()
                    .subList(slots.getAsInt(), data.gems().size())
                    .forEach(gem ->
                            lines.add(GearTooltip.gemName(gem).withStyle(ChatFormatting.RED)));
        }
    }
}
