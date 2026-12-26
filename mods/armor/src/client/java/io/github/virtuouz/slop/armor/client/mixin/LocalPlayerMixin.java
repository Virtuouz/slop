package io.github.virtuouz.slop.armor.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.virtuouz.slop.armor.client.gem.GemControls;
import io.github.virtuouz.slop.armor.impl.trim.UseWalk;
import io.github.virtuouz.slop.armor.impl.trim.WaterBorn;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The keys of gems, how fast the player walks while using an item, and sight under water. */
@Mixin(LocalPlayer.class)
public abstract class LocalPlayerMixin {
    // Once to the side and once forward.
    @ModifyExpressionValue(
            method = "aiStep",
            at = @At(value = "CONSTANT", args = "floatValue=0.2"),
            require = 2)
    private float slopArmor$walk(float usual) {
        LocalPlayer player = (LocalPlayer) (Object) this;
        float speed = UseWalk.speed(player, usual);
        if (speed > usual && player.isSprinting()) {
            // Who starts to use something in a run would run on.
            player.setSprinting(false);
        }
        return speed;
    }

    @Inject(
            method = "aiStep",
            at =
                    @At(
                            value = "INVOKE",
                            target = "Lnet/minecraft/client/player/Input;tick(ZF)V",
                            shift = At.Shift.AFTER))
    private void slopArmor$gemKeys(CallbackInfo info) {
        GemControls.read((LocalPlayer) (Object) this);
    }

    /** Eyes that need no time to get used to the water. */
    @ModifyReturnValue(method = "getWaterVision", at = @At("RETURN"))
    private float slopArmor$clear(float vision) {
        LocalPlayer player = (LocalPlayer) (Object) this;
        return player.isUnderWater() && WaterBorn.seesClearly(player) ? 1 : vision;
    }
}
