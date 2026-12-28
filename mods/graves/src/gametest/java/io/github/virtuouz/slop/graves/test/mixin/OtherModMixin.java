package io.github.virtuouz.slop.graves.test.mixin;

import io.github.virtuouz.slop.graves.test.Hook;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Another mod with slots of its own that drop, and with an item that stays with its owner. */
@Mixin(Player.class)
abstract class OtherModMixin {
    @Inject(method = "dropEquipment", at = @At("HEAD"))
    private void slopGravesTest$drop(CallbackInfo info) {
        Player player = (Player) (Object) this;
        if (player instanceof ServerPlayer server) {
            Hook.PLACE.drop(server);
        }
        if (player.getTags().contains("slop_graves_test")) {
            player.spawnAtLocation(new ItemStack(Items.TOTEM_OF_UNDYING));
            player.getInventory()
                    .clearOrCountMatchingItems(
                            stack -> stack.is(Items.NETHER_STAR),
                            -1,
                            player.inventoryMenu.getCraftSlots());
        }
    }
}
