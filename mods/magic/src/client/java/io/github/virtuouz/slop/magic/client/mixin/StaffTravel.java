package io.github.virtuouz.slop.magic.client.mixin;

import io.github.virtuouz.slop.magic.client.StaffView;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Player.class)
abstract class StaffTravel {
    @Inject(method = "travel", at = @At("TAIL"))
    private void slop_magic$push(Vec3 input, CallbackInfo ci) {
        if ((Object) this instanceof LocalPlayer player) StaffView.slide(player);
    }
}
