package io.github.virtuouz.slop.downed.mixin;

import io.github.virtuouz.slop.core.api.combat.Downed;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
abstract class EntityMixin {
    @Inject(
            method = "startRiding(Lnet/minecraft/world/entity/Entity;Z)Z",
            at = @At("HEAD"),
            cancellable = true)
    private void slopDowned$noRiding(
            Entity vehicle, boolean force, CallbackInfoReturnable<Boolean> info) {
        Entity self = (Entity) (Object) this;
        // A player's game does what the server says.
        if (!self.level().isClientSide && Downed.is(self)) {
            info.setReturnValue(false);
        }
    }
}
