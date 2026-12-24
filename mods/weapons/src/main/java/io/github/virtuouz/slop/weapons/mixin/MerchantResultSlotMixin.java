package io.github.virtuouz.slop.weapons.mixin;

import io.github.virtuouz.slop.weapons.impl.Draws;
import java.util.List;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MerchantResultSlot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The draw of a bought weapon: as the trade is made. */
@Mixin(MerchantResultSlot.class)
public abstract class MerchantResultSlotMixin {
    @Inject(method = "onTake", at = @At("HEAD"))
    private void slopWeapons$draw(Player player, ItemStack stack, CallbackInfo callback) {
        Draws.taken(player, (MerchantResultSlot) (Object) this, stack, List.of());
    }
}
