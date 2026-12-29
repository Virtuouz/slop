package io.github.virtuouz.slop.core.impl.gear;

import io.github.virtuouz.slop.core.api.gear.GearReroll;
import io.github.virtuouz.slop.core.api.unique.PlainUnique;
import java.util.Optional;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringUtil;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** The anvil's part of a re-roll, for the gear of every mod that has one. */
public final class AnvilRerolls {
    private AnvilRerolls() {}

    /**
     * @param preview what the result slot shows
     * @param materials how many of the second slot's items it takes
     */
    public record Offer(ItemStack preview, int materials, int levels) {}

    /**
     * The re-roll the anvil offers for these two items, if any.
     *
     * @param name what is in the anvil's name field, or null before the player's game has sent it
     */
    public static Optional<Offer> offer(
            Player player, ItemStack gear, ItemStack material, String name) {
        if (gear.getCount() != 1 || PlainUnique.id(gear).isPresent()) {
            return Optional.empty();
        }
        Optional<GearReroll> found =
                GearMods.all().stream()
                        .flatMap(mod -> mod.reroll().stream())
                        .filter(reroll -> reroll.accepts(player, gear, material))
                        .findFirst();
        if (found.isEmpty()) {
            return Optional.empty();
        }
        GearReroll reroll = found.get();
        ItemStack preview = gear.copy();
        reroll.hide(player, preview);
        preview.set(reroll.preview(), Unit.INSTANCE);

        int levels = reroll.levels(player);
        // Renaming costs its level on top, as it does by itself.
        if (name != null) {
            if (StringUtil.isBlank(name)) {
                if (gear.has(DataComponents.CUSTOM_NAME)) {
                    preview.remove(DataComponents.CUSTOM_NAME);
                    levels++;
                }
            } else if (!name.equals(gear.getHoverName().getString())) {
                preview.set(DataComponents.CUSTOM_NAME, Component.literal(name));
                levels++;
            }
        }
        return Optional.of(new Offer(preview, reroll.materials(player), levels));
    }

    /** Whose stand-in this is, if it is one. */
    public static Optional<GearReroll> pending(ItemStack stack) {
        return GearMods.all().stream()
                .flatMap(mod -> mod.reroll().stream())
                .filter(reroll -> stack.has(reroll.preview()))
                .findFirst();
    }

    /** Rolls a stand-in that is being taken, on the server. Anything else stays as it is. */
    public static void reveal(Player player, ItemStack stack) {
        if (player.level().isClientSide()) {
            return;
        }
        pending(stack)
                .ifPresent(reroll -> {
                    reroll.roll(player, stack);
                    stack.remove(reroll.preview());
                });
    }

    /**
     * Rolls before a shift-click moves the result, but only if it will move: a stand-in that stays
     * in the anvil must not show what was rolled.
     *
     * @return false if a stand-in must not be moved at all
     */
    public static boolean beforeQuickMove(AnvilMenu menu, Player player, int index) {
        if (index != AnvilMenu.RESULT_SLOT) {
            return true;
        }
        Slot result = menu.getSlot(index);
        if (pending(result.getItem()).isEmpty()) {
            return true;
        }
        // Vanilla's own clicks ask first, but other code may not.
        if (!result.mayPickup(player)) {
            return false;
        }
        // Gear doesn't stack, so it needs an empty slot.
        if (menu.slots.stream().skip(AnvilMenu.RESULT_SLOT + 1).anyMatch(slot -> !slot.hasItem())) {
            reveal(player, result.getItem());
            return true;
        }
        return false;
    }
}
