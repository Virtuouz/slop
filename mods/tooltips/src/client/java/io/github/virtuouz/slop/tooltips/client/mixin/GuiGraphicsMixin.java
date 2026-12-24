package io.github.virtuouz.slop.tooltips.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.virtuouz.slop.tooltips.client.Tooltips;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Every vanilla tooltip, whatever screen asks for it, is drawn by this one method. */
@Mixin(GuiGraphics.class)
public abstract class GuiGraphicsMixin {
    @Shadow
    public abstract int guiWidth();

    @Shadow
    public abstract int guiHeight();

    @ModifyVariable(method = "renderTooltipInternal", at = @At("HEAD"), argsOnly = true)
    private List<ClientTooltipComponent> slop_tooltips$arrange(
            List<ClientTooltipComponent> parts, Font font) {
        return Tooltips.arrange(font, parts, guiWidth(), guiHeight());
    }

    @ModifyVariable(method = "renderTooltipInternal", at = @At("HEAD"), argsOnly = true)
    private ClientTooltipPositioner slop_tooltips$place(ClientTooltipPositioner positioner) {
        return Tooltips.place(positioner);
    }

    // Vanilla draws its background through this. A style replaces it.
    @WrapOperation(
            method = "renderTooltipInternal",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/gui/GuiGraphics;drawManaged(Ljava/lang/Runnable;)V"))
    private void slop_tooltips$background(
            GuiGraphics graphics, Runnable background, Operation<Void> vanilla) {
        Runnable styled = Tooltips.background(graphics);
        vanilla.call(graphics, styled == null ? background : styled);
    }
}
