package io.github.virtuouz.slop.downed.impl;

import io.github.virtuouz.slop.core.api.combat.Downed;
import io.github.virtuouz.slop.downed.api.ItemsWhileDown;
import net.fabricmc.fabric.api.entity.event.v1.EntityElytraEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * What hands do: those of somebody who is down nothing, but for the items that are let through, and
 * those of others help. Asked on the server and in the player's own game.
 */
public final class Hands {
    private Hands() {}

    public static void register() {
        AttackBlockCallback.EVENT.register((player, level, hand, pos, side) -> refusal(player));
        AttackEntityCallback.EVENT.register((player, level, hand, target, hit) -> refusal(player));
        PlayerBlockBreakEvents.BEFORE.register(
                (level, player, pos, state, entity) -> !Downed.is(player));
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            if (!Downed.is(player)) {
                return InteractionResult.PASS;
            }
            if (player instanceof ServerPlayer server) {
                restore(server);
                return InteractionResult.FAIL;
            }
            // In their own game a no here would also be one for the item itself.
            return mayUse(player, player.getItemInHand(hand))
                    ? InteractionResult.PASS
                    : InteractionResult.FAIL;
        });
        UseEntityCallback.EVENT.register(
                (player, level, hand, target, hit) -> use(player, hand, target));
        UseItemCallback.EVENT.register(Hands::use);
        EntityElytraEvents.ALLOW.register(entity -> !Downed.is(entity));
    }

    private static InteractionResult refusal(Player player) {
        return Downed.is(player) ? InteractionResult.FAIL : InteractionResult.PASS;
    }

    /** Whether using this item does anything for somebody who is down. */
    public static boolean mayUse(Player player, ItemStack stack) {
        return ItemsWhileDown.usable(player, stack) || isWayUp(player, stack);
    }

    private static boolean isWayUp(Player player, ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        return player instanceof ServerPlayer
                ? Ways.by(WayFiles.How.USE, stack).isPresent()
                : Messages.wayItems()
                        .shown()
                        .items()
                        .contains(BuiltInRegistries.ITEM.getKey(stack.getItem()));
    }

    private static InteractionResult use(Player player, InteractionHand hand, Entity target) {
        if (Downed.is(player)) {
            return InteractionResult.FAIL;
        }
        if (hand != InteractionHand.MAIN_HAND
                || player.isSpectator()
                || !(target instanceof Player down)
                || !Downed.is(down)) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer helper && down instanceof ServerPlayer other) {
            return Downs.help(other, helper, helper.getItemInHand(hand))
                    ? InteractionResult.SUCCESS
                    : InteractionResult.PASS;
        }
        // Their game asks the server again and again while the key is held.
        return InteractionResult.SUCCESS;
    }

    private static InteractionResultHolder<ItemStack> use(
            Player player, Level level, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!Downed.is(player) || ItemsWhileDown.usable(player, stack)) {
            return InteractionResultHolder.pass(stack);
        }
        if (!isWayUp(player, stack)) {
            if (player instanceof ServerPlayer server) {
                restore(server);
            }
            return InteractionResultHolder.fail(stack);
        }
        if (player instanceof ServerPlayer down) {
            Ways.by(WayFiles.How.USE, stack).ifPresent(way -> Downs.goOn(down, way, down, stack));
        }
        return InteractionResultHolder.success(stack);
    }

    /** From the mixin: they press the drop key, which drops nothing but may be a way up. */
    public static void drops(ServerPlayer player) {
        ItemStack stack = player.getMainHandItem();
        Ways.by(WayFiles.How.DROP, stack).ifPresent(way -> Downs.goOn(player, way, player, stack));
        restore(player);
    }

    /** A game without the mod, or the drop key in any, has already changed what it shows. */
    public static void restore(ServerPlayer player) {
        player.containerMenu.sendAllDataToRemote();
    }
}
