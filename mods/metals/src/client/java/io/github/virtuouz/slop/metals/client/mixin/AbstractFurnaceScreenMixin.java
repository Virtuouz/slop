package io.github.virtuouz.slop.metals.client.mixin;

import io.github.virtuouz.slop.metals.client.HeatHint;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.AbstractFurnaceScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractFurnaceMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractFurnaceScreen.class)
abstract class AbstractFurnaceScreenMixin<T extends AbstractFurnaceMenu>
        extends AbstractContainerScreen<T> {
    @Unique private final HeatHint slop_metals$hint = new HeatHint();

    private AbstractFurnaceScreenMixin(T menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Inject(method = "containerTick", at = @At("TAIL"))
    private void slop_metals$look(CallbackInfo info) {
        slop_metals$hint.tick(menu, minecraft.level);
    }

    @Inject(method = "renderBg", at = @At("TAIL"))
    private void slop_metals$say(
            GuiGraphics graphics, float partial, int mouseX, int mouseY, CallbackInfo info) {
        slop_metals$hint.draw(graphics, font, leftPos, topPos);
    }
}
