package io.github.virtuouz.slop.metals.client;

import io.github.virtuouz.slop.metals.impl.MetalContent;
import io.github.virtuouz.slop.metals.impl.anvil.SmithMoves;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Whoever works at an anvil is drawn with a hammer in place of what they hold. Only while hands are
 * drawn: for everything else in the player's game they hold what they do.
 */
public final class HammerInHand {
    private static int drawing;
    private static ItemStack hammer = ItemStack.EMPTY;

    private HammerInHand() {}

    public static void draw(Runnable hands) {
        drawing++;
        try {
            hands.run();
        } finally {
            drawing--;
        }
    }

    public static ItemStack shown(LivingEntity holder, ItemStack held) {
        if (drawing == 0 || !(holder instanceof Player player) || SmithMoves.piece(player) == null) {
            return held;
        }
        if (hammer.isEmpty()) {
            hammer = new ItemStack(MetalContent.SMITHING_HAMMER);
        }
        return hammer;
    }
}
