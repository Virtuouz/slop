package io.github.virtuouz.slop.weapons.impl;

import io.github.virtuouz.slop.weapons.SlopWeapons;
import io.github.virtuouz.slop.weapons.impl.data.WeaponRegistries;
import io.github.virtuouz.slop.weapons.impl.gem.GemItem;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.StringUtil;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.Slot;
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

    private AnvilReroll() {}

    /**
     * @param preview what the result slot shows
     * @param materials how many of the second slot's items it takes
     */
    public record Offer(ItemStack preview, int materials, int levels) {}

    /**
     * The re-roll the anvil offers for these two items, if any. Named weapons are fixed, and a
     * damaged weapon with its own repair material is repaired instead.
     *
     * @param name what is in the anvil's name field, or null before the player's game has sent it
     */
    public static Optional<Offer> offer(
            Player player, ItemStack weapon, ItemStack material, String name) {
        Network.Settings settings =
                player.level().isClientSide() ? Network.shown() : Network.Settings.own();
        HolderLookup.Provider registries = player.registryAccess();
        WeaponComponent component = weapon.get(WeaponComponent.TYPE);
        boolean own = weapon.getItem() instanceof WeaponItem;
        // Another weapon's first roll is this one, or a roll it already has.
        if (!(own
                        ? WeaponRegistries.typeOf(registries, weapon.getItem()).isPresent()
                        : settings.rollsAtAnvil(weapon))
                || weapon.getCount() != 1
                || !paid(material, settings.rerollMaterials())
                // Damaged data would be lost.
                || component != null && component.data().isEmpty()
                || Weapons.data(weapon).named().isPresent()
                || WeaponRoller.fewestGemSlots(registries).isEmpty()
                || weapon.isDamaged()
                        && (own
                                ? Weapons.material(registries, weapon)
                                        .map(found -> found.repairs(material))
                                        .orElse(false)
                                : weapon.getItem().isValidRepairItem(weapon, material))) {
            return Optional.empty();
        }

        ItemStack preview = weapon.copy();
        WeaponData data = Weapons.data(weapon);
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
        preview.set(WeaponComponent.PREVIEW, Unit.INSTANCE);
        // Our own shows no numbers until it is rolled. Another weapon's stay as they are.
        if (own) {
            preview.set(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
        }

        int levels = settings.rerollLevels();
        // Renaming costs its level on top, as it does by itself.
        if (name != null) {
            if (StringUtil.isBlank(name)) {
                if (weapon.has(DataComponents.CUSTOM_NAME)) {
                    preview.remove(DataComponents.CUSTOM_NAME);
                    levels++;
                }
            } else if (!name.equals(weapon.getHoverName().getString())) {
                preview.set(DataComponents.CUSTOM_NAME, Component.literal(name));
                levels++;
            }
        }
        return Optional.of(new Offer(preview, settings.rerollMaterials(), levels));
    }

    /** Whether the second slot still holds the price. */
    public static boolean paid(ItemStack material, int count) {
        return material.is(MATERIAL) && material.getCount() >= count;
    }

    /** Rolls a preview that is being taken, on the server. Anything else stays as it is. */
    public static void reveal(Player player, ItemStack stack) {
        if (player.level().isClientSide() || !stack.has(WeaponComponent.PREVIEW)) {
            return;
        }
        WeaponData rolled =
                WeaponRoller.reroll(stack, player.registryAccess(), player.getRandom())
                        // The offer made sure, and data only changes with a restart.
                        .orElseThrow();
        stack.remove(WeaponComponent.PREVIEW);
        Weapons.write(stack, rolled);
        Weapons.refresh(stack, player.registryAccess());
    }

    /**
     * Rolls before a shift-click moves the result, but only if it will move: a preview that stays
     * in the anvil must not show what was rolled.
     *
     * @return false if a preview must not be moved at all
     */
    public static boolean beforeQuickMove(AnvilMenu menu, Player player, int index) {
        if (index != AnvilMenu.RESULT_SLOT) {
            return true;
        }
        Slot result = menu.getSlot(index);
        if (!result.getItem().has(WeaponComponent.PREVIEW)) {
            return true;
        }
        // Vanilla's own clicks ask first, but other code may not.
        if (!result.mayPickup(player)) {
            return false;
        }
        // A weapon doesn't stack, so it needs an empty slot.
        if (menu.slots.stream().skip(AnvilMenu.RESULT_SLOT + 1).anyMatch(slot -> !slot.hasItem())) {
            reveal(player, result.getItem());
            return true;
        }
        return false;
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
                    .forEach(gem -> lines.add(GemItem.name(gem).withStyle(ChatFormatting.RED)));
        }
    }
}
