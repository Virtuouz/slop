package io.github.virtuouz.slop.magic.client.mixin;

import io.github.virtuouz.slop.magic.client.Tracer;
import net.minecraft.client.MouseHandler;
import net.minecraft.util.SmoothDouble;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** While a sigil is traced, the mouse moves the pen and the view stands still. */
@Mixin(MouseHandler.class)
abstract class MouseHandlerMixin {
    @Shadow private double xpos;
    @Shadow private double ypos;
    @Shadow private boolean ignoreFirstMove;
    @Shadow private double accumulatedDX;
    @Shadow private double accumulatedDY;
    @Shadow @Final private SmoothDouble smoothTurnX;
    @Shadow @Final private SmoothDouble smoothTurnY;

    // Every movement by itself, not their sum in each frame: corners stay corners in a slow game.
    @Inject(method = "onMove", at = @At("HEAD"))
    private void slop_magic$draw(long window, double x, double y, CallbackInfo info) {
        if (!ignoreFirstMove) {
            Tracer.moved(x - xpos, y - ypos);
        }
    }

    @Inject(method = "turnPlayer", at = @At("HEAD"), cancellable = true)
    private void slop_magic$holdTheView(double time, CallbackInfo info) {
        double share = Tracer.viewShare() * io.github.virtuouz.slop.magic.client.TrialView.turn();
        if (share >= 1) {
            return;
        }
        // What the smooth camera still had to catch up on would come out later.
        smoothTurnX.reset();
        smoothTurnY.reset();
        if (share <= 0) {
            info.cancel();
            return;
        }
        accumulatedDX *= share;
        accumulatedDY *= share;
    }
}
