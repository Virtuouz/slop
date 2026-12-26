package io.github.virtuouz.slop.bosses.calling.mixin;

import io.github.virtuouz.slop.bosses.calling.CallingItem;
import io.github.virtuouz.slop.bosses.calling.Callings;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** What calls a boss comes back when it falls out of the world. */
@Mixin(Entity.class)
abstract class FallenItemMixin {
    // The entity goes as always, and the boss's own memory lays another one down. If that can't be,
    // it stays where it is, below the world.
    @Inject(method = "onBelowWorld", at = @At("HEAD"), cancellable = true)
    private void slop$comeBack(CallbackInfo info) {
        if ((Object) this instanceof ItemEntity item
                && item.isAlive()
                && !item.level().isClientSide
                && item.getItem().getItem() instanceof CallingItem
                && !Callings.fellOut(item)) {
            item.setNoGravity(true);
            info.cancel();
        }
    }
}
