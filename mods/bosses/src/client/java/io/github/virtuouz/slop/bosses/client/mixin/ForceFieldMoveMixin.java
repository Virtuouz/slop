package io.github.virtuouz.slop.bosses.client.mixin;

import io.github.virtuouz.slop.bosses.client.ForceFieldClient;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Force fields carry the player along with their own movement, so walls and steps work. */
@Mixin(Entity.class)
abstract class ForceFieldMoveMixin {
    @ModifyVariable(method = "move", at = @At("HEAD"), argsOnly = true)
    private Vec3 slop_bosses$fields(Vec3 movement, MoverType mover) {
        return mover == MoverType.SELF && (Object) this instanceof LocalPlayer player
                ? ForceFieldClient.move(player, movement)
                : movement;
    }
}
