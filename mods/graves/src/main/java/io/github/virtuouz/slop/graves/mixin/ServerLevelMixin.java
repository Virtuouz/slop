package io.github.virtuouz.slop.graves.mixin;

import io.github.virtuouz.slop.graves.impl.Compasses;
import io.github.virtuouz.slop.graves.impl.Deaths;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerLevel.class)
abstract class ServerLevelMixin {
    /** What a player drops at death goes into their grave instead. */
    @Inject(method = "addFreshEntity", at = @At("HEAD"), cancellable = true)
    private void slopGraves$catch(Entity entity, CallbackInfoReturnable<Boolean> info) {
        // A compass to a grave neither lies on the ground nor goes into a grave.
        if (Compasses.kept((ServerLevel) (Object) this, entity)
                || Deaths.caught((ServerLevel) (Object) this, entity)) {
            info.setReturnValue(true);
        }
    }
}
