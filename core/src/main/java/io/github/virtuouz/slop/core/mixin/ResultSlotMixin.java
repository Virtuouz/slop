package io.github.virtuouz.slop.core.mixin;

import io.github.virtuouz.slop.core.impl.gear.GearDraws;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The draw of a crafted item: as it is taken, while the grid still holds what made it. */
@Mixin(ResultSlot.class)
public abstract class ResultSlotMixin {
    @Shadow @Final private CraftingContainer craftSlots;

    @Inject(method = "onTake", at = @At("HEAD"))
    private void slopCore$draw(Player player, ItemStack stack, CallbackInfo callback) {
        GearDraws.taken(player, (ResultSlot) (Object) this, stack, craftSlots.getItems());
    }
}
