package io.github.virtuouz.slop.weapons.mixin;

import io.github.virtuouz.slop.weapons.impl.WeaponItem;
import io.github.virtuouz.slop.weapons.impl.Weapons;
import java.util.function.Consumer;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Wear stops at 0 durability, so a weapon is never gone. */
@Mixin(ItemStack.class)
public abstract class ItemStackMixin {
    @Inject(
            method =
                    "hurtAndBreak(ILnet/minecraft/server/level/ServerLevel;Lnet/minecraft/server/level/ServerPlayer;Ljava/util/function/Consumer;)V",
            at = @At("HEAD"),
            cancellable = true)
    private void slopWeapons$keep(
            int amount,
            ServerLevel level,
            ServerPlayer player,
            Consumer<Item> onBreak,
            CallbackInfo callback) {
        ItemStack stack = (ItemStack) (Object) this;
        if (!(stack.getItem() instanceof WeaponItem) || !stack.isDamageableItem()) {
            return;
        }
        callback.cancel();
        if (player != null && player.hasInfiniteMaterials()) {
            return;
        }
        int damage = Math.min(stack.getDamageValue() + amount, stack.getMaxDamage());
        if (player != null) {
            CriteriaTriggers.ITEM_DURABILITY_CHANGED.trigger(player, stack, damage);
        }
        stack.setDamageValue(damage);
        if (Weapons.isBroken(stack)) {
            Weapons.refresh(stack, level.registryAccess());
        }
    }
}
