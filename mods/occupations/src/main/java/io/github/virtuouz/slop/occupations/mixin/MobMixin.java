package io.github.virtuouz.slop.occupations.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.virtuouz.slop.core.api.mob.Mobs;
import io.github.virtuouz.slop.occupations.impl.Occupied;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A farm of mobs with an occupation is no source of good gear. */
@Mixin(Mob.class)
public abstract class MobMixin {
    @ModifyExpressionValue(
            method = "dropCustomDeathLoot",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/entity/Mob;getEquipmentDropChance(Lnet/minecraft/world/entity/EquipmentSlot;)F"))
    private float slop_occupations$limited(float chance) {
        Mob mob = (Mob) (Object) this;
        boolean limited =
                // Above 1 it was picked up, perhaps a player's own.
                chance > 0
                        && chance <= 1
                        && Occupied.of(mob).isPresent()
                        && mob.getKillCredit() instanceof Player killer
                        && !Mobs.earnsLoot(killer, mob);
        return limited ? 0 : chance;
    }
}
