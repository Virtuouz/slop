package io.github.virtuouz.slop.mobaffixes.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.virtuouz.slop.mobaffixes.body.Bodies;
import java.util.List;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Sweeping blows and bodies of parts. */
@Mixin(Player.class)
abstract class PlayerMixin {
    @WrapOperation(
            method = "attack",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/level/Level;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;)Ljava/util/List;"))
    private List<LivingEntity> slop_mob_affixes$sweepParts(
            Level level,
            Class<LivingEntity> type,
            AABB around,
            Operation<List<LivingEntity>> original) {
        AABB area = Bodies.sweepFrom(around);
        return Bodies.withOwners(type, level, area, original.call(level, type, area));
    }

    @WrapOperation(
            method = "attack",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/entity/player/Player;distanceToSqr(Lnet/minecraft/world/entity/Entity;)D"))
    private double slop_mob_affixes$sweepReach(
            Player player, Entity target, Operation<Double> original) {
        return Bodies.distanceSqr(player, target, original.call(player, target));
    }
}
