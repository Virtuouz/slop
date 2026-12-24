package io.github.virtuouz.slop.combat.impl.dual;

import net.minecraft.core.Holder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * For the length of one hit, the off hand's weapon reads as the main hand's and the other way
 * round. So vanilla's attack, enchantments, durability and every mod that looks at the main hand
 * see the weapon that strikes, and what they change lands on it.
 *
 * <p>Nothing moves and no attribute is touched: the two hands are only answered for each other, and
 * attribute values are worked out on a copy. So whatever happens in the hit, the inventory and the
 * player stay true. What is not part of the hit, such as the sync to the game, saving, being hurt
 * and dying, is {@link #pause paused} around.
 */
public final class HandSwap {
    @Nullable private static Player swapped;

    private HandSwap() {}

    public static boolean isSwapped(Player player) {
        return swapped == player;
    }

    /** Runs a hit with the hands the other way round. Within one, it just runs. */
    public static void run(Player player, Runnable hit) {
        if (swapped != null) {
            hit.run();
            return;
        }
        swapped = player;
        try {
            hit.run();
        } finally {
            swapped = null;
        }
    }

    /** Ends the swap for a while: give what this returns to {@link #resume}, in a finally. */
    @Nullable
    public static Player pause() {
        Player was = swapped;
        swapped = null;
        return was;
    }

    public static void resume(@Nullable Player was) {
        swapped = was;
    }

    /** The slot that a request for {@code slot} means for this player now. */
    public static EquipmentSlot slot(Player player, EquipmentSlot slot) {
        if (player != swapped) {
            return slot;
        }
        return switch (slot) {
            case MAINHAND -> EquipmentSlot.OFFHAND;
            case OFFHAND -> EquipmentSlot.MAINHAND;
            default -> slot;
        };
    }

    /** The same for a numbered slot of the inventory. */
    public static int slot(Inventory inventory, int slot) {
        if (inventory.player != swapped) {
            return slot;
        }
        return slot == inventory.selected
                ? Inventory.SLOT_OFFHAND
                : slot == Inventory.SLOT_OFFHAND ? inventory.selected : slot;
    }

    /** The attribute's value while swapped. */
    public static double swappedValue(Player player, Holder<Attribute> attribute) {
        Inventory inventory = player.getInventory();
        ItemStack main = inventory.items.get(inventory.selected);
        ItemStack off = inventory.offhand.getFirst();
        return value(player, attribute, main, off, main);
    }

    /**
     * The value with other items in the hands: {@code main}'s main-hand modifiers out and {@code
     * inMain}'s in, and in the off hand's place those of {@code inOff}.
     */
    static double value(
            Player player,
            Holder<Attribute> attribute,
            ItemStack main,
            ItemStack inMain,
            ItemStack inOff) {
        AttributeInstance now = player.getAttribute(attribute);
        if (now == null) {
            return player.getAttributes().getValue(attribute);
        }
        AttributeInstance then = new AttributeInstance(attribute, changed -> {});
        then.replaceFrom(now);
        main.forEachModifier(
                EquipmentSlot.MAINHAND,
                (a, m) -> {
                    // Only the item's own: something else under its ID stays.
                    if (a.equals(attribute) && m.equals(then.getModifier(m.id()))) {
                        then.removeModifier(m.id());
                    }
                });
        if (!inOff.isEmpty()) {
            inMain.forEachModifier(
                    EquipmentSlot.OFFHAND,
                    (a, m) -> {
                        if (a.equals(attribute)) {
                            then.removeModifier(m.id());
                        }
                    });
        }
        inMain.forEachModifier(
                EquipmentSlot.MAINHAND,
                (a, m) -> {
                    if (a.equals(attribute)) {
                        then.addOrUpdateTransientModifier(m);
                    }
                });
        inOff.forEachModifier(
                EquipmentSlot.OFFHAND,
                (a, m) -> {
                    if (a.equals(attribute)) {
                        then.addOrUpdateTransientModifier(m);
                    }
                });
        return then.getValue();
    }
}
