package io.github.virtuouz.slop.armor.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.virtuouz.slop.armor.client.TrimCompass;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.CompassItemPropertyFunction;
import net.minecraft.client.renderer.item.CompassItemPropertyFunction.CompassTarget;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A trim can give the compass another target. */
@Mixin(CompassItemPropertyFunction.class)
public abstract class CompassItemPropertyFunctionMixin {
    @WrapOperation(
            method = "getCompassRotation",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/renderer/item/CompassItemPropertyFunction$CompassTarget;getPos(Lnet/minecraft/client/multiplayer/ClientLevel;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/Entity;)Lnet/minecraft/core/GlobalPos;"))
    private GlobalPos slopArmor$guide(
            CompassTarget compass,
            ClientLevel level,
            ItemStack stack,
            Entity holder,
            Operation<GlobalPos> original) {
        return TrimCompass.guides(stack, holder)
                ? TrimCompass.target()
                : original.call(compass, level, stack, holder);
    }
}
