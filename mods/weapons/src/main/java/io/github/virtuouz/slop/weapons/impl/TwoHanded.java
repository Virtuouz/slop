package io.github.virtuouz.slop.weapons.impl;

import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/** A two-handed weapon occupies the off hand unless its grip accommodates a shield. */
public final class TwoHanded {
    private TwoHanded() {}

    public static boolean blocksOffHand(LivingEntity entity) {
        ItemStack main = entity.getMainHandItem();
        var entry = WeaponEntries.of(main);
        if (entry != null
                && entry.shield()
                && entity.getOffhandItem().getUseAnimation()
                        == net.minecraft.world.item.UseAnim.BLOCK) return false;
        return main.getItem() instanceof WeaponItem
                && !Weapons.oneHanded(entity.registryAccess(), main)
                && Weapons.twoHanded(entity.registryAccess(), main);
    }

    static void register() {
        UseItemCallback.EVENT.register((player, level, hand) ->
                hand == InteractionHand.OFF_HAND && blocksOffHand(player)
                        ? InteractionResultHolder.fail(player.getItemInHand(hand))
                        : InteractionResultHolder.pass(player.getItemInHand(hand)));
        UseBlockCallback.EVENT.register((player, level, hand, hit) ->
                hand == InteractionHand.OFF_HAND && blocksOffHand(player)
                        ? InteractionResult.FAIL
                        : InteractionResult.PASS);
        UseEntityCallback.EVENT.register((player, level, hand, entity, hit) ->
                hand == InteractionHand.OFF_HAND && blocksOffHand(player)
                        ? InteractionResult.FAIL
                        : InteractionResult.PASS);
    }

    /** For a shield or food that was already in use when the weapon was drawn. */
    static void stopOffHandUse(LivingEntity entity) {
        if (entity.isUsingItem()
                && entity.getUsedItemHand() == InteractionHand.OFF_HAND
                && blocksOffHand(entity)) {
            entity.stopUsingItem();
        }
    }
}
