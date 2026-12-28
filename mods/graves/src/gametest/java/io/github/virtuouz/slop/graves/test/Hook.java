package io.github.virtuouz.slop.graves.test;

import io.github.virtuouz.slop.graves.api.Graves;
import io.github.virtuouz.slop.graves.api.WornPlace;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Another mod's place at the belt, saved with the player. It takes no sticks. */
public final class Hook implements WornPlace {
    public static final Hook PLACE = new Hook();

    private static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath("slop_graves_test", "hook");
    private static final AttachmentType<ItemStack> WORN =
            AttachmentRegistry.create(
                    ID, builder -> builder.persistent(ItemStack.CODEC).copyOnDeath());

    /** Lets it fail as a mod with a mistake would. */
    public static boolean broken;

    static {
        Graves.addPlace(ID, PLACE);
    }

    private Hook() {}

    @Override
    public ItemStack get(ServerPlayer player) {
        return player.getAttachedOrElse(WORN, ItemStack.EMPTY);
    }

    @Override
    public boolean accepts(ServerPlayer player, ItemStack stack) {
        return !stack.is(Items.STICK);
    }

    @Override
    public void put(ServerPlayer player, ItemStack stack) {
        if (broken) {
            throw new IllegalStateException("On purpose");
        }
        player.setAttached(WORN, stack);
    }

    public void drop(ServerPlayer player) {
        ItemStack stack = get(player);
        if (!stack.isEmpty()) {
            player.removeAttached(WORN);
            player.drop(stack, true, false);
        }
    }
}
