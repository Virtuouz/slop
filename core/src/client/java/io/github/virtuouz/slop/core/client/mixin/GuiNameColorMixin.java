package io.github.virtuouz.slop.core.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.virtuouz.slop.core.api.gear.tooltip.NameColor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** The name of rolled gear above the hotbar in its color. */
@Mixin(Gui.class)
public abstract class GuiNameColorMixin {
    @Shadow private ItemStack lastToolHighlight;

    @ModifyExpressionValue(
            method = "renderSelectedItemName",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/item/ItemStack;getHoverName()Lnet/minecraft/network/chat/Component;"))
    private Component slopCore$color(Component name) {
        var level = Minecraft.getInstance().level;
        return level == null ? name : NameColor.of(name, lastToolHighlight, level.registryAccess());
    }
}
