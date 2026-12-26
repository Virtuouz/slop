package io.github.virtuouz.slop.downed.mixin;

import io.github.virtuouz.slop.downed.impl.Downs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(ServerPlayer.class)
abstract class ServerPlayerMixin {
    /** Everything that is told of the death, by the game and by other mods, gets this one. */
    @ModifyVariable(method = "die", at = @At("HEAD"), argsOnly = true)
    private DamageSource slopDowned$cause(DamageSource source) {
        return Downs.dying((ServerPlayer) (Object) this, source);
    }
}
