package io.github.virtuouz.slop.testbed.mixin;

import io.github.virtuouz.slop.testbed.Film;
import io.github.virtuouz.slop.testbed.Stage;
import net.minecraft.client.Camera;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Puts the camera where the film wants it. */
@Mixin(Camera.class)
abstract class FilmCameraMixin {
    @Shadow
    protected abstract void setRotation(float yaw, float pitch);

    @Shadow
    protected abstract void setPosition(double x, double y, double z);

    @Inject(method = "setup", at = @At("TAIL"))
    private void slop_testbed$place(CallbackInfo info) {
        Film.View view = Film.view();
        if (view != null) {
            Vec3 way = view.at().subtract(view.eye());
            setRotation(
                    (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90,
                    (float) -(Mth.atan2(way.y, way.horizontalDistance()) * Mth.RAD_TO_DEG));
            if (Stage.busy()) ((Camera) (Object) this).rotation().rotateZ(Stage.roll());
            setPosition(view.eye().x, view.eye().y, view.eye().z);
        }
    }
}
