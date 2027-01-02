package io.github.virtuouz.slop.testbed.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.util.List;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * A mob that a test places rolls no tier. Otherwise it sometimes blinks away or hits back, and the
 * test fails once in a while. Tests about tiers create their mobs themselves.
 */
@Mixin(GameTestHelper.class)
abstract class PlainMobsMixin {
    @WrapOperation(
            method =
                    "spawn(Lnet/minecraft/world/entity/EntityType;Lnet/minecraft/world/phys/Vec3;)"
                            + "Lnet/minecraft/world/entity/Entity;",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/server/level/ServerLevel;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean plain(ServerLevel level, Entity entity, Operation<Boolean> add) {
        if (entity instanceof Mob mob && AffixedMobs.isEligible(mob)) {
            AffixedMobs.assign(mob, Tier.NONE, List.of(), false);
        }
        return add.call(level, entity);
    }
}
