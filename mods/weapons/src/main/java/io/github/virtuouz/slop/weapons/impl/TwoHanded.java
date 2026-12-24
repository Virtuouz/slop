package io.github.virtuouz.slop.weapons.impl;

import io.github.virtuouz.slop.weapons.impl.data.WeaponRegistries;
import io.github.virtuouz.slop.weapons.impl.data.WeaponType;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/**
 * While a two-handed weapon is in the main hand, the off hand does nothing: no shield, food, blocks
 * or totem. The item stays where it is.
 */
public final class TwoHanded {
    private TwoHanded() {}

    public static boolean blocksOffHand(LivingEntity entity) {
        ItemStack main = entity.getMainHandItem();
        return main.getItem() instanceof WeaponItem weapon
                && !Weapons.oneHanded(entity.registryAccess(), main)
                && WeaponRegistries.typeOf(entity.registryAccess(), weapon)
                        .map(WeaponType::twoHanded)
                        .orElse(false);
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
