package io.github.virtuouz.slop.armor.mixin;

import io.github.virtuouz.slop.armor.impl.trim.ThirdHand;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The game counts every item that a player uses up or breaks, those of other mods too. */
@Mixin(ServerPlayer.class)
public abstract class ServerPlayerMixin {
    @Inject(method = "awardStat", at = @At("HEAD"))
    private void slopArmor$count(Stat<?> stat, int amount, CallbackInfo info) {
        ThirdHand.counted((ServerPlayer) (Object) this, stat);
    }
}
