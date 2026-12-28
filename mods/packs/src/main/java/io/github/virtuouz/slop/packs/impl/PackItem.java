package io.github.virtuouz.slop.packs.impl;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** Using it opens it, sneaking and using it puts it on. */
public final class PackItem extends Item {
    // As many as the game lists for a shulker box.
    private static final int LISTED = 5;

    private final PackKind kind;

    PackItem(PackKind kind, Properties properties) {
        super(properties);
        this.kind = kind;
    }

    public PackKind kind() {
        return kind;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(
            Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer server) {
            int slot =
                    hand == InteractionHand.OFF_HAND
                            ? Inventory.SLOT_OFFHAND
                            : player.getInventory().selected;
            if (player.isSecondaryUseActive()) {
                WornPacks.putOn(server, slot);
            } else {
                PackMenu.openHeld(server, slot);
            }
            // Putting it on may have left another one in the hand.
            stack = player.getItemInHand(hand);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    /** Shulker boxes and bundles ask this. For hoppers see the mixin. */
    @Override
    public boolean canFitInsideContainerItems() {
        return false;
    }

    @Override
    public void onDestroyed(ItemEntity entity) {
        ItemStack stack = entity.getItem();
        PackContents contents = PackContents.of(stack);
        stack.remove(PackItems.CONTENTS);
        ItemUtils.onContainerDestroyed(entity, contents.copies().toList());
    }

    @Override
    public void appendHoverText(
            ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        int rows = Messages.shared().shown().rows().get(kind.ordinal());
        lines.add(
                Component.translatable(
                                rows == 1 ? "item.slop_packs.row" : "item.slop_packs.rows", rows)
                        .withStyle(ChatFormatting.GRAY));
        List<ItemStack> inside = PackContents.of(stack).copies().toList();
        inside.stream()
                .limit(LISTED)
                .forEach(item ->
                        lines.add(
                                Component.translatable(
                                                "container.shulkerBox.itemCount",
                                                item.getHoverName(),
                                                item.getCount())
                                        .withStyle(ChatFormatting.DARK_GRAY)));
        if (inside.size() > LISTED) {
            lines.add(
                    Component.translatable("container.shulkerBox.more", inside.size() - LISTED)
                            .withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
        }
        lines.add(
                Component.translatable("item.slop_packs.put_on")
                        .withStyle(ChatFormatting.DARK_GRAY));
    }
}
