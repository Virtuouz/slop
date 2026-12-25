package io.github.virtuouz.slop.armor.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.virtuouz.slop.armor.impl.trim.PiglinFriend;
import java.util.List;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.monster.piglin.PiglinAi;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Piglins and those whose trim makes them a friend. */
@Mixin(PiglinAi.class)
public abstract class PiglinAiMixin {
    @ModifyReturnValue(method = "isWearingGold", at = @At("RETURN"))
    private static boolean slopArmor$friend(boolean gold, LivingEntity entity) {
        return gold || PiglinFriend.isFriend(entity);
    }

    /** They don't mind an opened chest or mined gold either. */
    @Inject(method = "angerNearbyPiglins", at = @At("HEAD"), cancellable = true)
    private static void slopArmor$calm(Player player, boolean seen, CallbackInfo callback) {
        if (PiglinFriend.isFriend(player)) {
            callback.cancel();
        }
    }

    @Inject(method = "pickUpItem", at = @At("HEAD"))
    private static void slopArmor$thrown(Piglin piglin, ItemEntity item, CallbackInfo callback) {
        PiglinFriend.gave(piglin, item.getOwner());
    }

    @Inject(method = "mobInteract", at = @At("RETURN"))
    private static void slopArmor$given(
            Piglin piglin,
            Player player,
            InteractionHand hand,
            CallbackInfoReturnable<InteractionResult> callback) {
        if (callback.getReturnValue().consumesAction()) {
            PiglinFriend.gave(piglin, player);
        }
    }

    @WrapMethod(method = "getBarterResponseItems")
    private static List<ItemStack> slopArmor$pay(
            Piglin piglin, Operation<List<ItemStack>> original) {
        return PiglinFriend.pay(piglin, () -> original.call(piglin));
    }
}
