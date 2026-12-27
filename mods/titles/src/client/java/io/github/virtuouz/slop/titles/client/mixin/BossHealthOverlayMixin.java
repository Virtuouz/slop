package io.github.virtuouz.slop.titles.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.virtuouz.slop.titles.client.draw.Bars;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.BossHealthOverlay;
import net.minecraft.client.gui.components.LerpingBossEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.BossEvent;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Takes over single bars and leaves the rest of the drawing, and what other mods add, alone. */
@Mixin(BossHealthOverlay.class)
public abstract class BossHealthOverlayMixin {
    private static final String DRAW_BAR =
            "Lnet/minecraft/client/gui/components/BossHealthOverlay;drawBar(Lnet/minecraft/client/gui/GuiGraphics;IILnet/minecraft/world/BossEvent;)V";

    @Shadow @Final Map<UUID, LerpingBossEvent> events;

    @Inject(method = "render", at = @At("HEAD"))
    private void slop_titles$begin(GuiGraphics graphics, CallbackInfo ci) {
        Bars.begin(graphics, events.values());
    }

    @WrapOperation(method = "render", at = @At(value = "INVOKE", target = DRAW_BAR))
    private void slop_titles$bar(
            BossHealthOverlay overlay,
            GuiGraphics graphics,
            int x,
            int y,
            BossEvent event,
            Operation<Void> usual) {
        if (Bars.isStyled(event.getId())) {
            Bars.draw(graphics, event);
        } else {
            usual.call(overlay, graphics, x, y + Bars.shift(event, y), event);
        }
    }

    @WrapOperation(
            method = "render",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/gui/GuiGraphics;drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;III)I"))
    private int slop_titles$name(
            GuiGraphics graphics,
            Font font,
            Component name,
            int x,
            int y,
            int color,
            Operation<Integer> usual,
            @Local LerpingBossEvent event) {
        if (Bars.isStyled(event.getId())) {
            return 0;
        }
        return usual.call(graphics, font, name, x, y + Bars.shift(event, y + 9), color);
    }

    /** The game stops after a third of the screen, counted in its own bars. */
    @ModifyExpressionValue(
            method = "render",
            at =
                    @At(
                            value = "INVOKE",
                            target = "Lnet/minecraft/client/gui/GuiGraphics;guiHeight()I"))
    private int slop_titles$all(int height) {
        return Bars.heightFor(height);
    }
}
