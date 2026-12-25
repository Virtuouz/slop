package io.github.virtuouz.slop.armor.mixin;

import io.github.virtuouz.slop.armor.impl.trim.TrimConditions;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Hears what a player ate. */
@Mixin(Player.class)
public abstract class PlayerMixin {
    // At the start: afterwards the stack may be empty.
    @Inject(
            method =
                    "eat(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/food/FoodProperties;)Lnet/minecraft/world/item/ItemStack;",
            at = @At("HEAD"))
    private void slopArmor$ate(
            Level level,
            ItemStack food,
            FoodProperties properties,
            CallbackInfoReturnable<ItemStack> callback) {
        TrimConditions.ate((Player) (Object) this, food);
    }
}
