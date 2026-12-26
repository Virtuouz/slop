package io.github.virtuouz.slop.armor.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.virtuouz.slop.armor.impl.trim.SculkKin;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.SculkShriekerBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Shriekers don't cry over those they take for sculk, nor over what those throw or ride. */
@Mixin(SculkShriekerBlockEntity.class)
public abstract class SculkShriekerBlockEntityMixin {
    @ModifyReturnValue(method = "tryGetPlayer", at = @At("RETURN"))
    private static ServerPlayer slopArmor$kin(ServerPlayer player) {
        return player != null && SculkKin.isKin(player) ? null : player;
    }
}
