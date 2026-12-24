package io.github.virtuouz.slop.bosses.mixin;

import io.github.virtuouz.slop.bosses.field.ForceFields;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A blast or wind charge throws a player farther than walking, which force fields allow for. */
@Mixin(ServerPlayer.class)
abstract class ForceFieldExplosionMixin {
    @Inject(method = "onExplosionHit", at = @At("HEAD"))
    private void slop_bosses$thrown(Entity source, CallbackInfo info) {
        ForceFields.thrown((ServerPlayer) (Object) this);
    }
}
