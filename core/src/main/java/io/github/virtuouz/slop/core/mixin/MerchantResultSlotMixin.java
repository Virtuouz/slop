package io.github.virtuouz.slop.core.mixin;

import io.github.virtuouz.slop.core.impl.gear.GearDraws;
import java.util.List;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MerchantResultSlot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The draw of a bought item: as the trade is made. */
@Mixin(MerchantResultSlot.class)
public abstract class MerchantResultSlotMixin {
    @Inject(method = "onTake", at = @At("HEAD"))
    private void slopCore$draw(Player player, ItemStack stack, CallbackInfo callback) {
        GearDraws.taken(player, (MerchantResultSlot) (Object) this, stack, List.of());
    }
}
