package io.github.virtuouz.slop.armor.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.virtuouz.slop.armor.impl.effect.Moves;
import io.github.virtuouz.slop.armor.impl.trim.Lasting;
import io.github.virtuouz.slop.armor.impl.trim.SmeltedDrops;
import io.github.virtuouz.slop.armor.impl.trim.WaterBorn;
import java.util.function.Consumer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** How far away mobs notice a player, and how long effects last on them. */
@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
    @ModifyReturnValue(method = "getVisibilityPercent", at = @At("RETURN"))
    private double slopArmor$hide(double visible) {
        return visible * Moves.visible((LivingEntity) (Object) this);
    }

    /** Trims make swimmers faster. The first push in this method is the one in water. */
    @ModifyArg(
            method = "travel",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/entity/LivingEntity;moveRelative(FLnet/minecraft/world/phys/Vec3;)V",
                            ordinal = 0))
    private float slopArmor$swim(float push) {
        return (float) (push * WaterBorn.speed((LivingEntity) (Object) this));
    }

    /** And their air lasts longer. */
    @WrapMethod(method = "decreaseAirSupply")
    private int slopArmor$breathe(int left, Operation<Integer> original) {
        return WaterBorn.breathe((LivingEntity) (Object) this, left, original::call);
    }

    /** Trims make effects last longer or shorter. */
    @ModifyVariable(
            method =
                    "addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z",
            at = @At("HEAD"),
            argsOnly = true)
    private MobEffectInstance slopArmor$lasting(
            MobEffectInstance effect, @Local(argsOnly = true) Entity source) {
        return Lasting.given((LivingEntity) (Object) this, effect, source);
    }

    /** Meat of what the wearer of a trim killed is cooked. */
    @ModifyArg(
            method = "dropFromLootTable",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/level/storage/loot/LootTable;getRandomItems(Lnet/minecraft/world/level/storage/loot/LootParams;JLjava/util/function/Consumer;)V"),
            index = 2)
    private Consumer<ItemStack> slopArmor$cook(
            Consumer<ItemStack> drops, @Local(argsOnly = true) DamageSource source) {
        return ((LivingEntity) (Object) this).level() instanceof ServerLevel level
                ? SmeltedDrops.killed(drops, level, source.getEntity())
                : drops;
    }
}
