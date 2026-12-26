package io.github.virtuouz.slop.downed.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.virtuouz.slop.core.api.combat.Downed;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Player.class)
abstract class PlayerMixin {
    /** The game's own crawling, as under a low ceiling. */
    @Inject(method = "updatePlayerPose", at = @At("HEAD"), cancellable = true)
    private void slopDowned$crawl(CallbackInfo info) {
        Player self = (Player) (Object) this;
        if (Downed.is(self)) {
            self.setPose(Pose.SWIMMING);
            info.cancel();
        }
    }

    @Inject(method = "jumpFromGround", at = @At("HEAD"), cancellable = true)
    private void slopDowned$noJump(CallbackInfo info) {
        if (Downed.is((Player) (Object) this)) {
            info.cancel();
        }
    }

    /** It would use up food for healing that doesn't happen. */
    @WrapOperation(
            method = "tick",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/food/FoodData;tick(Lnet/minecraft/world/entity/player/Player;)V"))
    private void slopDowned$noHunger(FoodData food, Player player, Operation<Void> original) {
        if (!Downed.is(player)) {
            original.call(food, player);
        }
    }
}
