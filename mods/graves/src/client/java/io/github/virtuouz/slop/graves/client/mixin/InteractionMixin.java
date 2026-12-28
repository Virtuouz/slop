package io.github.virtuouz.slop.graves.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.virtuouz.slop.graves.client.SeenGraves;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Interaction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Interaction.class)
abstract class InteractionMixin {
    /** The crosshair and Slop Combat's swings go through a grave. */
    @ModifyReturnValue(method = "isPickable", at = @At("RETURN"))
    private boolean slop_graves$goThrough(boolean pickable) {
        Entity self = (Entity) (Object) this;
        return pickable && !(self.level().isClientSide && SeenGraves.is(self.getId()));
    }
}
