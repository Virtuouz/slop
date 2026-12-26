package io.github.virtuouz.slop.downed.api;

import io.github.virtuouz.slop.downed.SlopDowned;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiPredicate;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Items that work as always for somebody who is down, such as one to drink. No other does. Data
 * packs add theirs to the item tag {@code slop_downed:usable_while_down}, mods can also have a
 * rule.
 */
public final class ItemsWhileDown {
    public static final TagKey<Item> USABLE =
            TagKey.create(Registries.ITEM, SlopDowned.id("usable_while_down"));

    private static final List<BiPredicate<Player, ItemStack>> RULES = new CopyOnWriteArrayList<>();

    private ItemsWhileDown() {}

    /** The rule is asked on the server and in the player's own game, so both need the mod. */
    public static void allow(BiPredicate<Player, ItemStack> rule) {
        RULES.add(rule);
    }

    public static boolean usable(Player player, ItemStack stack) {
        return !stack.isEmpty()
                && (stack.is(USABLE) || RULES.stream().anyMatch(rule -> rule.test(player, stack)));
    }
}
