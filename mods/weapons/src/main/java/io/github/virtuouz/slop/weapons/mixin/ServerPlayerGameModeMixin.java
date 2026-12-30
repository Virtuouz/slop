package io.github.virtuouz.slop.weapons.mixin;

import io.github.virtuouz.slop.core.api.combat.CombatOnly;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayerGameMode.class)
public abstract class ServerPlayerGameModeMixin {
    @Shadow @Final protected ServerPlayer player;
    @Shadow private boolean isDestroyingBlock;
    @Shadow private BlockPos destroyPos;
    @Shadow private boolean hasDelayedDestroy;
    @Shadow private BlockPos delayedDestroyPos;
    @Shadow private int lastSentState;

    // Even a failed break can trigger a block's attack or an enchantment.
    @Inject(method = "handleBlockBreakAction", at = @At("HEAD"), cancellable = true)
    private void slopWeapons$noMining(CallbackInfo callback) {
        if (player.getMainHandItem().getItem() instanceof CombatOnly) {
            slopWeapons$stopMining();
            callback.cancel();
        }
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void slopWeapons$onEquip(CallbackInfo callback) {
        if ((isDestroyingBlock || hasDelayedDestroy)
                && player.getMainHandItem().getItem() instanceof CombatOnly) {
            slopWeapons$stopMining();
        }
    }

    @Unique
    private void slopWeapons$stopMining() {
        if (isDestroyingBlock) {
            player.level().destroyBlockProgress(player.getId(), destroyPos, -1);
            isDestroyingBlock = false;
        }
        if (hasDelayedDestroy) {
            player.level().destroyBlockProgress(player.getId(), delayedDestroyPos, -1);
            hasDelayedDestroy = false;
        }
        // A late STOP checks the position even when no break is active.
        destroyPos = new BlockPos(0, player.level().getMinBuildHeight() - 1, 0);
        lastSentState = -1;
    }
}
