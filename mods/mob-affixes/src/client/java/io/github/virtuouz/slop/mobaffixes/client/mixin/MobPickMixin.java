package io.github.virtuouz.slop.mobaffixes.client.mixin;

import io.github.virtuouz.slop.mobaffixes.client.VisibleBosses;
import io.github.virtuouz.slop.mobaffixes.mob.SpawnEggs;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Picking a tiered mob with the middle button gives our egg of its tier. */
@Mixin(Mob.class)
abstract class MobPickMixin {
    @Inject(method = "getPickResult", at = @At("HEAD"), cancellable = true)
    private void slop_mob_affixes$pickEgg(CallbackInfoReturnable<ItemStack> result) {
        Mob mob = (Mob) (Object) this;
        if (mob.level().isClientSide() && SpawnEggs.family(mob.getType()).isPresent()) {
            VisibleBosses.tier(mob)
                    .ifPresent(tier -> result.setReturnValue(SpawnEggs.stack(mob.getType(), tier)));
        }
    }
}
