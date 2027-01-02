package io.github.virtuouz.slop.combat.impl.dual;

import io.github.virtuouz.slop.combat.api.DualWielding;
import io.github.virtuouz.slop.combat.impl.ShieldRules;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** The hands that began an attack. Read the inventory even during an offhand hit. */
public record Grip(int slot, ItemStack main, @Nullable ItemStack off) {
    public static Grip of(Player player, boolean paired) {
        Inventory inventory = player.getInventory();
        return new Grip(
                inventory.selected,
                inventory.items.get(inventory.selected).copy(),
                paired || ShieldRules.equipped(player)
                        ? inventory.offhand.getFirst().copy()
                        : null);
    }

    public boolean holds(Player player) {
        return matches(
                player,
                !player.getInventory().offhand.getFirst().isEmpty()
                        && DualWielding.of(player).isPresent());
    }

    public boolean matches(Player player, boolean paired) {
        Inventory inventory = player.getInventory();
        if (inventory.selected != slot || !inventory.items.get(slot).is(main.getItem()))
            return false;
        boolean usesBoth = paired || ShieldRules.equipped(player);
        if (off == null) return !usesBoth;
        return usesBoth
                && same(main, inventory.items.get(slot))
                && same(off, inventory.offhand.getFirst());
    }

    private static boolean same(ItemStack accepted, ItemStack now) {
        if (now.isEmpty()) return false;
        // Ordinary wear between contacts doesn't change the weapon.
        if (accepted.getDamageValue() != now.getDamageValue()) {
            accepted.set(DataComponents.DAMAGE, now.get(DataComponents.DAMAGE));
        }
        return ItemStack.isSameItemSameComponents(accepted, now);
    }
}
