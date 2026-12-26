package io.github.virtuouz.slop.armor.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.virtuouz.slop.armor.client.SensedMobs;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** What is only sensed has another color than what really glows. */
@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {
    @WrapOperation(
            method = "renderLevel",
            at =
                    @At(
                            value = "INVOKE",
                            target = "Lnet/minecraft/world/entity/Entity;getTeamColor()I"),
            // Without it they are only outlined in white, should a renderer mod draw them its way.
            require = 0)
    private int slopArmor$sensed(Entity entity, Operation<Integer> original) {
        return SensedMobs.has(entity) && !entity.isCurrentlyGlowing()
                ? SensedMobs.color(entity)
                : original.call(entity);
    }
}
