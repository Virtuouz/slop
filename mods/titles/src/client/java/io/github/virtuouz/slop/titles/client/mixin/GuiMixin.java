package io.github.virtuouz.slop.titles.client.mixin;

import io.github.virtuouz.slop.titles.client.draw.CardPainter;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Cards lie where the game's titles do: under the chat, the player list and the subtitles. */
@Mixin(Gui.class)
public abstract class GuiMixin {
    @Inject(method = "renderTitle", at = @At("HEAD"))
    private void slop_titles$cards(GuiGraphics graphics, DeltaTracker delta, CallbackInfo ci) {
        CardPainter.draw(graphics);
    }
}
