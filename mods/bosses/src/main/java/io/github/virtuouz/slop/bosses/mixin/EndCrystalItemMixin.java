package io.github.virtuouz.slop.bosses.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.virtuouz.slop.bosses.celophane.CelophaneBattle;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.EndCrystalItem;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.dimension.end.EndDragonFight;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** No dragon is summoned while Celophane fights or part of the island is missing. */
@Mixin(EndCrystalItem.class)
abstract class EndCrystalItemMixin {
    // As far from the middle as the exit portal reaches.
    private static final int PORTAL = 4;

    /** On the exit portal a crystal is only good for that, so the player keeps it. */
    @Inject(method = "useOn", at = @At("HEAD"), cancellable = true)
    private void slopBosses$keep(
            UseOnContext context, CallbackInfoReturnable<InteractionResult> info) {
        BlockPos pos = context.getClickedPos();
        if (context.getLevel() instanceof ServerLevel level
                && Math.abs(pos.getX()) <= PORTAL
                && Math.abs(pos.getZ()) <= PORTAL
                && level.getBlockState(pos).is(Blocks.BEDROCK)
                && CelophaneBattle.blocksDragon(level)) {
            if (context.getPlayer() instanceof ServerPlayer player) {
                CelophaneBattle.say(player, "dragon");
            }
            info.setReturnValue(InteractionResult.FAIL);
        }
    }

    /** With crystals from before on the portal, one placed anywhere else would do it. */
    @WrapOperation(
            method = "useOn",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/level/dimension/end/EndDragonFight;tryRespawn()V"))
    private void slopBosses$noDragon(
            EndDragonFight fight, Operation<Void> original, UseOnContext context) {
        if (!(context.getLevel() instanceof ServerLevel level
                && CelophaneBattle.blocksDragon(level))) {
            original.call(fight);
        }
    }
}
