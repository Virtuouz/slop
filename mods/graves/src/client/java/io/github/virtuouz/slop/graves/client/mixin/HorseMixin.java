package io.github.virtuouz.slop.graves.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.virtuouz.slop.graves.client.SeenSorrows;
import io.github.virtuouz.slop.graves.impl.Sorrow;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.animal.horse.Horse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Horse.class)
abstract class HorseMixin {
    /** The crosshair finds all of Sorrow, as large as the server has it. */
    @ModifyReturnValue(method = "getDefaultDimensions", at = @At("RETURN"))
    private EntityDimensions slop_graves$asLargeAsSorrow(EntityDimensions size) {
        Horse self = (Horse) (Object) this;
        return self.level().isClientSide && SeenSorrows.is(self) ? Sorrow.SIZE : size;
    }
}
