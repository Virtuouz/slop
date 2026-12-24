package io.github.virtuouz.slop.mobaffixes.mixin;

import io.github.virtuouz.slop.mobaffixes.behavior.Aggro;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.enchantment.EnchantedItemInUse;
import net.minecraft.world.item.enchantment.effects.Ignite;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Fire Aspect sets the mob alight after the hit, and the burning doesn't say who did. */
@Mixin(Ignite.class)
abstract class AggroIgniteMixin {
    @Inject(method = "apply", at = @At("TAIL"))
    private void slop_mob_affixes$rememberWhoLit(
            ServerLevel level,
            int enchantmentLevel,
            EnchantedItemInUse item,
            Entity entity,
            Vec3 pos,
            CallbackInfo info) {
        if (entity instanceof Mob mob) {
            Aggro.lit(mob, item.owner());
        }
    }
}
