package io.github.virtuouz.slop.armor.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.virtuouz.slop.armor.impl.shell.Lining;
import io.github.virtuouz.slop.armor.impl.shell.Linings;
import io.github.virtuouz.slop.armor.impl.trim.TrimConditions;
import io.github.virtuouz.slop.armor.impl.trim.WaterBorn;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Where linings, sets and trims hear of or change what a player does. */
@Mixin(Player.class)
public abstract class PlayerMixin {
    @ModifyReturnValue(method = "canEat", at = @At("RETURN"))
    private boolean slopArmor$canEat(boolean can) {
        return can || Linings.amount((Player) (Object) this, Lining.Does.STORE_FOOD) > 0;
    }

    @Inject(
            method =
                    "eat(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/food/FoodProperties;)Lnet/minecraft/world/item/ItemStack;",
            at = @At("HEAD"))
    private void slopArmor$eat(
            Level level,
            ItemStack stack,
            FoodProperties food,
            CallbackInfoReturnable<ItemStack> callback) {
        // At the start: afterwards the stack may be empty.
        TrimConditions.ate((Player) (Object) this, stack);
        Linings.eat((Player) (Object) this, food);
    }

    @ModifyReturnValue(method = "getDestroySpeed", at = @At("RETURN"))
    private float slopArmor$mine(float speed) {
        Player player = (Player) (Object) this;
        return Linings.isNight(player.level())
                ? speed * (1 + (float) Linings.amount(player, Lining.Does.NIGHT_WORK))
                : speed;
    }

    @ModifyReturnValue(method = "getBlockSpeedFactor", at = @At("RETURN"))
    private float slopArmor$walk(float speed) {
        return (float) Linings.freed((Player) (Object) this, speed);
    }

    @Inject(method = "travel", at = @At("HEAD"))
    private void slopArmor$travel(Vec3 input, CallbackInfo callback) {
        Linings.move((Player) (Object) this);
    }

    // Swimmers go up and down by where they look.
    @ModifyExpressionValue(
            method = "travel",
            at = @At(value = "CONSTANT", args = "doubleValue=0.085"))
    private double slopArmor$dive(double pull) {
        return WaterBorn.pull((Player) (Object) this, pull);
    }

    @ModifyExpressionValue(
            method = "travel",
            at = @At(value = "CONSTANT", args = "doubleValue=0.06"))
    private double slopArmor$rise(double pull) {
        return WaterBorn.pull((Player) (Object) this, pull);
    }
}
