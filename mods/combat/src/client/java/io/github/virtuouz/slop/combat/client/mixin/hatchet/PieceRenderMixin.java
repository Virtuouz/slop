package io.github.virtuouz.slop.combat.client.mixin.hatchet;

import io.github.virtuouz.slop.combat.impl.weapon.hatchet.PiecePath;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.world.entity.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

@Mixin(LevelRenderer.class)
abstract class PieceRenderMixin {
    @ModifyArgs(
            method = "renderEntity",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/renderer/entity/EntityRenderDispatcher;render(Lnet/minecraft/world/entity/Entity;DDDFFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V"))
    private void slop_combat$piece(Args args) {
        Entity entity = args.get(0);
        if (entity instanceof Mob mob && PiecePath.checked(mob)) PiecePath.interrupt(mob);
        var path = entity.getAttached(PiecePath.PATH);
        if (path == null) return;
        float partial = args.get(5);
        var center = path.at(entity.level().getGameTime() + (double) partial);
        var v =
                center.add(0, -path.pivot(), 0)
                        .subtract(
                                new net.minecraft.world.phys.Vec3(
                                                entity.xOld, entity.yOld, entity.zOld)
                                        .lerp(entity.position(), partial));
        args.set(1, (double) args.get(1) + v.x);
        args.set(2, (double) args.get(2) + v.y);
        args.set(3, (double) args.get(3) + v.z);
    }
}
