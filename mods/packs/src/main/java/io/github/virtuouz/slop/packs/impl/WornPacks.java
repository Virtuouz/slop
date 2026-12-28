package io.github.virtuouz.slop.packs.impl;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import io.github.virtuouz.slop.packs.SlopPacks;
import java.util.Optional;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

/**
 * The place on the back. It is saved in the player's own file next to the inventory, so that no
 * crash can come between the two.
 */
public final class WornPacks {
    /** The pack, or what is saved of it if the game can't read it. Then it is kept for later. */
    private static final AttachmentType<Either<ItemStack, CompoundTag>> PACK =
            AttachmentRegistry.create(
                    SlopPacks.id("worn"),
                    builder ->
                            // At a death it is taken off before, unless the inventory is kept.
                            builder.persistent(Codec.either(ItemStack.CODEC, CompoundTag.CODEC))
                                    .copyOnDeath());

    private static final AttachmentType<PackLook> LOOK =
            AttachmentRegistry.create(
                    SlopPacks.id("look"),
                    builder -> builder.persistent(PackLook.CODEC).copyOnDeath());

    private WornPacks() {}

    public static void register() {
        // The two above only have to be there before the first player is read.
    }

    /** The stack itself, or an empty one. On the server. */
    public static ItemStack worn(Player player) {
        Either<ItemStack, CompoundTag> pack = player.getAttached(PACK);
        return pack == null ? ItemStack.EMPTY : pack.left().orElse(ItemStack.EMPTY);
    }

    /** Also not if something is there that can't be read. */
    static boolean isFree(Player player) {
        return !player.hasAttached(PACK);
    }

    public static PackLook look(Player player) {
        return player.getAttachedOrElse(LOOK, PackLook.FULL);
    }

    static Optional<PackKind> kind(Player player) {
        return worn(player).getItem() instanceof PackItem item
                ? Optional.of(item.kind())
                : Optional.empty();
    }

    public static void wear(ServerPlayer player, ItemStack stack) {
        if (stack.isEmpty()) {
            player.removeAttached(PACK);
        } else {
            player.setAttached(PACK, Either.left(stack));
        }
        Messages.show(player);
    }

    public static void choose(ServerPlayer player, PackLook look) {
        if (look(player) != look) {
            player.setAttached(LOOK, look);
            Messages.show(player);
        }
    }

    /** Puts on what is in this slot. What was worn before takes its place there. */
    public static void putOn(ServerPlayer player, int slot) {
        Inventory inventory = player.getInventory();
        ItemStack stack = inventory.getItem(slot);
        if (!PackMenu.mayUse(player)
                || !(stack.getItem() instanceof PackItem)
                || stack.getCount() != 1) {
            return;
        }
        if (unreadable(player)) {
            PackMenu.say(player, "message.slop_packs.unreadable");
            return;
        }
        ItemStack before = worn(player);
        inventory.setItem(slot, before);
        wear(player, stack);
        sound(player);
    }

    /** Back into the inventory, or not at all if that is full. */
    public static void takeOff(ServerPlayer player) {
        ItemStack stack = worn(player);
        if (stack.isEmpty() || !PackMenu.mayUse(player)) {
            return;
        }
        Inventory inventory = player.getInventory();
        // Not with the game's own way to add items: it destroys what doesn't fit in creative mode.
        int slot =
                player.getMainHandItem().isEmpty() ? inventory.selected : inventory.getFreeSlot();
        if (slot < 0) {
            PackMenu.say(player, "message.slop_packs.no_room");
            return;
        }
        wear(player, ItemStack.EMPTY);
        inventory.setItem(slot, stack);
        sound(player);
    }

    /** At a death, right after the inventory, and like it. */
    public static void drop(ServerPlayer player) {
        ItemStack stack = worn(player);
        if (stack.isEmpty()) {
            return;
        }
        wear(player, ItemStack.EMPTY);
        if (!EnchantmentHelper.has(stack, EnchantmentEffectComponents.PREVENT_EQUIPMENT_DROP)) {
            player.drop(stack, true, false);
        }
    }

    private static boolean unreadable(Player player) {
        Either<ItemStack, CompoundTag> pack = player.getAttached(PACK);
        return pack != null && pack.right().isPresent();
    }

    private static void sound(ServerPlayer player) {
        player.level()
                .playSound(
                        null,
                        player.getX(),
                        player.getY(),
                        player.getZ(),
                        SoundEvents.ARMOR_EQUIP_LEATHER.value(),
                        player.getSoundSource(),
                        1,
                        0.8F);
    }
}
