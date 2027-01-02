package io.github.virtuouz.slop.combat.mixin;

import io.github.virtuouz.slop.combat.impl.move.hit.MobMovement;
import java.util.function.Consumer;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundMoveEntityPacket;
import net.minecraft.network.protocol.game.VecDeltaCodec;
import net.minecraft.server.level.ServerEntity;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerEntity.class)
abstract class MobMovementMixin {
    @Shadow @Final private Entity entity;
    @Shadow @Final private VecDeltaCodec positionCodec;
    @Shadow @Final private Consumer<Packet<?>> broadcast;

    @Inject(method = "sendChanges", at = @At("TAIL"))
    private void slop_combat$trackBlow(CallbackInfo ci) {
        var step = MobMovement.pending(entity);
        if (step != null) step.afterTravel(positionCodec.getBase(), this::slop_combat$sendMovement);
    }

    @Unique
    private boolean slop_combat$sendMovement() {
        var position = entity.trackingPosition();
        long dx = positionCodec.encodeX(position);
        long dy = positionCodec.encodeY(position);
        long dz = positionCodec.encodeZ(position);
        // The normal tracker still owns teleports, velocity and its update interval.
        if ((dx | dy | dz) == 0 || dx != (short) dx || dy != (short) dy || dz != (short) dz)
            return false;
        broadcast.accept(
                new ClientboundMoveEntityPacket.Pos(
                        entity.getId(), (short) dx, (short) dy, (short) dz, entity.onGround()));
        positionCodec.setBase(position);
        return true;
    }
}
