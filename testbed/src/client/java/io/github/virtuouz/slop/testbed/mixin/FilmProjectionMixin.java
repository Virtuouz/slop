package io.github.virtuouz.slop.testbed.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.virtuouz.slop.testbed.Film;
import io.github.virtuouz.slop.testbed.Stage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Leave culling in perspective. Its camera cube must fit as the frustum backs away. */
@Mixin(GameRenderer.class)
abstract class FilmProjectionMixin {
    @ModifyExpressionValue(
            method = "renderLevel",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/renderer/GameRenderer;getFov(Lnet/minecraft/client/Camera;FZ)D"))
    private double stageFov(double value) {
        return Stage.busy() ? Stage.fov() : value;
    }

    @ModifyExpressionValue(
            method = "renderLevel",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/renderer/GameRenderer;getProjectionMatrix(D)Lorg/joml/Matrix4f;",
                            ordinal = 0))
    private Matrix4f slop_testbed$ortho(Matrix4f projection) {
        float height = Film.orthoHeight();
        if (height <= 0 || Film.view() == null) return projection;
        var window = Minecraft.getInstance().getWindow();
        float width = height * window.getWidth() / window.getHeight();
        return new Matrix4f().setOrthoSymmetric(width, height, .05f, 128);
    }
}
