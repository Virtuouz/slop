package io.github.virtuouz.slop.bosses.calling;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;

/**
 * Calls a boss where its {@link Calling} says. A world may have only one, so nothing destroys it:
 * it doesn't burn, blow up or despawn, comes back from the void, and doesn't go into shulker boxes
 * and bundles, which could be lost with it.
 */
public final class CallingItem extends Item {
    private static final int LINES = 2;

    public CallingItem(Properties properties) {
        super(properties.stacksTo(1).fireResistant());
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (context.getPlayer() instanceof ServerPlayer player) {
            Callings.use(player, context.getClickedPos(), context.getItemInHand());
        }
        // Also where it is refused: it was an attempt, and the other hand stays out of it.
        return context.getPlayer() == null
                ? InteractionResult.PASS
                : InteractionResult.sidedSuccess(context.getLevel().isClientSide);
    }

    @Override
    public void appendHoverText(
            ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        for (int i = 1; i <= LINES; i++) {
            lines.add(
                    Component.translatable(getDescriptionId() + ".use_" + i)
                            .withStyle(ChatFormatting.GRAY));
        }
        lines.add(
                Component.translatable(getDescriptionId() + ".danger")
                        .withStyle(ChatFormatting.RED));
    }

    @Override
    public boolean canFitInsideContainerItems() {
        return false;
    }

    /** One of these has come into the world as something lying about. */
    static void protect(ItemEntity entity) {
        entity.setUnlimitedLifetime();
        entity.setInvulnerable(true);
    }
}
