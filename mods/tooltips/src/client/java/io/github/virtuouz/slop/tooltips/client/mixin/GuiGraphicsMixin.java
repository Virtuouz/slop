package io.github.virtuouz.slop.tooltips.client.mixin;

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
}
