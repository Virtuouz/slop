package io.github.virtuouz.slop.events.mixin;

import io.github.virtuouz.slop.events.EventMob;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.RelativeMovement;
import net.minecraft.world.level.portal.DimensionTransition;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
abstract class EntityMixin implements EventMob {
    @Unique private UUID slopEvents$run;

    @Override
    public UUID slopEvents$owner() {
        return slopEvents$run;
    }

    @Override
    public void slopEvents$own(UUID run) {
        slopEvents$run = run;
    }

    // Leave shouldBeSaved alone. The chunk manager also uses it to decide what to unload.
    @Inject(method = "saveAsPassenger", at = @At("HEAD"), cancellable = true)
    private void slopEvents$temporary(CompoundTag tag, CallbackInfoReturnable<Boolean> result) {
        if (slopEvents$run != null) result.setReturnValue(false);
    }

    @Inject(method = "canUsePortal", at = @At("HEAD"), cancellable = true)
    private void slopEvents$stay(boolean passengers, CallbackInfoReturnable<Boolean> result) {
        if (slopEvents$run != null) result.setReturnValue(false);
    }

    // Both ways of changing level copy a mob into an independent entity.
    @Inject(method = "changeDimension", at = @At("HEAD"), cancellable = true)
    private void slopEvents$noCopy(
            DimensionTransition transition, CallbackInfoReturnable<Entity> result) {
        if (slopEvents$run != null) result.setReturnValue(null);
    }

    @Inject(
            method = "teleportTo(Lnet/minecraft/server/level/ServerLevel;DDDLjava/util/Set;FF)Z",
            at = @At("HEAD"),
            cancellable = true)
    private void slopEvents$noTransfer(
            ServerLevel level,
            double x,
            double y,
            double z,
            Set<RelativeMovement> relative,
            float yaw,
            float pitch,
            CallbackInfoReturnable<Boolean> result) {
        if (slopEvents$run != null && level != ((Entity) (Object) this).level())
            result.setReturnValue(false);
    }

    @Inject(
            method = "startRiding(Lnet/minecraft/world/entity/Entity;Z)Z",
            at = @At("HEAD"),
            cancellable = true)
    private void slopEvents$noPassengers(
            Entity vehicle, boolean force, CallbackInfoReturnable<Boolean> result) {
        if (slopEvents$run != null || ((EventMob) vehicle).slopEvents$owner() != null)
            result.setReturnValue(false);
    }
}
