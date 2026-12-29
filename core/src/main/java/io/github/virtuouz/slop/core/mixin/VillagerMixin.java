package io.github.virtuouz.slop.core.mixin;

import io.github.virtuouz.slop.core.impl.unique.UniqueDrops;
import net.minecraft.world.entity.npc.Villager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Villager.class)
public abstract class VillagerMixin {
    @Inject(method = "updateTrades", at = @At("TAIL"))
    private void slopCore$unique(CallbackInfo callback) {
        UniqueDrops.trades((Villager) (Object) this);
    }
}
